package dev.tiago.tankoreader.ui.settings

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.ui.components.TankoPreviews
import dev.tiago.tankoreader.ui.theme.Spacing
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** A library in the APK, with the copyright line of its own notice. */
internal data class ThirdPartyLibrary(val name: String, val copyright: String)

/**
 * A license with its full text in [asset] and the [libraries] under it. [notice] is what has to
 * go with the app besides the copyright: the text of their NOTICE files, or what the license asks for.
 */
internal data class ThirdPartyLicense(
    val name: String,
    val asset: String,
    val libraries: List<ThirdPartyLibrary>,
    val notice: String? = null,
)

/** Libraries of the comic formats (#72). */
internal val THIRD_PARTY_LICENSES = listOf(
    ThirdPartyLicense(
        name = "Apache License 2.0",
        asset = "licenses/Apache-2.0.txt",
        libraries = listOf(
            ThirdPartyLibrary("Apache Commons Compress", "Copyright 2002-2025 The Apache Software Foundation"),
            // Commons Compress needs these three.
            ThirdPartyLibrary("Apache Commons Codec", "Copyright 2002-2025 The Apache Software Foundation"),
            ThirdPartyLibrary("Apache Commons IO", "Copyright 2002-2025 The Apache Software Foundation"),
            ThirdPartyLibrary("Apache Commons Lang", "Copyright 2001-2025 The Apache Software Foundation"),
        ),
        notice = "This product includes software developed at The Apache Software Foundation (https://www.apache.org/).",
    ),
    ThirdPartyLicense(
        name = "BSD Zero Clause License (0BSD)",
        asset = "licenses/0BSD-XZ-for-Java.txt",
        libraries = listOf(ThirdPartyLibrary("XZ for Java", "Copyright (C) The XZ for Java authors and contributors")),
    ),
    ThirdPartyLicense(
        name = "UnRAR License",
        asset = "licenses/UnRAR.txt",
        libraries = listOf(ThirdPartyLibrary("junrar", "Copyright (c) 2007 innoSysTec (R) GmbH, Germany")),
        // Section 2 of the license asks for this notice.
        notice = "The code of junrar and UnRAR may not be used to develop a RAR (WinRAR) compatible archiver.",
    ),
    ThirdPartyLicense(
        name = "MIT License",
        asset = "licenses/MIT-SLF4J.txt",
        // junrar needs it.
        libraries = listOf(ThirdPartyLibrary("SLF4J", "Copyright (c) 2004-2022 QOS.ch Sarl (Switzerland)")),
    ),
)

/** License files are wrapped for a wide page: joins the lines of each paragraph, so it wraps on any screen. */
internal fun reflowLicense(text: String): String =
    text.trim().split(Regex("\\n\\s*\\n")).joinToString("\n\n") { paragraph ->
        paragraph.lines().joinToString(" ") { it.trim() }.trim()
    }

/** Reads the license texts, by [ThirdPartyLicense.asset], when the dialog opens. */
@HiltViewModel
internal class ThirdPartyLicensesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val texts: StateFlow<Map<String, String>> = flow {
        emit(
            THIRD_PARTY_LICENSES.associate { license ->
                license.asset to context.assets.open(license.asset).bufferedReader().use { reflowLicense(it.readText()) }
            },
        )
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())
}

@Composable
internal fun ThirdPartyLicensesDialog(onDismiss: () -> Unit, viewModel: ThirdPartyLicensesViewModel = hiltViewModel()) {
    val texts by viewModel.texts.collectAsStateWithLifecycle()
    ThirdPartyLicensesDialog(texts, onDismiss)
}

/** Same dialog as the theme picker (design-tokens.md §6), with the texts scrolling inside. */
@Composable
private fun ThirdPartyLicensesDialog(texts: Map<String, String>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .padding(horizontal = Spacing.space4)
            .width(328.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = { Icon(painterResource(R.drawable.ic_description), contentDescription = null) },
        title = {
            Text(
                text = stringResource(R.string.settings_licenses),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.space4),
            ) {
                THIRD_PARTY_LICENSES.forEachIndexed { index, license ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    LicenseBlock(license, texts[license.asset].orEmpty())
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text(stringResource(R.string.action_ok)) }
        },
    )
}

@Composable
private fun LicenseBlock(license: ThirdPartyLicense, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.space3)) {
        for (library in license.libraries) {
            Column {
                Text(library.name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    text = stringResource(R.string.settings_licenses_library, library.copyright, license.name),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        license.notice?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@TankoPreviews
@Composable
private fun ThirdPartyLicensesPreview() {
    TankoReaderTheme { ThirdPartyLicensesDialog(texts = emptyMap(), onDismiss = {}) }
}
