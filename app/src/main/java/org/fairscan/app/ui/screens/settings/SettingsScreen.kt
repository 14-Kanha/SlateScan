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

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import org.fairscan.app.ui.components.BackButton
import org.fairscan.app.ui.dummyNavigation
import org.fairscan.app.ui.theme.AppThemeMode
import org.fairscan.app.ui.theme.FairScanTheme
import org.fairscan.app.ui.theme.LiquidGlassCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    onOcrEnabledChanged: (Boolean) -> Unit = {},
    onDefaultColorModeChanged: (DefaultColorMode) -> Unit,
    onChooseDirectoryClick: () -> Unit,
    onResetExportDirClick: () -> Unit,
    onExportFormatChanged: (ExportFormat) -> Unit,
    onExportQualityChanged: (ExportQuality) -> Unit,
    onDefaultFileNameStyleChanged: (DefaultFilenameStyle) -> Unit,
    navigation: Navigation,
) {
    BackHandler { navigation.back() }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    title = {
                        Text(
                            text = stringResource(R.string.settings),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    navigationIcon = {
                        BackButton(
                            navigation.back,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    },
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { paddingValues ->
        SettingsContent(
            uiState = uiState,
            onThemeModeChanged = onThemeModeChanged,
            onOcrEnabledChanged = onOcrEnabledChanged,
            onDefaultColorModeChanged = onDefaultColorModeChanged,
            onChooseDirectoryClick = onChooseDirectoryClick,
            onResetExportDirClick = onResetExportDirClick,
            onExportFormatChanged = onExportFormatChanged,
            onExportQualityChanged = onExportQualityChanged,
            onDefaultFileNameStyleChanged = onDefaultFileNameStyleChanged,
            navigation = navigation,
            modifier = Modifier.padding(paddingValues),
        )
    }
}

@Composable
private fun SettingsContent(
    uiState: SettingsUiState,
    onThemeModeChanged: (AppThemeMode) -> Unit,
    onOcrEnabledChanged: (Boolean) -> Unit,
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
            stringResource(R.string.download_dirname) to MaterialTheme.colorScheme.onSurface

        export.dirName != null ->
            export.dirName to MaterialTheme.colorScheme.onSurface

        else ->
            stringResource(R.string.export_folder_permission_lost) to MaterialTheme.colorScheme.error
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        val context = LocalResources.current

        SettingsSection(title = stringResource(R.string.settings_section_appearance)) {
            SingleChoiceSetting(
                title = stringResource(R.string.theme_mode),
                entries = AppThemeMode.entries,
                selectedValue = uiState.themeMode,
                onValueChanged = onThemeModeChanged,
                label = { mode ->
                    when (mode) {
                        AppThemeMode.MINIMAL_MONO -> context.getString(R.string.theme_minimal_mono)
                        AppThemeMode.SYSTEM -> context.getString(R.string.theme_system)
                        AppThemeMode.LIGHT -> context.getString(R.string.theme_light)
                        AppThemeMode.DARK -> context.getString(R.string.theme_dark)
                    }
                },
            )
        }

        SettingsSection(title = stringResource(R.string.settings_section_scan)) {
            SingleChoiceSetting(
                title = stringResource(R.string.color_mode_default),
                entries = DefaultColorMode.entries,
                onValueChanged = onDefaultColorModeChanged,
                label = { t -> context.getString(t.labelResource) },
                selectedValue = uiState.defaultColorMode,
            )
        }

        SettingsSection(title = stringResource(R.string.settings_section_export)) {
            DirectorySettingItem(
                label = stringResource(R.string.export_directory),
                folderLabel = folderLabel,
                folderLabelColor = folderLabelColor,
                onClick = onChooseDirectoryClick,
            )

            if (export.dirUri != null) {
                TextButton(
                    onClick = onResetExportDirClick,
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    Text(stringResource(R.string.reset_to_default))
                }
            }

            SettingsDivider()

            SingleChoiceSetting(
                title = stringResource(R.string.export_quality),
                entries = ExportQuality.entries.reversed(),
                selectedValue = export.quality,
                onValueChanged = onExportQualityChanged,
                label = { t -> context.getString(t.labelResource) },
            )

            SettingsDivider()

            SingleChoiceSetting(
                title = stringResource(R.string.export_format),
                entries = ExportFormat.entries,
                selectedValue = export.format,
                onValueChanged = onExportFormatChanged,
                label = { it.name },
            )

            SettingsDivider()

            SingleChoiceSetting(
                title = stringResource(R.string.settings_default_filename),
                entries = DefaultFilenameStyle.entries,
                selectedValue = export.filenameStyle,
                onValueChanged = onDefaultFileNameStyleChanged,
                label = { it.filename() },
            )
        }

        SettingsSection(title = stringResource(R.string.settings_section_ocr)) {
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = {
                    Text(
                        text = stringResource(R.string.ocr_enable_title),
                        style = MaterialTheme.typography.bodyLarge
                    )
                },
                trailingContent = {
                    Switch(
                        checked = uiState.isOcrEnabled,
                        onCheckedChange = onOcrEnabledChanged
                    )
                },
                modifier = Modifier.clickable { onOcrEnabledChanged(!uiState.isOcrEnabled) }
            )
            SettingsDivider()
            ListItem(
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                headlineContent = {
                    Text(
                        text = stringResource(R.string.settings_ocr_languages),
                        style = MaterialTheme.typography.bodyLarge
                    )
                },
                supportingContent = {
                    Text(
                        text = uiState.enabledOcrLanguages
                            .map { OcrLanguage(it).displayName(displayLocale) }
                            .sorted()
                            .joinToString(" · ")
                            .ifEmpty { stringResource(R.string.settings_ocr_languages_disabled) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                trailingContent = {
                    Icon(
                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                modifier = Modifier.clickable { navigation.toOcrLanguagesScreen() }
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        LiquidGlassCard(
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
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

    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = {
            Text(title, style = MaterialTheme.typography.bodyLarge)
        },
        supportingContent = {
            Text(
                text = label(selectedValue),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        modifier = Modifier.clickable {
            showDialog = true
        }
    )

    if (showDialog) {
        val shape = RoundedCornerShape(22.dp)
        AlertDialog(
            shape = shape,
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
            onDismissRequest = {
                showDialog = false
            },
            title = {
                Text(title, style = MaterialTheme.typography.titleLarge)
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
                                style = MaterialTheme.typography.bodyLarge,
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
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge
        )

        Spacer(Modifier.height(8.dp))

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = folderLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = folderLabelColor,
                )

                Icon(
                    Icons.Default.Folder,
                    contentDescription = stringResource(R.string.change_directory),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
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
        SettingsUiState(export = ExportSettingsUiState(dirUri = "content://root/dir"))
    )
}

@Composable
fun SettingsScreenPreview(uiState: SettingsUiState) {
    FairScanTheme {
        SettingsScreen(
            uiState,
            onThemeModeChanged = {},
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
