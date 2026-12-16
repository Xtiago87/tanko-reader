package dev.tiago.tankoreader.ui.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tiago.tankoreader.domain.repository.CoverRepository
import dev.tiago.tankoreader.ui.theme.CoverShape
import dev.tiago.tankoreader.ui.theme.TankoTheme
import javax.inject.Inject

/** Loads series covers for the library screens. Provided through [LocalCoverLoader]. */
fun interface CoverLoader {
    /** Cover of the series [seriesFolderId], at most [maxWidthPx] wide; null when there is none. */
    suspend fun load(seriesFolderId: Long, maxWidthPx: Int): ImageBitmap?
}

/** No covers (default, and @Preview without sample covers): the neutral placeholder shows. */
val NoCovers = CoverLoader { _, _ -> null }

val LocalCoverLoader = staticCompositionLocalOf { NoCovers }

/**
 * Covers from [CoverRepository] (#12), which already keeps them on disk and in memory and renders
 * a new cover when the first file of the series changes. No cache here, so the screens never hold
 * a stale cover.
 */
class RepositoryCoverLoader @Inject constructor(
    private val covers: CoverRepository,
) : CoverLoader {

    override suspend fun load(seriesFolderId: Long, maxWidthPx: Int): ImageBitmap? {
        // Widths in steps of 64 px, so small layout differences hit the same entry of #12's memory cache.
        val width = ((maxWidthPx + WIDTH_STEP - 1) / WIDTH_STEP) * WIDTH_STEP
        return covers.cover(seriesFolderId, width)?.asImageBitmap()
    }

    private companion object {
        const val WIDTH_STEP = 64
    }
}

/**
 * Series cover (design-tokens.md §6): 2:3, radius 6 (or [shape]), crop, 1 dp inner stroke
 * `coverStroke` so dark covers do not vanish on black. While loading, or when the series has no
 * readable file, a neutral surface shows instead. [overlay] draws on top (badge "NOVO").
 */
@Composable
fun SeriesCover(
    seriesFolderId: Long?,
    modifier: Modifier = Modifier,
    shape: Shape = CoverShape,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val loader = LocalCoverLoader.current
    // Width from layout (not BoxWithConstraints), so covers also work inside intrinsic measurement.
    var widthPx by remember { mutableIntStateOf(0) }
    val bitmap by produceState<ImageBitmap?>(null, seriesFolderId, widthPx, loader) {
        value = if (seriesFolderId == null || widthPx <= 0) null else loader.load(seriesFolderId, widthPx)
    }
    Box(
        modifier = modifier
            .aspectRatio(COVER_ASPECT)
            .onSizeChanged { widthPx = it.width }
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, TankoTheme.colors.coverStroke, shape),
    ) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        overlay()
    }
}

/** Binds [CoverLoader] to [CoverRepository]. */
@Module
@InstallIn(SingletonComponent::class)
abstract class CoverLoaderModule {
    @Binds
    abstract fun bindCoverLoader(impl: RepositoryCoverLoader): CoverLoader
}

/** Width / height of a cover. */
const val COVER_ASPECT = 2f / 3f

/** Small covers in lists (radius 4, `extraSmall`). */
val SmallCoverShape = RoundedCornerShape(4.dp)
