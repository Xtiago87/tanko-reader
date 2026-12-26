package dev.tiago.tankoreader.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.window.core.layout.WindowSizeClass
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.ui.theme.InterTight
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoTheme
import dev.tiago.tankoreader.ui.theme.inLayout

/**
 * Which rail item is active. With [LIBRARY], the active section is `selectedSectionId` of
 * [RailLayout] (one rail item per root folder, mockups 02a, 02b, 13a, 13b).
 */
enum class RailDestination { LIBRARY, SETTINGS }

/**
 * Medium and expanded widths use the navigation rail (design-tokens.md §3, mockups 02a, 02b, 13a).
 * Decided by window size class, never by "is tablet", so it also works in split screen.
 */
@Composable
fun usesNavigationRail(): Boolean =
    currentWindowAdaptiveInfoV2().windowSizeClass
        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

/**
 * Puts the rail beside [content] on medium/expanded widths; compact shows [content] alone.
 * [sections] are the library sections (Mangá, HQ...), drawn between the logo and "Ajustes"
 * (contract for Phase 4: #13 draws them, #15 passes them from Settings).
 */
@Composable
fun RailLayout(
    selected: RailDestination,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    sections: List<LibrarySection> = emptyList(),
    selectedSectionId: Long? = null,
    onOpenSection: (rootId: Long) -> Unit = {},
    content: @Composable () -> Unit,
) {
    if (!usesNavigationRail()) {
        Box(modifier) { content() }
        return
    }
    Row(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        TankoNavigationRail(
            selected = selected,
            onOpenSettings = onOpenSettings,
            sections = sections,
            selectedSectionId = selectedSectionId,
            onOpenSection = onOpenSection,
        )
        Box(Modifier.weight(1f)) { content() }
    }
}

/** Rail from amoled.css (.rail): 80 dp, logo "T." on top, "Ajustes" at the bottom. */
@Composable
fun TankoNavigationRail(
    selected: RailDestination,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    sections: List<LibrarySection> = emptyList(),
    selectedSectionId: Long? = null,
    onOpenSection: (rootId: Long) -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
            .width(80.dp)
            .padding(top = Spacing.space6, bottom = Spacing.space6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.space3),
    ) {
        RailLogo(Modifier.padding(bottom = Spacing.space6))
        // One item per library section (Mangá, HQ...); scrolls if there are more than fit.
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.space3),
        ) {
            sections.forEachIndexed { index, section ->
                val sectionSelected = selected == RailDestination.LIBRARY && section.rootId == selectedSectionId
                val icons = sectionIcons(index)
                RailItem(
                    icon = if (sectionSelected) icons.second else icons.first,
                    label = section.name,
                    selected = sectionSelected,
                    onClick = { onOpenSection(section.rootId) },
                )
            }
        }
        val settingsSelected = selected == RailDestination.SETTINGS
        RailItem(
            icon = if (settingsSelected) R.drawable.ic_settings_fill else R.drawable.ic_settings,
            label = stringResource(R.string.rail_settings),
            selected = settingsSelected,
            onClick = onOpenSettings,
        )
    }
}

/**
 * Section icons (outline, filled) by position, as in the mockups: 1st `menu_book` (Mangá),
 * 2nd `auto_stories` (HQ), 3rd `view_day` (Webtoon), then again. Never deduced from the folder name.
 */
private fun sectionIcons(index: Int): Pair<Int, Int> = when (index % 3) {
    0 -> R.drawable.ic_menu_book to R.drawable.ic_menu_book_fill
    1 -> R.drawable.ic_auto_stories to R.drawable.ic_auto_stories_fill
    else -> R.drawable.ic_view_day to R.drawable.ic_view_day_fill
}

/** "T" + "." in the accent (Inter Tight 800, 22 sp). */
@Composable
private fun RailLogo(modifier: Modifier = Modifier) {
    Text(
        text = buildAnnotatedString {
            append(stringResource(R.string.rail_logo_letter))
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.tertiary)) { append(".") }
        },
        style = TextStyle(
            fontFamily = InterTight,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 22.sp,
            lineHeight = 22.sp,
            letterSpacing = (-0.88).sp,
        ).inLayout(LocalLayoutDirection.current),
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    )
}

/** Rail item: 64 dp wide, 56 x 32 dp pill (surfaceContainerHigh when active), labelMedium. A long label widens it. */
@Composable
private fun RailItem(
    @DrawableRes icon: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    Box(
        Modifier.selectable(
            selected = selected,
            interactionSource = interactions,
            indication = null, // drawn below, so its round corners do not cut the label
            role = Role.Tab,
            onClick = onClick,
        ),
    ) {
        Column(
            modifier = Modifier.widthIn(min = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 56.dp, height = 32.dp)
                    .background(
                        color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(16.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onSurface else TankoTheme.colors.onSurfaceFaint,
                )
            }
            RailLabel(label, color = if (selected) MaterialTheme.colorScheme.onSurface else TankoTheme.colors.onSurfaceFaint)
        }
        Box(
            Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(16.dp))
                .indication(interactions, ripple()),
        )
    }
}

/** The 80 dp rail, with a little air on each side. */
private val RailLabelMaxWidth = 76.dp

/**
 * Up to two lines, then "…". Lines break only between words: with a large system font the text shrinks
 * until its longest word fits in the rail, but never below its size at the normal font. A word that is
 * still too wide there leaves the label in one line, cut with "…".
 */
@Composable
private fun RailLabel(label: String, color: Color) {
    val style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 0.sp)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val (fitted, wordsFit) = remember(label, style, density, measurer) {
        with(density) {
            val available = RailLabelMaxWidth.toPx()
            val longestWord = label.split(' ').maxOf { measurer.measure(it, style, softWrap = false).size.width }
            val size = style.fontSize.toPx()
            val normalSize = minOf(size, style.fontSize.value.dp.toPx())
            // A little less than the exact fit: glyph widths are rounded at each size.
            val scale = if (longestWord <= available) 1f else maxOf(available / longestWord * 0.98f, normalSize / size)
            val text = if (scale == 1f) {
                style
            } else {
                style.copy(fontSize = (size * scale).toSp(), lineHeight = (style.lineHeight.toPx() * scale).toSp())
            }
            text to (longestWord * scale <= available)
        }
    }
    Text(
        text = label,
        style = fitted,
        color = color,
        maxLines = if (wordsFit) 2 else 1,
        softWrap = wordsFit,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        // At least the 16 dp line: large fonts grow the line instead of cutting it (the ellipsis shows).
        modifier = Modifier.widthIn(max = RailLabelMaxWidth).heightIn(min = 16.dp),
    )
}
