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

import app.arsenal.ui.Arsenal
import app.arsenal.ui.InkButton
import app.arsenal.ui.Label
import app.arsenal.ui.Panel
import app.arsenal.ui.SectionHeading
import app.arsenal.ui.paper
import androidx.compose.foundation.border
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.fairscan.app.R
import org.fairscan.app.data.OcrLanguage
import org.fairscan.app.domain.ExportQuality
import org.fairscan.app.ui.Navigation
import org.fairscan.app.ui.dummyNavigation
import org.fairscan.app.ui.theme.FairScanTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onDefaultColorModeChanged: (DefaultColorMode) -> Unit,
    onChooseDirectoryClick: () -> Unit,
    onResetExportDirClick: () -> Unit,
    onExportFormatChanged: (ExportFormat) -> Unit,
    onExportQualityChanged: (ExportQuality) -> Unit,
    onDefaultFileNameStyleChanged: (DefaultFilenameStyle) -> Unit,
    navigation: Navigation,
) {
    BackHandler { navigation.back() }
    Scaffold(containerColor = Color.Transparent, modifier = Modifier.paper()) { paddingValues ->
        SettingsContent(
            uiState,
            onDefaultColorModeChanged,
            onChooseDirectoryClick,
            onResetExportDirClick,
            onExportFormatChanged,
            onExportQualityChanged,
            onDefaultFileNameStyleChanged,
            navigation,
            modifier = Modifier.padding(paddingValues),
        )
    }
}

@Composable
private fun SettingsContent(
    uiState: SettingsUiState,
    onDefaultColorModeChanged: (DefaultColorMode) -> Unit,
    onChooseDirectoryClick: () -> Unit,
    onResetExportDirClick: () -> Unit,
    onExportFormatChanged: (ExportFormat) -> Unit,
    onExportQualityChanged: (ExportQuality) -> Unit,
    onDefaultFileNameStyleChanged: (DefaultFilenameStyle) -> Unit,
    navigation: Navigation,
    modifier: Modifier = Modifier,
) {
    val displayLocale = Locale.current.platformLocale
    val export = uiState.export
    val (folderLabel, folderLabelColor) = when {
        export.dirUri == null ->
            stringResource(R.string.download_dirname) to
                    MaterialTheme.colorScheme.onSurface

        export.dirName != null ->
            export.dirName to
                    MaterialTheme.colorScheme.onSurface

        else ->
            stringResource(R.string.export_folder_permission_lost) to
                    MaterialTheme.colorScheme.error
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(Arsenal.gap),
    ) {
        val context = LocalResources.current

        SectionHeading(stringResource(R.string.settings))
        Label(stringResource(R.string.settings_section_scan))

        SingleChoiceSetting(
            title = stringResource(R.string.color_mode_default),
            entries = DefaultColorMode.entries,
            onValueChanged = onDefaultColorModeChanged,
            label = { t -> context.getString(t.labelResource) },
            selectedValue = uiState.defaultColorMode,
        )

        Label(stringResource(R.string.settings_section_export))

        DirectorySettingItem(
            label = stringResource(R.string.export_directory),
            folderLabel,
            folderLabelColor,
            onClick = onChooseDirectoryClick,
        )

        if (export.dirUri != null) {
            InkButton(
                stringResource(R.string.reset_to_default),
                onResetExportDirClick,
                color = Arsenal.colors.surface,
            )
        }

        SingleChoiceSetting(
            title = stringResource(R.string.export_quality),
            entries = ExportQuality.entries.reversed(),
            selectedValue = export.quality,
            onValueChanged = onExportQualityChanged,
            label = { t -> context.getString(t.labelResource) },
        )

        SingleChoiceSetting(
            title = stringResource(R.string.export_format),
            entries = ExportFormat.entries,
            selectedValue = export.format,
            onValueChanged = onExportFormatChanged,
            label = { it.name },
        )

        SingleChoiceSetting(
            title = stringResource(R.string.settings_default_filename),
            entries = DefaultFilenameStyle.entries,
            selectedValue = export.filenameStyle,
            onValueChanged = onDefaultFileNameStyleChanged,
            label = { it.filename() },
        )
        Label(stringResource(R.string.settings_section_ocr))

        SettingPanel(
            title = stringResource(R.string.settings_ocr_languages),
            value = uiState.enabledOcrLanguages
                .map { OcrLanguage(it).displayName(displayLocale) }
                .sorted()
                .joinToString(" • ")
                .ifEmpty { stringResource(R.string.settings_ocr_languages_disabled) },
            onClick = { navigation.toOcrLanguagesScreen() },
        )
    }
}

/** A setting: what it is, what it is set to, and a tap to change it. */
@Composable
private fun SettingPanel(title: String, value: String, onClick: () -> Unit) {
    Panel(Modifier.fillMaxWidth(), onClick = onClick) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun <T> SingleChoiceSetting(
    title: String,
    entries: List<T>,
    selectedValue: T,
    onValueChanged: (T) -> Unit,
    label: (T) -> String,
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }

    SettingPanel(title, label(selectedValue)) { showDialog = true }

    if (showDialog) {
        AlertDialog(
            modifier = Modifier.border(Arsenal.border, Arsenal.colors.ink, Arsenal.shape),
            containerColor = Arsenal.colors.surface,
            onDismissRequest = {
                showDialog = false
            },
            title = {
                Text(title)
            },
            text = {
                Column {
                    entries.forEach { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onValueChanged(entry)
                                    showDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedValue == entry,
                                onClick = {
                                    onValueChanged(entry)
                                    showDialog = false
                                }
                            )

                            Text(
                                text = label(entry),
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {}
        )
    }
}

@Composable
fun DirectorySettingItem(
    label: String,
    folderLabel: String,
    folderLabelColor: Color,
    onClick: () -> Unit,
) {
    Panel(Modifier.fillMaxWidth(), onClick = onClick) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = folderLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = folderLabelColor,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Default.Folder,
                contentDescription = stringResource(R.string.change_directory),
            )
        }
    }
}

@Preview
@Preview(heightDp = 780)
@Composable
fun SettingsScreenPreviewWithoutDir() {
    SettingsScreenPreview(SettingsUiState(
        installedOcrLanguages = setOf("fra", "eng", "deu"),
        enabledOcrLanguages = setOf("fra", "eng")
    ))
}

@Preview
@Composable
fun SettingsScreenPreviewWithDir() {
    SettingsScreenPreview(
        SettingsUiState(export= ExportSettingsUiState(dirUri = "content://root/dir"))
    )
}

@Composable
fun SettingsScreenPreview(uiState: SettingsUiState) {
    FairScanTheme {
        SettingsScreen(
            uiState,
            onDefaultColorModeChanged = {},
            onChooseDirectoryClick = {},
            onResetExportDirClick = {},
            onExportFormatChanged = {},
            onExportQualityChanged = {},
            onDefaultFileNameStyleChanged = {},
            navigation = dummyNavigation(),
        )
    }
}
