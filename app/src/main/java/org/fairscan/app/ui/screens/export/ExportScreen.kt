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
package org.fairscan.app.ui.screens.export

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import kotlinx.collections.immutable.persistentListOf
import org.fairscan.app.R
import org.fairscan.app.THUMBNAIL_SIZE_DP
import org.fairscan.app.ui.Navigation
import org.fairscan.app.ui.components.AppOverflowMenu
import org.fairscan.app.ui.components.BackButton
import org.fairscan.app.ui.components.MainActionButton
import org.fairscan.app.ui.components.SecondaryPillButton
import org.fairscan.app.ui.components.isLandscape
import org.fairscan.app.ui.components.pageCountText
import org.fairscan.app.ui.components.rememberConfirmedNewScan
import org.fairscan.app.ui.dummyNavigation
import org.fairscan.app.ui.fakeDocument
import org.fairscan.app.ui.screens.settings.ExportFormat.PDF
import org.fairscan.app.ui.state.DocumentUiModel
import org.fairscan.app.ui.theme.FairScanTheme
import org.fairscan.app.ui.theme.LiquidGlassCard
import org.fairscan.app.ui.theme.tabular
import java.io.File
import java.io.IOException

@Composable
fun ExportScreenWrapper(
    navigation: Navigation,
    uiState: ExportUiState,
    currentDocument: DocumentUiModel,
    exportActions: ExportActions,
    onCloseScan: () -> Unit,
    onPreviewPdf: (File, String) -> Unit = { _, _ -> },
) {
    BackHandler { navigation.back() }

    LaunchedEffect(Unit) {
        exportActions.prepareExportIfNeeded()
    }
    DisposableEffect(Unit) {
        onDispose {
            exportActions.cancelPreparationJob()
        }
    }

    val onFilenameChange = { newName:String ->
        exportActions.setFilename(newName)
    }

    val requestCloseScan = rememberConfirmedNewScan(exportActions.hasUnexportedChanges, onCloseScan)
    val scope = rememberCoroutineScope()
    var showReexportConfirmDialog by remember { mutableStateOf(false) }

    if (showReexportConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showReexportConfirmDialog = false },
            title = { Text(stringResource(R.string.confirm_reexport_title)) },
            text = { Text(stringResource(R.string.confirm_reexport_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showReexportConfirmDialog = false
                        exportActions.save()
                    }
                ) {
                    Text(stringResource(R.string.export_again))
                }
            },
            dismissButton = {
                TextButton(onClick = { showReexportConfirmDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            }
        )
    }

    ExportScreen(
        onFilenameChange = onFilenameChange,
        uiState = uiState,
        currentDocument = currentDocument,
        navigation = navigation,
        onShare = {
            if (!uiState.isSaving) {
                exportActions.share()
            }
        },
        onSave = {
            if (!uiState.isSaving) {
                scope.launch {
                    val alreadyExported = uiState.savedBundle != null || !exportActions.hasUnexportedChanges()
                    if (alreadyExported) {
                        showReexportConfirmDialog = true
                    } else {
                        exportActions.save()
                    }
                }
            }
        },
        onOpen = exportActions.open,
        onShowInStorage = exportActions.showInStorage,
        onCloseScan = { if (!uiState.isSaving) requestCloseScan() },
        onPreviewPdf = onPreviewPdf,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    onFilenameChange: (String) -> Unit,
    uiState: ExportUiState,
    currentDocument: DocumentUiModel,
    navigation: Navigation,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onOpen: (SavedItem) -> Unit,
    onShowInStorage: (SavedBundle) -> Unit = {},
    onCloseScan: () -> Unit,
    onPreviewPdf: (File, String) -> Unit = { _, _ -> },
) {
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
                            text = stringResource(R.string.export_as, uiState.format),
                            style = MaterialTheme.typography.titleLarge,
                        )
                    },
                    navigationIcon = {
                        BackButton(
                            navigation.back,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    },
                    actions = {
                        TextButton(
                            onClick = onCloseScan,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Done,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.scan_new),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        AppOverflowMenu(
                            navigation,
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                )
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { innerPadding ->
        val containerModifier = Modifier
            .padding(innerPadding)
            .padding(horizontal = 16.dp)
        val onThumbnailClick = navigation.toDocumentScreen
        if (!isLandscape(LocalConfiguration.current)) {
            Column(
                modifier = containerModifier.fillMaxSize().padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                PdfInfosAndResultBar(uiState, currentDocument, onOpen, onShowInStorage, onThumbnailClick, onPreviewPdf)
                Spacer(Modifier.weight(1f)) // push buttons down
                MainActions(onFilenameChange, uiState, onShare, onSave, onCloseScan)
            }
        } else {
            Row(
                modifier = containerModifier.fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    PdfInfosAndResultBar(uiState, currentDocument, onOpen, onShowInStorage, onThumbnailClick, onPreviewPdf)
                }
                Column(modifier = Modifier.weight(1f)) {
                    MainActions(onFilenameChange, uiState, onShare, onSave, onCloseScan)
                }
            }

        }
    }
}

@Composable
private fun PdfInfosAndResultBar(
    uiState: ExportUiState,
    currentDocument: DocumentUiModel,
    onOpen: (SavedItem) -> Unit,
    onShowInStorage: (SavedBundle) -> Unit,
    onThumbnailClick: () -> Unit,
    onPreviewPdf: (File, String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

        PdfInfoCard {
            PdfInfos(uiState, currentDocument, onThumbnailClick)
            val pdfResult = uiState.result as? ExportResult.Pdf
            if (pdfResult != null && !uiState.isGenerating) {
                SecondaryPillButton(
                    onClick = { onPreviewPdf(pdfResult.file, uiState.filename) },
                    text = stringResource(R.string.preview_pdf),
                    icon = Icons.Default.Visibility,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            SaveStatusBar(uiState, onOpen, onShowInStorage)
        }

        uiState.error?.let {
            ErrorBar(it)
        }
    }

}

@Composable
private fun PdfInfoCard(
    content: @Composable ColumnScope.() -> Unit
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            content()
        }
    }
}

@Composable
private fun PdfInfos(
    uiState: ExportUiState,
    currentDocument: DocumentUiModel,
    onThumbnailClick: () -> Unit,
) {
    val result = uiState.result

    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        val thumbnail = currentDocument.thumbnail(0)
        thumbnail?.let {
            Card(
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier
                    .padding(4.dp)
                    .heightIn(max = THUMBNAIL_SIZE_DP.dp)
                    .widthIn(max = THUMBNAIL_SIZE_DP.dp)
            ) {
                Image(
                    bitmap = thumbnail.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.clickable { onThumbnailClick() }
                )
            }
        }
        // PDF infos
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val pageCount = result?.pageCount ?: uiState.progress?.totalPages
            pageCount?.let { count ->
                Text(
                    text = pageCountText(count),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                )
            }

            uiState.ocrActivation?.let { activated ->
                Text(
                    if (activated)
                        stringResource(R.string.text_recognition_enabled)
                    else
                        stringResource(R.string.text_recognition_disabled),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (uiState.blackAndWhiteAsJpeg) {
                Text(
                    stringResource(R.string.black_and_white_jpeg_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (uiState.isGenerating) {
                Text(
                    text = stringResource(R.string.creating_export),
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
                uiState.progress?.let { p ->
                    if (p.totalPages == 1) {
                        LinearProgressIndicator(modifier = Modifier.clip(CircleShape))
                    } else {
                        LinearProgressIndicator(
                            progress = { p.progress },
                            modifier = Modifier.clip(CircleShape)
                        )
                    }
                }
            } else if (result != null) {
                val context = LocalContext.current
                val formattedFileSize = formatFileSize(result.sizeInBytes, context)
                val sizeMessageKey =
                    if (result.files.size == 1) R.string.file_size else R.string.file_size_total
                Text(
                    text = stringResource(sizeMessageKey, formattedFileSize),
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SaveStatusBar(
    uiState: ExportUiState,
    onOpen: (SavedItem) -> Unit,
    onShowInStorage: (SavedBundle) -> Unit,
) {
    when {
        uiState.isSaving -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
            }
        }
        uiState.savedBundle != null -> {
            SaveInfoBar(uiState.savedBundle, onOpen, onShowInStorage)
        }
    }
}

@Composable
private fun FilenameTextField(
    filename: String,
    onFilenameChange: (String) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    OutlinedTextField(
        value = filename,
        onValueChange = onFilenameChange,
        label = { Text(stringResource(R.string.filename)) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
        trailingIcon = {
            if (filename.isNotEmpty()) {
                IconButton(onClick = {
                    onFilenameChange("")
                    focusRequester.requestFocus()
                }) {
                    Icon(Icons.Default.Clear, stringResource(R.string.clear_text))
                }
            }
        },
    )
}

@Composable
private fun MainActions(
    onFilenameChange: (String) -> Unit,
    uiState: ExportUiState,
    onShare: () -> Unit,
    onSave: () -> Unit,
    onCloseScan: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ActionSurface {
            FilenameTextField(uiState.filename, onFilenameChange)

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ExportButton(
                    onClick = onShare,
                    enabled = uiState.result != null,
                    isPrimary = !uiState.hasSavedOrShared,
                    icon = Icons.Default.Share,
                    text = stringResource(R.string.share),
                    modifier = Modifier.weight(1f)
                )
                ExportButton(
                    onClick = onSave,
                    enabled = uiState.result != null,
                    isPrimary = !uiState.hasSavedOrShared,
                    icon = Icons.Default.Download,
                    text = stringResource(R.string.save),
                    modifier = Modifier.weight(1f)
                        .alpha(if (uiState.isSaving) 0.6f else 1f)
                )
            }
        }
    }
}

@Composable
private fun ActionSurface(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(20.dp),
        contentPadding = PaddingValues(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            content()
        }
    }
}


@Composable
fun ExportButton(
    icon: ImageVector,
    text: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val containerColor by animateColorAsState(
        targetValue = if (isPrimary) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surface,
        label = "exportBtnBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isPrimary) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurface,
        label = "exportBtnContent"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isPrimary) Color.Transparent
        else MaterialTheme.colorScheme.outline,
        label = "exportBtnBorder"
    )

    Button(
        onClick = onClick,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        border = BorderStroke(1.dp, borderColor),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        enabled = enabled,
        modifier = modifier
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SaveInfoBar(
    savedBundle: SavedBundle,
    onOpen: (SavedItem) -> Unit,
    onShowInStorage: (SavedBundle) -> Unit,
) {
    val dirName = savedBundle.saveDir?.name ?: stringResource(R.string.download_dirname)
    val items = savedBundle.items
    val nbFiles = items.size
    val firstFileName = items[0].fileName
    val message =
        if (nbFiles == 1)
            stringResource(R.string.file_saved_to, firstFileName, dirName)
        else
            LocalResources.current.getQuantityString(
                R.plurals.files_saved_to, nbFiles, nbFiles, dirName)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
            ) {
                SecondaryPillButton(
                    onClick = { onShowInStorage(savedBundle) },
                    text = stringResource(R.string.show_in_storage),
                    icon = Icons.Default.FolderOpen,
                )
                if (nbFiles == 1) {
                    MainActionButton(
                        onClick = { onOpen(items[0]) },
                        text = stringResource(R.string.open),
                        icon = Icons.AutoMirrored.Filled.OpenInNew,
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorBar(error: ExportError) {
    val (summary, details) = error.toDisplayText()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                RoundedCornerShape(16.dp)
            )
            .border(
                1.dp,
                MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
                RoundedCornerShape(16.dp)
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f)
            )

            if (details != null) {
                IconButton(
                    onClick = {
                        val clipboard =
                            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val text = buildString {
                            append(summary)
                            append("\n\n")
                            append(details)
                        }
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText("Export error", text)
                        )
                    },
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = stringResource(R.string.copy_logs),
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        if (details != null) {
            Text(
                text = details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun ExportError.toDisplayText(): Pair<String, String?> {
    return when (this) {
        is ExportError.OnPrepareOrShare -> {
            val summary = message
            val details = throwable.message
            summary to details
        }

        is ExportError.OnSave -> {
            val summary = stringResource(messageRes)
            val contextLines = buildErrorContextLines(saveDir)
            val details = buildString {
                if (contextLines.isNotEmpty()) {
                    append(contextLines.joinToString("\n"))
                }
                throwable?.message?.let {
                    if (isNotEmpty()) append("\n\n")
                    append(it)
                }
            }.ifEmpty { null }

            summary to details
        }
    }
}

@Composable
private fun buildErrorContextLines(
    saveDir: SaveDir?,
): List<String> {
    val defaultDirName = stringResource(R.string.download_dirname)

    val folderLine = when {
        saveDir == null ->
            stringResource(R.string.error_context_folder, defaultDirName)

        saveDir.name != null ->
            stringResource(R.string.error_context_folder, saveDir.name)

        else -> null
    }

    val providerLine = saveDir?.uri?.authority
        ?.let(::providerLabel)
        ?.let { stringResource(R.string.error_context_provider, it) }

    return listOfNotNull(folderLine, providerLine)
}

fun providerLabel(authority: String): String =
    when {
        authority.contains("nextcloud", ignoreCase = true) ->
            "Nextcloud"
        authority == "com.android.externalstorage.documents" ->
            "Local storage"
        else ->
            authority
    }

fun formatFileSize(sizeInBytes: Long?, context: Context): String {
    return if (sizeInBytes == null) context.getString(R.string.unknown_size)
    else Formatter.formatShortFileSize(context, sizeInBytes)
}

@Preview
@Composable
fun PreviewExportScreenDuringGeneration() {
    ExportPreviewToCustomize(
        uiState = ExportUiState(
            isGenerating = true,
            progress = ExportProgress(1, 3),
            ocrActivation = true,
        )
    )
}

@Preview
@Composable
fun PreviewExportScreenAfterGeneration() {
    val file = File("fake.pdf")
    ExportPreviewToCustomize(
        uiState = ExportUiState(
            result = ExportResult.Pdf(file, 442897L, 3),
            ocrActivation = false,
        ),
    )
}

@Preview
@Composable
fun PreviewExportScreenAfterSave() {
    val file = File("fake.pdf")
    ExportPreviewToCustomize(
        uiState = ExportUiState(
            result = ExportResult.Pdf(file, 442897L, 3),
            savedBundle = SavedBundle(
                listOf(SavedItem(file.toUri(),  "12345.pdf", PDF))
            ),
        ),
    )
}

@Preview
@Composable
fun ExportScreenPreviewWithError() {
    ExportPreviewToCustomize(
        ExportUiState(error =
            ExportError.OnPrepareOrShare("PDF generation failed", IOException("Boom")))
    )
}

@Preview(showBackground = true, widthDp = 720, heightDp = 360)
@Composable
fun PreviewExportScreenAfterSaveHorizontal() {
    val file = File("fake.pdf")
    ExportPreviewToCustomize(
        uiState = ExportUiState(
            result = ExportResult.Pdf(file, 442897L, 3),
            savedBundle = SavedBundle(
                listOf(SavedItem(file.toUri(), "my_file.pdf", PDF)),
                SaveDir("fil:///root/dir".toUri() ,"MyVeryVeryLongDirectoryName")),
        ),
    )
}

@Composable
fun ExportPreviewToCustomize(uiState: ExportUiState) {
    FairScanTheme {
        ExportScreen(
            onFilenameChange = {_->},
            uiState = uiState,
            currentDocument = fakeDocument(
                persistentListOf("gallica.bnf.fr-bpt6k5530456s-1"),
                LocalContext.current
            ),
            navigation = dummyNavigation(),
            onShare = {},
            onSave = {},
            onOpen = {},
            onCloseScan = {},
        )
    }
}
