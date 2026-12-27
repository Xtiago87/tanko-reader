package dev.tiago.tankoreader.ui.reader

import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tiago.tankoreader.data.prefs.UserPreferencesRepository
import dev.tiago.tankoreader.data.reader.ChapterLoader
import dev.tiago.tankoreader.di.ApplicationScope
import dev.tiago.tankoreader.domain.model.ChapterNeighbours
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.domain.repository.ReaderRepository
import dev.tiago.tankoreader.domain.repository.ReadingSettingsRepository
import dev.tiago.tankoreader.render.PageRenderer
import dev.tiago.tankoreader.render.PageRendererException
import dev.tiago.tankoreader.ui.navigation.Route
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Reader (#14). Opens the chapter through [PageRenderer], keeps the page window rendered by
 * [ReaderPageLoader], saves progress on every page change and keeps page and zoom in
 * [SavedStateHandle] so they survive rotation and process death (issue #14, item 3).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReaderViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val readerRepository: ReaderRepository,
    private val chapterLoader: ChapterLoader,
    private val settingsRepository: ReadingSettingsRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val renderer: PageRenderer,
    @param:ApplicationScope private val applicationScope: CoroutineScope,
) : ViewModel() {

    private val documentId: Long = savedStateHandle.toRoute<Route.Reader>().documentId

    private sealed interface Load {
        data object Loading : Load
        data class Failed(val error: ReaderError, val document: ReaderDocument?) : Load
        data class Opened(val document: ReaderDocument, val pageCount: Int) : Load
    }

    private val load = MutableStateFlow<Load>(Load.Loading)
    private val page = MutableStateFlow(0)

    /** The chapters around this one after a scan changed them; null: as they were when it was opened. */
    private val neighbours = MutableStateFlow<ChapterNeighbours?>(null)

    /** The reader is going to the "Próximo" card or on it: what it says is what opens. */
    private val nextCardInUse = MutableStateFlow(false)

    val loader = ReaderPageLoader(viewModelScope)

    private var progress: ProgressSaver? = null
    private var tracker: PageTracker? = null

    /** The open file is this chapter's (#108). Until then no page is saved: it could be another one's. */
    private val fileConfirmed = MutableStateFlow(false)

    /** "Travar orientação" (global): applied in every state of the reader, also while loading or on error. */
    val lockOrientation: StateFlow<Boolean> = preferencesRepository.preferences
        .map { it.lockOrientation }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val uiState: StateFlow<ReaderUiState> = load
        .flatMapLatest { current ->
            when (current) {
                Load.Loading -> flowOf(ReaderUiState.Loading)
                is Load.Failed -> neighbours.map { ReaderUiState.Error(current.error, current.document?.with(it)) }
                is Load.Opened -> combine(
                    page,
                    settingsRepository.observeSeriesSettings(current.document.seriesFolderId)
                        .map { it?.effective ?: ReadingSettings() }
                        .distinctUntilChanged(),
                    lockOrientation,
                    neighbours,
                ) { currentPage, settings, lock, around ->
                    ReaderUiState.Ready(
                        document = current.document.with(around),
                        pageCount = current.pageCount,
                        currentPage = currentPage,
                        settings = settings,
                        lockOrientation = lock,
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ReaderUiState.Loading)

    init {
        viewModelScope.launch { open() }
    }

    private suspend fun open() {
        val chapter = chapterLoader.load(documentId)
        if (chapter == null || chapter.isGone) {
            load.value = Load.Failed(ReaderError.NOT_FOUND, chapter?.document)
            return
        }
        val document = chapter.document
        fileConfirmed.value = chapter.isConfirmed
        viewModelScope.launch {
            readerRepository.observeNeighbours(documentId)
                // Only a new order waits: a card whose chapter left the series would open an error.
                .heldWhile(nextCardInUse, canWait = { document.with(neighbours.value).next?.documentId in it.chapters })
                .collect { neighbours.value = it }
        }
        val rendered = try {
            renderer.open(document.uri.toUri())
        } catch (e: PageRendererException) {
            load.value = Load.Failed(e.toReaderError(), document)
            return
        }
        // Owned from here on, before any other suspension: closed by the loader in onCleared.
        val pageCount = rendered.pageCount
        if (pageCount <= 0) {
            rendered.close()
            load.value = Load.Failed(ReaderError.CORRUPTED, document)
            return
        }
        val start = (savedStateHandle.get<Int>(KEY_PAGE) ?: document.startPage).coerceIn(0, pageCount - 1)
        loader.attach(rendered, start)
        page.value = start
        val saver = ProgressSaver(viewModelScope, lastPage = pageCount - 1) { saved ->
            // The pages turned meanwhile wait in the saver.
            fileConfirmed.first { it }
            readerRepository.saveProgress(documentId, saved, pageCount)
        }
        val pages = PageTracker(pageCount, start, saver)
        progress = saver
        tracker = pages
        // The last page on screen finishes the chapter, also in a one-page PDF where the page never changes.
        viewModelScope.launch {
            loader.pages.collect { shown -> if (pages.page in shown) pages.onShown(pages.page) }
        }
        load.value = Load.Opened(document, pageCount)
        if (!chapter.isConfirmed && chapter.onDisk != null) {
            viewModelScope.launch {
                readerRepository.observeFile(documentId).first { it.matches(chapter.onDisk) }
                fileConfirmed.value = true
            }
        }
        // Deleted while open (seen by the scan of coming back to the app, #56): the file is gone, so
        // the pages not rendered yet may be too.
        viewModelScope.launch {
            readerRepository.observeInLibrary(documentId).first { inLibrary -> !inLibrary }
            load.value = Load.Failed(ReaderError.NOT_FOUND, document)
        }
    }

    private fun ReaderDocument.with(neighbours: ChapterNeighbours?): ReaderDocument =
        if (neighbours == null) this else copy(next = neighbours.next, previous = neighbours.previous)

    /**
     * See [nextCardInUse]. A new order that arrives meanwhile waits until the reader leaves the card,
     * unless the chapter on the card left the series.
     */
    fun onNextCardInUse(inUse: Boolean) {
        nextCardInUse.value = inUse
    }

    /**
     * The visible page changed (pager settled, vertical scroll, slider). [index] may be the
     * "Próximo" end card, which counts as the last page (chapter finished).
     */
    fun onPageChanged(index: Int) {
        val pages = tracker ?: return
        // Saves the page (and the end of the chapter on the "Próximo" card, see PageTracker).
        val changed = pages.onItem(index)
        val newPage = pages.page
        loader.setCurrentPage(newPage)
        if (!changed) return
        page.value = newPage
        savedStateHandle[KEY_PAGE] = newPage
        // A page left behind opens at its initial position when the user comes back to it.
        if (savedStateHandle.get<Int>(KEY_ZOOM_PAGE) != newPage) savedStateHandle.remove<Int>(KEY_ZOOM_PAGE)
    }

    /** Zoom/pan to restore on [pageIndex] after rotation or process death; null = the page's initial position. */
    fun savedTransform(pageIndex: Int): PageTransform? {
        if (savedStateHandle.get<Int>(KEY_ZOOM_PAGE) != pageIndex) return null
        return PageTransform(
            scale = savedStateHandle.get<Float>(KEY_ZOOM_SCALE) ?: return null,
            centerX = savedStateHandle.get<Float>(KEY_ZOOM_X) ?: return null,
            centerY = savedStateHandle.get<Float>(KEY_ZOOM_Y) ?: return null,
        )
    }

    /** A gesture on [pageIndex] ended at [transform]: remember it and re-render the visible region if zoomed. */
    fun onTransformSettled(pageIndex: Int, transform: PageTransform) {
        savedStateHandle[KEY_ZOOM_PAGE] = pageIndex
        savedStateHandle[KEY_ZOOM_SCALE] = transform.scale
        savedStateHandle[KEY_ZOOM_X] = transform.centerX
        savedStateHandle[KEY_ZOOM_Y] = transform.centerY
        loader.onZoomSettled(pageIndex, transform)
    }

    /**
     * [pageIndex] came back zoomed (rotation, process death): its sharp region was dropped with the
     * old layout and no gesture will ask for it, so it is rendered again. Already saved: not written.
     */
    fun onTransformRestored(pageIndex: Int, transform: PageTransform) = loader.onZoomSettled(pageIndex, transform)

    /** A gesture started on [pageIndex]: the sharp region rendered for the previous zoom is released. */
    fun onTransformStarted(pageIndex: Int) = loader.onZoomStarted(pageIndex)

    fun retryPage(pageIndex: Int) = loader.retry(pageIndex)

    // Quick actions (mockup 06). The direction, mode and fit are remembered per series (#15's repository).

    fun toggleDirection() = withSeries { id, settings ->
        val next = if (settings.direction == ReadingDirection.RTL) ReadingDirection.LTR else ReadingDirection.RTL
        settingsRepository.setDirection(id, next)
    }

    fun cycleFit() = withSeries { id, settings ->
        val next = FitMode.entries[(settings.fit.ordinal + 1) % FitMode.entries.size]
        settingsRepository.setFit(id, next)
    }

    fun toggleVertical() = withSeries { id, settings ->
        val next = if (settings.mode == ReadingMode.VERTICAL) ReadingMode.PAGED else ReadingMode.VERTICAL
        settingsRepository.setMode(id, next)
    }

    fun toggleOrientationLock() {
        viewModelScope.launch {
            val locked = preferencesRepository.preferences.first().lockOrientation
            preferencesRepository.setLockOrientation(!locked)
        }
    }

    private fun withSeries(block: suspend (seriesFolderId: Long, settings: ReadingSettings) -> Unit) {
        val ready = uiState.value as? ReaderUiState.Ready ?: return
        viewModelScope.launch { block(ready.document.seriesFolderId, ready.settings) }
    }

    override fun onCleared() {
        if (fileConfirmed.value) progress?.flush(applicationScope)
        loader.close()
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
        const val KEY_PAGE = "reader_page"
        const val KEY_ZOOM_PAGE = "reader_zoom_page"
        const val KEY_ZOOM_SCALE = "reader_zoom_scale"
        const val KEY_ZOOM_X = "reader_zoom_x"
        const val KEY_ZOOM_Y = "reader_zoom_y"
    }
}

/** Maps an engine error to the reader's error screen (mockup 09b). */
fun PageRendererException.toReaderError(): ReaderError = when (this) {
    is PageRendererException.PasswordProtected -> ReaderError.PASSWORD_PROTECTED
    is PageRendererException.Corrupted, is PageRendererException.PageFailed -> ReaderError.CORRUPTED
    is PageRendererException.Missing -> ReaderError.NOT_FOUND
    is PageRendererException.Unreadable, is PageRendererException.OutOfMemory -> ReaderError.UNREADABLE
    is PageRendererException.NoSpace -> ReaderError.NO_SPACE
}
