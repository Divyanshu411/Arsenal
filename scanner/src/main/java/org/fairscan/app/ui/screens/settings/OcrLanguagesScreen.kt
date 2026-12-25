/*
 * Copyright 2025-2026 The FairScan authors
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version.
 * This program is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
 * more details.
 * You should have received a copy of the GNU General Public License along with
 * this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.fairscan.app.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import app.arsenal.ui.Arsenal
import app.arsenal.ui.InkButton
import app.arsenal.ui.Label
import app.arsenal.ui.Panel
import app.arsenal.ui.SectionHeading
import app.arsenal.ui.paper
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.fairscan.app.R
import org.fairscan.app.data.OcrLanguage
import org.fairscan.app.ui.theme.FairScanTheme
import android.text.format.Formatter
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

enum class LanguageState {
    ACTIVE,
    INACTIVE,
    NOT_INSTALLED,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrLanguagesScreen(
    uiState: SettingsUiState,
    onBack: () -> Unit,
    onLanguageClick: (String) -> Unit,
    onRemoveLanguage: (String) -> Unit,
    onCancelOcrDownload: () -> Unit,
) {
    BackHandler { onBack() }

    Scaffold(containerColor = Color.Transparent, modifier = Modifier.paper()) { paddingValues ->
        OcrLanguagesContent(
            uiState = uiState,
            onLanguageClick = onLanguageClick,
            onCancelOcrDownload = onCancelOcrDownload,
            onRemoveLanguage = onRemoveLanguage,
            modifier = Modifier.padding(paddingValues),
        )
    }
}

@Composable
private fun OcrLanguagesContent(
    uiState: SettingsUiState,
    onLanguageClick: (String) -> Unit,
    onRemoveLanguage: (String) -> Unit,
    onCancelOcrDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.current.platformLocale

    val installed = remember(
        uiState.installedOcrLanguages,
        uiState.enabledOcrLanguages,
        locale,
    ) {
        uiState.installedOcrLanguages
            .map { OcrLanguage(it) }
            .sortedWith(compareBy { it.displayName(locale) })
    }

    val available = remember(
        uiState.installedOcrLanguages,
        locale,
    ) {
        OcrLanguage.AVAILABLE_LANGUAGE_CODES
            .filterNot { it in uiState.installedOcrLanguages }
            .map { OcrLanguage(it) }
            .sortedBy { it.displayName(locale) }
    }

    val suggested = available.firstOrNull {
        it.locale.displayLanguage == locale.displayLanguage
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(Arsenal.tight),
    ) {
        item { SectionHeading(stringResource(R.string.settings_ocr_languages)) }
        item {
            Text(
                text = stringResource(R.string.settings_ocr_download_intro),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        if (installed.isNotEmpty()) {
            item {
                SectionTitle(
                    stringResource(R.string.settings_ocr_languages_installed)
                )
            }

            items(
                items = installed,
                key = { it.code }
            ) { lang ->
                LanguageItem(
                    language = lang,
                    state = if (lang.code in uiState.enabledOcrLanguages) {
                        LanguageState.ACTIVE
                    } else {
                        LanguageState.INACTIVE
                    },
                    onClick = { onLanguageClick(lang.code) },
                    onRemove = { onRemoveLanguage(lang.code) }
                )
            }
        }

        if (suggested != null) {
            item {
                SectionTitle(
                    stringResource(R.string.settings_ocr_suggested)
                )
            }

            item {
                LanguageItem(
                    language = suggested,
                    state = LanguageState.NOT_INSTALLED,
                    onClick = {
                        onLanguageClick(suggested.code)
                    }
                )
            }
        }

        item {
            SectionTitle(
                stringResource(R.string.settings_ocr_languages_available)
            )
        }

        items(
            available.filter { it != suggested },
            key = { it.code }
        ) { lang ->
            LanguageItem(
                language = lang,
                state = LanguageState.NOT_INSTALLED,
                onClick = {
                    onLanguageClick(lang.code)
                }
            )
        }
    }
    uiState.currentDownload?.let { download ->
        OcrDownloadDialog(
            state = download,
            onCancel = onCancelOcrDownload,
        )
    }
}

@Composable
private fun LanguageItem(
    language: OcrLanguage,
    state: LanguageState,
    onClick: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val locale = Locale.current.platformLocale

    Panel(
        Modifier.fillMaxWidth(),
        color = if (state == LanguageState.ACTIVE) Arsenal.colors.yellow else Arsenal.colors.surface,
        onClick = onClick,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(Arsenal.gap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                when (state) {
                    LanguageState.ACTIVE -> Icons.Default.CheckCircle
                    LanguageState.INACTIVE -> Icons.Default.RadioButtonUnchecked
                    LanguageState.NOT_INSTALLED -> Icons.Default.Download
                },
                contentDescription = null
            )
            Text(
                language.displayName(locale),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            if (onRemove != null) {
                Box {
                    IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = null)
                    }
                    DropdownMenu(
                        border = BorderStroke(Arsenal.border, Arsenal.colors.ink),
                        shape = Arsenal.shape,
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete)) },
                            onClick = {
                                menuExpanded = false
                                onRemove()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(
    text: String,
) {
    Label(text, Modifier.padding(top = Arsenal.gap))
}

@Composable
fun OcrDownloadDialog(
    state: OcrDownloadUiState,
    onCancel: () -> Unit,
) {
    AlertDialog(
        modifier = Modifier.border(Arsenal.border, Arsenal.colors.ink, Arsenal.shape),
        containerColor = Arsenal.colors.surface,
        onDismissRequest = {}, // tapping outside the dialog should not cancel
        title = {
            Text(
                stringResource(R.string.settings_ocr_downloading),
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            if (state.failed) {
                Text(
                    text = stringResource(R.string.settings_ocr_download_error),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                Column {
                    Text(state.language.displayName(Locale.current.platformLocale))
                    Spacer(Modifier.height(16.dp))

                    val progress =
                        state.totalBytes?.let { total ->
                            state.downloadedBytes.toFloat() / total
                        }

                    if (progress != null) {
                        LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }

                    Spacer(Modifier.height(12.dp))

                    Text(
                        buildProgressText(
                            state.downloadedBytes,
                            state.totalBytes,
                            LocalContext.current
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        dismissButton = {
            InkButton(
                stringResource(if (state.failed) R.string.close else R.string.cancel),
                onCancel,
                color = Arsenal.colors.surface,
            )
        },
        confirmButton = {}
    )
}

private fun buildProgressText(
    downloadedBytes: Long,
    totalBytes: Long?,
    context: Context,
): String {
    return if (totalBytes != null) {
        listOf(
            Formatter.formatShortFileSize(context, downloadedBytes),
            Formatter.formatShortFileSize(context, totalBytes),
        ).joinToString(" / ")
    } else {
        Formatter.formatShortFileSize(context, downloadedBytes)
    }
}

@Preview
@Composable
fun OcrLanguagesScreenPreviewBasic() {
    OcrLanguagesScreenPreview(
        SettingsUiState(
            installedOcrLanguages = setOf("fra", "deu"),
            enabledOcrLanguages = setOf("fra")
        )
    )
}

@Preview
@Composable
fun OcrLanguagesScreenPreviewWithDownloadDialog() {
    OcrLanguagesScreenPreview(
        SettingsUiState(currentDownload =
            OcrDownloadUiState(OcrLanguage("eng"), 500_000, 1_200_000)
        )
    )
}

@Preview
@Composable
fun OcrLanguagesScreenPreviewWithDownloadError() {
    OcrLanguagesScreenPreview(
        SettingsUiState(currentDownload =
            OcrDownloadUiState(OcrLanguage("eng"), failed = true)
        )
    )
}

@Composable
fun OcrLanguagesScreenPreview(uiState: SettingsUiState) {
    FairScanTheme {
        OcrLanguagesScreen(uiState, {}, {}, {}, {})
    }
}
