package dev.tiago.tankoreader.ui.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.BorderStroke
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.domain.model.ReaderDocument
import dev.tiago.tankoreader.domain.reader.ChapterNavigation
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoTheme
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * A chapter that could not be opened (mockup 09b): still black and immersive, with a clear way out:
 * "Pular para cap. N" (next chapter) and "Voltar para a série".
 */
@Composable
fun ReaderErrorContent(
    error: ReaderError,
    document: ReaderDocument?,
    onOpenNext: (documentId: Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(TankoTheme.colors.readerBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Grows with a large font, keeping the two lines away from the status bar.
                .heightIn(min = 64.dp)
                .padding(horizontal = Spacing.space1, vertical = Spacing.space2),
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
            if (document != null) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = document.seriesName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = document.chapterTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.Center,
        ) {
            Column(Modifier.padding(start = Spacing.space8, end = Spacing.space8, bottom = 40.dp)) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(MaterialTheme.colorScheme.errorContainer, MaterialTheme.shapes.large),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_broken_image),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(32.dp),
                    )
                }
                Text(
                    text = stringResource(error.titleRes()),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = Spacing.space6),
                )
                Text(
                    text = stringResource(error.messageRes()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.space2),
                )
                if (document != null) FileCard(document, Modifier.padding(top = Spacing.space6))
                Column(
                    modifier = Modifier.padding(top = Spacing.space8),
                    verticalArrangement = Arrangement.spacedBy(Spacing.space2),
                ) {
                    val next = document?.next
                    if (next != null) {
                        Button(
                            onClick = { onOpenNext(next.documentId) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.reader_error_skip, ChapterNavigation.shortLabel(next.title)),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_forward),
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(start = Spacing.space2)
                                    .size(20.dp),
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onBack,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.reader_error_back),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FileCard(document: ReaderDocument, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.medium)
            .padding(horizontal = Spacing.space4, vertical = Spacing.space3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space3),
    ) {
        Icon(
            painter = painterResource(document.fileIcon()),
            contentDescription = null,
            tint = TankoTheme.colors.onSurfaceFaint,
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = document.fileName,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                // onSurfaceVariant, not onSurfaceFaint: faint text lacks contrast on elevated surfaces (design-tokens §1).
                text = stringResource(R.string.reader_error_file_meta, document.folderPath, fileSize(document.sizeBytes)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun ReaderDocument.fileIcon(): Int =
    if (fileName.endsWith(".pdf", ignoreCase = true)) R.drawable.ic_picture_as_pdf else R.drawable.ic_menu_book

/** "18,4 MB" (pt-BR decimal comma). */
@Composable
private fun fileSize(bytes: Long): String {
    val format = DecimalFormat("0.0", DecimalFormatSymbols(Locale.forLanguageTag("pt-BR")))
    return if (bytes >= 1024 * 1024) {
        stringResource(R.string.reader_size_mb, format.format(bytes / (1024.0 * 1024.0)))
    } else {
        stringResource(R.string.reader_size_kb, format.format(bytes / 1024.0))
    }
}

private fun ReaderError.titleRes(): Int =
    if (this == ReaderError.NO_SPACE) R.string.reader_error_no_space_title else R.string.reader_error_title

private fun ReaderError.messageRes(): Int = when (this) {
    ReaderError.NOT_FOUND -> R.string.reader_error_not_found
    ReaderError.PASSWORD_PROTECTED -> R.string.reader_error_password
    ReaderError.CORRUPTED -> R.string.reader_error_corrupted
    ReaderError.UNREADABLE -> R.string.reader_error_unreadable
    ReaderError.NO_SPACE -> R.string.reader_error_no_space
}
