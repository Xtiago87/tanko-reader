package dev.tiago.tankoreader.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.domain.reader.ChapterNavigation
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoTextStyles
import dev.tiago.tankoreader.ui.theme.TankoTheme
import kotlin.math.roundToInt

/** Top controls (mockup 06): back, series + chapter, reading settings. Gradient from readerScrim. */
@Composable
fun ReaderTopBar(
    seriesName: String,
    chapterTitle: String,
    onBack: () -> Unit,
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val scrim = TankoTheme.colors.readerScrim
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to scrim, 0.7f to scrim, 1f to Color.Transparent))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(start = Spacing.space1, end = Spacing.space1, bottom = 28.dp)
            .height(64.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space1),
    ) {
        IconButton(onClick = onBack) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_back),
                contentDescription = stringResource(R.string.action_back),
                tint = MaterialTheme.colorScheme.onSurface,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = seriesName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = chapterTitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onOpenSettings != null) {
            IconButton(onClick = onOpenSettings) {
                Icon(
                    painter = painterResource(R.drawable.ic_tune),
                    contentDescription = stringResource(R.string.reader_reading_settings),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/**
 * Bottom controls (mockup 06): "Pág. X de Y", "Próximo: cap. N", page slider (mirrored in RTL) and
 * the quick actions (direction, fit, vertical and, on phones, orientation lock).
 */
@Composable
fun ReaderBottomBar(
    page: Int,
    pageCount: Int,
    nextChapterTitle: String?,
    settings: ReadingSettings,
    /** "Travar orientação" state; null hides the action (large screens, [OrientationLockSupport]). */
    lockOrientation: Boolean?,
    onSeek: (page: Int) -> Unit,
    onOpenNext: () -> Unit,
    onToggleDirection: () -> Unit,
    onCycleFit: () -> Unit,
    onToggleVertical: () -> Unit,
    onToggleOrientationLock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrim = TankoTheme.colors.readerScrim
    val rtl = settings.direction == ReadingDirection.RTL
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0f to Color.Transparent, 0.22f to scrim, 1f to scrim))
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(top = 40.dp, bottom = Spacing.space2),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.space4)
                .height(BottomBarMetrics.LABEL_ROW_DP.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.reader_page, page + 1, pageCount),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (nextChapterTitle != null) NextChapterPill(nextChapterTitle, rtl, onOpenNext)
        }
        PageSlider(
            page = page,
            pageCount = pageCount,
            rtl = rtl,
            onSeek = onSeek,
            // The row reaches the screen edges (out of the back gesture); the track keeps its margins.
            trackInset = Spacing.space6,
            // More room than the mockup's 20 dp: the page bubble rises above the track and, on the
            // first pages, sits right over "Pág. 1 de 8" (visual QA of PR #39).
            modifier = Modifier.padding(top = BottomBarMetrics.SLIDER_TOP_DP.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Spacing.space2, end = Spacing.space2, top = Spacing.space4),
            horizontalArrangement = Arrangement.SpaceAround,
        ) {
            QuickAction(
                icon = if (rtl) R.drawable.ic_format_textdirection_r_to_l else R.drawable.ic_format_textdirection_l_to_r,
                label = stringResource(if (rtl) R.string.reader_quick_direction_rtl else R.string.reader_quick_direction_ltr),
                on = rtl,
                onClick = onToggleDirection,
            )
            QuickAction(
                icon = if (settings.fit == FitMode.PAGE) R.drawable.ic_fit_screen else R.drawable.ic_height,
                iconRotation = if (settings.fit == FitMode.WIDTH) 90f else 0f,
                label = stringResource(R.string.reader_quick_fit),
                on = false,
                onClick = onCycleFit,
            )
            QuickAction(
                icon = R.drawable.ic_view_day,
                label = stringResource(R.string.reader_quick_vertical),
                on = settings.mode == ReadingMode.VERTICAL,
                onClick = onToggleVertical,
            )
            if (lockOrientation != null) {
                QuickAction(
                    icon = R.drawable.ic_screen_lock_rotation,
                    label = stringResource(R.string.reader_quick_orientation),
                    on = lockOrientation,
                    onClick = onToggleOrientationLock,
                )
            }
        }
    }
}

/** "Próximo: cap. 48" pill; the arrow points to the side the reading advances to. */
@Composable
private fun NextChapterPill(title: String, rtl: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .height(36.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.9f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(start = Spacing.space3, end = Spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            painter = painterResource(if (rtl) R.drawable.ic_arrow_back else R.drawable.ic_arrow_forward),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = stringResource(R.string.reader_next_chapter, ChapterNavigation.shortLabel(title)),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun QuickAction(
    icon: Int,
    label: String,
    on: Boolean,
    onClick: () -> Unit,
    iconRotation: Float = 0f,
) {
    Column(
        modifier = Modifier
            .width(76.dp)
            .clickable(onClick = onClick)
            .padding(vertical = Spacing.space1),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.space1),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = if (on) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.rotate(iconRotation),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/**
 * Page slider (design-tokens §6): 4 dp track, accent active part, 4×28 dp thumb, page bubble.
 * In RTL it mirrors: page 1 on the right and the active part grows from the right. Dragging moves
 * the bubble; the page jumps when the finger lifts, so the pager does not render every page on the way.
 *
 * The touch row spans the whole width and is excluded from the system gestures: at the first or last
 * page the thumb sits in the back-gesture area of the screen edge, and dragging it closed the reader
 * (visual QA of PR #39). Only this 28 dp row is excluded (Android caps exclusions at 200 dp per edge).
 * The track is drawn [trackInset] in from each side; a touch in the margin counts as the track's end.
 */
@Composable
fun PageSlider(
    page: Int,
    pageCount: Int,
    rtl: Boolean,
    onSeek: (page: Int) -> Unit,
    modifier: Modifier = Modifier,
    trackInset: Dp = 0.dp,
) {
    var dragging by remember { mutableStateOf<Int?>(null) }
    val shown = (dragging ?: page).coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    val latestSeek by rememberUpdatedState(onSeek)
    val accent = MaterialTheme.colorScheme.tertiary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val thumb = MaterialTheme.colorScheme.onSurface
    val sliderLabel = stringResource(R.string.reader_page_slider)

    Column(modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .systemGestureExclusion()
                .semantics {
                    contentDescription = sliderLabel
                    progressBarRangeInfo = ProgressBarRangeInfo(
                        current = shown.toFloat(),
                        range = 0f..(pageCount - 1).coerceAtLeast(1).toFloat(),
                        steps = (pageCount - 2).coerceAtLeast(0),
                    )
                    setProgress { value ->
                        latestSeek(value.roundToInt().coerceIn(0, pageCount - 1))
                        true
                    }
                },
        ) {
            val density = LocalDensity.current
            val widthPx = constraints.maxWidth.toFloat()
            val insetPx = with(density) { trackInset.toPx() }.coerceAtMost(widthPx / 2f)
            val trackPx = widthPx - 2 * insetPx
            fun pageAt(x: Float): Int {
                if (pageCount <= 1 || trackPx <= 0f) return 0
                val fraction = ((x - insetPx) / trackPx).coerceIn(0f, 1f).let { if (rtl) 1f - it else it }
                return (fraction * (pageCount - 1)).roundToInt()
            }
            val fraction = if (pageCount <= 1) 0f else shown / (pageCount - 1).toFloat()
            val thumbX = insetPx + trackPx * if (rtl) 1f - fraction else fraction

            Box(
                Modifier
                    .matchParentSize()
                    .pointerInput(pageCount, rtl, widthPx) {
                        detectTapGestures { latestSeek(pageAt(it.x)) }
                    }
                    .pointerInput(pageCount, rtl, widthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragging = pageAt(it.x) },
                            onDragEnd = {
                                dragging?.let(latestSeek)
                                dragging = null
                            },
                            onDragCancel = { dragging = null },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                dragging = pageAt(change.position.x)
                            },
                        )
                    },
            ) {
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .padding(horizontal = trackInset)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(track, RoundedCornerShape(2.dp)),
                )
                with(density) {
                    val activeWidth = if (rtl) widthPx - insetPx - thumbX else thumbX - insetPx
                    Box(
                        Modifier
                            .align(if (rtl) Alignment.CenterEnd else Alignment.CenterStart)
                            .padding(horizontal = trackInset)
                            .width(activeWidth.toDp())
                            .height(4.dp)
                            .background(accent, RoundedCornerShape(2.dp)),
                    )
                    Box(
                        Modifier
                            .align(Alignment.CenterStart)
                            .offset { IntOffset((thumbX - 2.dp.toPx()).roundToInt(), 0) }
                            .size(4.dp, 28.dp)
                            .background(thumb, RoundedCornerShape(2.dp)),
                    )
                    PageBubble(
                        number = shown + 1,
                        modifier = Modifier.align(Alignment.TopStart),
                        centerX = thumbX,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = trackInset), horizontalArrangement = Arrangement.SpaceBetween) {
            val first = "1"
            val last = pageCount.toString()
            val style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS)
            val color = TankoTheme.colors.onSurfaceFaint
            Text(if (rtl) last else first, style = style, color = color)
            Text(if (rtl) first else last, style = style, color = color)
        }
    }
}

/**
 * Vertical layout of the bottom bar around the page bubble (dp). The bubble (labelMedium, 16 dp
 * line, 4 dp padding above and below) floats [BUBBLE_GAP_DP] above the track, so it reaches up into
 * the "Pág. X de Y" row; [SLIDER_TOP_DP] keeps it clear of the label ([bubbleClearance]).
 */
internal object BottomBarMetrics {
    const val LABEL_ROW_DP = 36
    const val LABEL_LINE_DP = 16
    const val BUBBLE_HEIGHT_DP = 16 + 4 + 4
    const val BUBBLE_GAP_DP = 10
    const val SLIDER_TOP_DP = 32

    /** Space between the bottom of the "Pág." text (centered in its row) and the top of the bubble. */
    fun bubbleClearance(sliderTop: Int = SLIDER_TOP_DP): Int {
        val labelBottom = (LABEL_ROW_DP + LABEL_LINE_DP) / 2
        val bubbleTop = LABEL_ROW_DP + sliderTop - BUBBLE_GAP_DP - BUBBLE_HEIGHT_DP
        return bubbleTop - labelBottom
    }
}

/** Page number above the thumb (inverseSurface balloon, radius 8). */
@Composable
private fun PageBubble(number: Int, centerX: Float, modifier: Modifier = Modifier) {
    var widthPx by remember { mutableIntStateOf(0) }
    var heightPx by remember { mutableIntStateOf(0) }
    val gap = with(LocalDensity.current) { BottomBarMetrics.BUBBLE_GAP_DP.dp.roundToPx() }
    Text(
        text = number.toString(),
        style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.SemiBold,
            fontFeatureSettings = TankoTextStyles.TABULAR_NUMBERS,
        ),
        color = MaterialTheme.colorScheme.inverseOnSurface,
        modifier = modifier
            .onSizeChanged {
                widthPx = it.width
                heightPx = it.height
            }
            .offset { IntOffset((centerX - widthPx / 2f).roundToInt(), -heightPx - gap) }
            .background(MaterialTheme.colorScheme.inverseSurface, MaterialTheme.shapes.small)
            .padding(horizontal = Spacing.space2, vertical = Spacing.space1),
    )
}
