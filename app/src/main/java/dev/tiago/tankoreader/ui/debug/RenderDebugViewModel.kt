package dev.tiago.tankoreader.ui.debug

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.tiago.tankoreader.render.PageRenderer
import dev.tiago.tankoreader.render.PageRendererException
import dev.tiago.tankoreader.render.RenderedDocument
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Debug reader state: the open document plus the two toggles of the screen. */
data class RenderDebugUiState(
    val document: DocumentState = DocumentState.Empty,
    val rtl: Boolean = false,
    /** Hides page content (copyrighted) so screenshots show only the metrics. */
    val coverPages: Boolean = false,
)

sealed interface DocumentState {
    data object Empty : DocumentState
    data object Loading : DocumentState
    data class Ready(val document: RenderedDocument, val fileName: String) : DocumentState
    data class Error(val reason: ErrorReason) : DocumentState
}

enum class ErrorReason { PASSWORD, CORRUPTED, UNREADABLE }

@HiltViewModel
class RenderDebugViewModel @Inject constructor(
    private val renderer: PageRenderer,
) : ViewModel() {

    val metrics = RenderMetrics()

    private val _uiState = MutableStateFlow(RenderDebugUiState())
    val uiState: StateFlow<RenderDebugUiState> = _uiState.asStateFlow()

    fun open(uri: Uri) {
        viewModelScope.launch {
            closeCurrent()
            _uiState.update { it.copy(document = DocumentState.Loading) }
            val next = try {
                val document = renderer.open(uri)
                metrics.reset()
                DocumentState.Ready(document, displayName(uri))
            } catch (e: PageRendererException) {
                DocumentState.Error(
                    when (e) {
                        is PageRendererException.PasswordProtected -> ErrorReason.PASSWORD
                        is PageRendererException.Corrupted -> ErrorReason.CORRUPTED
                        is PageRendererException.Unreadable -> ErrorReason.UNREADABLE
                    },
                )
            }
            _uiState.update { it.copy(document = next) }
        }
    }

    fun setRtl(rtl: Boolean) = _uiState.update { it.copy(rtl = rtl) }

    fun setCoverPages(cover: Boolean) = _uiState.update { it.copy(coverPages = cover) }

    private fun closeCurrent() {
        val ready = _uiState.value.document as? DocumentState.Ready ?: return
        closeInBackground(ready.document)
    }

    override fun onCleared() {
        closeCurrent()
    }

    private companion object {
        // Closing waits for the engine lock (a render may be in flight): never on the main thread,
        // and not on viewModelScope, which is already cancelled in onCleared.
        private val closeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun closeInBackground(document: RenderedDocument) {
            closeScope.launch { document.close() }
        }

        /** SAF document IDs look like "primary:Download/Volume 01.pdf"; keep the last segment. */
        fun displayName(uri: Uri): String =
            (uri.lastPathSegment ?: uri.toString()).substringAfterLast('/').substringAfterLast(':')
    }
}
