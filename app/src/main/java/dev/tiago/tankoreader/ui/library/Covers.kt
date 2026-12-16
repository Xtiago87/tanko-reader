package dev.tiago.tankoreader.ui.library

import android.util.LruCache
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
import javax.inject.Singleton

/** Loads series covers for the library screens. Provided through [LocalCoverLoader]. */
fun interface CoverLoader {
    /** Cover of the series [seriesFolderId], at most [maxWidthPx] wide; null when there is none. */
    suspend fun load(seriesFolderId: Long, maxWidthPx: Int): ImageBitmap?
}

/** No covers (default, and @Preview without sample covers): the neutral placeholder shows. */
val NoCovers = CoverLoader { _, _ -> null }

val LocalCoverLoader = staticCompositionLocalOf { NoCovers }

/**
 * [CoverRepository] (#12) caches covers on disk; this keeps the decoded bitmaps in memory too, so
 * scrolling the grid back does not decode the same cover again. Shared by every library screen.
 */
@Singleton
class CachingCoverLoader @Inject constructor(
    private val covers: CoverRepository,
) : CoverLoader {

    private val cache = object : LruCache<String, ImageBitmap>(cacheSizeKb()) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.width * value.height * BYTES_PER_PIXEL / 1024).coerceAtLeast(1)
    }

    override suspend fun load(seriesFolderId: Long, maxWidthPx: Int): ImageBitmap? {
        // Buckets of 64 px, so small layout differences reuse the same bitmap.
        val bucket = ((maxWidthPx + WIDTH_BUCKET - 1) / WIDTH_BUCKET) * WIDTH_BUCKET
        val key = "$seriesFolderId:$bucket"
        cache.get(key)?.let { return it }
        val bitmap = covers.cover(seriesFolderId, bucket)?.asImageBitmap() ?: return null
        cache.put(key, bitmap)
        return bitmap
    }

    private companion object {
        const val WIDTH_BUCKET = 64
        const val BYTES_PER_PIXEL = 4

        /** 1/8 of the app heap, in KB. */
        fun cacheSizeKb(): Int = (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt()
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

/** Binds [CoverLoader] to the in-memory cache over [CoverRepository]. */
@Module
@InstallIn(SingletonComponent::class)
abstract class CoverLoaderModule {
    @Binds
    abstract fun bindCoverLoader(impl: CachingCoverLoader): CoverLoader
}

/** Width / height of a cover. */
const val COVER_ASPECT = 2f / 3f

/** Small covers in lists (radius 4, `extraSmall`). */
val SmallCoverShape = RoundedCornerShape(4.dp)
