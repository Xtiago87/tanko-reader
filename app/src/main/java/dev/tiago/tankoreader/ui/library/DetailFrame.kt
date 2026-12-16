package dev.tiago.tankoreader.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.ui.components.RailDestination
import dev.tiago.tankoreader.ui.components.RailLayout
import dev.tiago.tankoreader.ui.theme.Spacing

/**
 * Frame of the screens opened from the library (group, series). On medium/expanded widths it
 * keeps the navigation rail with the section of the folder active, as "Pastas da biblioteca"
 * does with "Ajustes" (mockup 13a): a sub-screen with back, the parent still marked in the rail.
 * Without [onOpenSection] / [onOpenSettings] the rail is left out. Compact never shows it.
 *
 * The models carry the section name, not its id, so the active rail item is matched by name.
 */
@Composable
fun DetailFrame(
    sections: List<LibrarySection>,
    sectionName: String?,
    onOpenSection: ((rootId: Long) -> Unit)?,
    onOpenSettings: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (onOpenSection != null && onOpenSettings != null) {
        RailLayout(
            selected = RailDestination.LIBRARY,
            onOpenSettings = onOpenSettings,
            sections = sections,
            selectedSectionId = sections.firstOrNull { it.name == sectionName }?.rootId,
            onOpenSection = onOpenSection,
            modifier = modifier,
        ) { content() }
    } else {
        Box(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() }
    }
}

/** App bar of the group / series screens: back + [title] (labelMedium, muted) + [actions]. */
@Composable
fun DetailAppBar(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(start = Spacing.space1, end = Spacing.space1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MutedIconButton(
            icon = R.drawable.ic_arrow_back,
            contentDescription = stringResource(R.string.action_back),
            onClick = onBack,
            tint = MaterialTheme.colorScheme.onSurface,
        )
        Box(Modifier.weight(1f)) {
            if (title != null) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        actions()
    }
}
