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
package org.fairscan.app

import android.Manifest
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.net.Uri
import android.os.Build.VERSION.SDK_INT
import android.os.Build.VERSION_CODES.Q
import android.os.Bundle
import android.provider.DocumentsContract
import android.util.Log
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat.checkSelfPermission
import androidx.core.net.toFile
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fairscan.app.data.FileLogger
import org.fairscan.app.data.ImageRepository
import org.fairscan.app.data.ScanHistoryRepository
import org.fairscan.app.ui.Navigation
import org.fairscan.app.ui.Screen
import org.fairscan.app.ui.components.rememberCameraPermissionState
import org.fairscan.app.ui.components.rememberConfirmedNewScan
import org.fairscan.app.ui.screens.LibrariesScreen
import org.fairscan.app.ui.screens.HomeScreen
import org.fairscan.app.ui.screens.ResumeScanScreen
import org.fairscan.app.ui.screens.ScanHistoryScreen
import org.fairscan.imageprocessing.ImageSize
import org.fairscan.imageprocessing.Mode
import org.fairscan.imageprocessing.Quad
import org.fairscan.imageprocessing.detectDocumentQuad
import org.fairscan.imageprocessing.scaledTo
import org.fairscan.app.ui.screens.about.AboutEvent
import org.fairscan.app.ui.screens.about.AboutScreen
import org.fairscan.app.ui.screens.about.AboutViewModel
import org.fairscan.app.ui.screens.about.createEmailWithImageIntent
import org.fairscan.app.ui.screens.camera.CameraEvent
import org.fairscan.app.ui.screens.camera.CameraScreen
import org.fairscan.app.ui.screens.camera.CameraViewModel
import org.fairscan.app.ui.screens.crop.CropScreen
import org.fairscan.app.ui.screens.document.DocumentScreen
import org.fairscan.app.ui.screens.export.ExportActions
import org.fairscan.app.ui.screens.export.ExportEvent
import org.fairscan.app.ui.screens.export.ExportResult
import org.fairscan.app.ui.screens.export.ExportScreenWrapper
import org.fairscan.app.ui.screens.export.ExportViewModel
import org.fairscan.app.ui.screens.export.PdfViewerScreen
import org.fairscan.app.ui.screens.settings.OcrLanguagesScreen
import org.fairscan.app.ui.screens.settings.SettingsScreen
import org.fairscan.app.ui.screens.settings.SettingsUiState
import org.fairscan.app.ui.screens.settings.SettingsViewModel
import org.fairscan.app.ui.theme.FairScanTheme
import org.opencv.android.OpenCVLoader
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var cameraViewModel: CameraViewModel
    private lateinit var viewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initLibraries()

        val appContainer = AppContainerHolder.instance
        appContainer.ensureScanningInitialized()
        val launchMode = resolveLaunchMode(intent)

        val sessionViewModel: SessionViewModel by viewModels {
            SessionViewModelFactory(
                application = application,
                launchMode = launchMode,
                appContainer = appContainer
            )
        }

        val imageRepository = sessionViewModel.imageRepository
        viewModel = viewModels<MainViewModel> {
            appContainer.viewModelFactory {
                MainViewModel(imageRepository, appContainer.logger)
            }
        }.value
        val exportViewModel: ExportViewModel by viewModels {
            appContainer.viewModelFactory {
                ExportViewModel(appContainer, imageRepository)
            }
        }
        val aboutViewModel: AboutViewModel by viewModels {
            appContainer.viewModelFactory {
                AboutViewModel(appContainer, imageRepository)
            }
        }
        cameraViewModel = viewModels<CameraViewModel> { appContainer.cameraViewModelFactory }.value

        val settingsViewModel: SettingsViewModel
            by viewModels { appContainer.settingsViewModelFactory }
        lifecycleScope.launch(Dispatchers.IO) {
            exportViewModel.cleanUpOldPreparedFiles(1000 * 3600)
        }
        enableEdgeToEdge()
        setContent {
            val logger = appContainer.logger
            val context = LocalContext.current
            val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
            val liveAnalysisState by cameraViewModel.liveAnalysisState.collectAsStateWithLifecycle()
            val importState by cameraViewModel.importState.collectAsStateWithLifecycle()
            val document by viewModel.documentUiModel.collectAsStateWithLifecycle()
            val documentUiState by viewModel.documentUiState.collectAsStateWithLifecycle()
            val cropInitialState by viewModel.cropInitState.collectAsStateWithLifecycle()
            val exportUiState by exportViewModel.uiState.collectAsStateWithLifecycle()
            val settingsUiState by settingsViewModel.uiState.collectAsStateWithLifecycle()
            val cameraPermission = rememberCameraPermissionState()
            val scanHistoryRepo = androidx.compose.runtime.remember { ScanHistoryRepository(applicationContext) }
            var activeFolderId by rememberSaveable { mutableStateOf<String?>(null) }
            val detectQuadSuspend: suspend (android.graphics.Bitmap) -> Quad? = { bmp ->
                withContext(Dispatchers.IO) {
                    val seg = appContainer.imageSegmentationService.runSegmentationAndReturn(bmp)?.segmentation
                    if (seg != null) {
                        val raw = detectDocumentQuad(seg, ImageSize(bmp.width, bmp.height), Mode.CAPTURE)
                        raw?.scaledTo(seg.width, seg.height, 1, 1)
                    } else null
                }
            }
            LaunchedEffect(document) {
                if (document.pageCount() > 0) {
                    viewModel.syncActiveSessionToHistory(scanHistoryRepo, activeFolderId)
                }
            }
            LaunchedEffect(exportUiState.result) {
                val pdfResult = exportUiState.result as? ExportResult.Pdf
                if (pdfResult != null && pdfResult.file.exists() && !exportUiState.isGenerating) {
                    val thumbBytes = document.thumbnail(0)?.let { bmp ->
                        java.io.ByteArrayOutputStream().use { out ->
                            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out)
                            out.toByteArray()
                        }
                    }
                    withContext(Dispatchers.IO) {
                        runCatching {
                            if (pdfResult.file.exists()) {
                                scanHistoryRepo.archivePdf(
                                    sourceFile = pdfResult.file,
                                    title = exportUiState.filename.ifBlank { pdfResult.file.nameWithoutExtension },
                                    pageCount = pdfResult.pageCount,
                                    sourceKey = viewModel.activeSessionId.value ?: pdfResult.file.name,
                                    folderId = activeFolderId,
                                    thumbnailBytes = thumbBytes,
                                )
                            }
                        }.onFailure { e ->
                            logger.e("ArchivePdf", "Failed to archive PDF", e)
                        }
                    }
                }
            }
            CollectCameraEvents(cameraViewModel, viewModel)
            CollectExportEvents(context, exportViewModel)
            CollectAboutEvents(context, aboutViewModel, imageRepository)

            FairScanTheme(
                themeMode = settingsUiState.themeMode,
                forceDarkSystemBars = currentScreen is Screen.Main.Camera ||
                    currentScreen is Screen.Main.EditImage,
            ) {
                val navigation = navigation(viewModel, launchMode)
                val onExportClick = if (launchMode == LaunchMode.EXTERNAL_SCAN_TO_PDF) {
                    {
                        lifecycleScope.launch {
                            try {
                                val result = exportViewModel.generatePdfForExternalCall()
                                sendActivityResult(result)
                            } catch (e: Exception) {
                                val message = "Export failed"
                                showToast(message)
                                appContainer.logger.e("MainActivity", message, e)
                                return@launch
                            }
                            viewModel.startNewDocument()
                            finish()
                        }
                        Unit
                    }
                } else {
                    navigation.toExportScreen
                }

                AnimatedContent(
                    targetState = currentScreen,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(220)) +
                            scaleIn(initialScale = 0.985f, animationSpec = tween(220))) togetherWith
                            fadeOut(animationSpec = tween(160))
                    },
                    contentKey = { screen -> screen?.let { it::class } ?: "loading" },
                    label = "screenTransition"
                ) { targetScreen ->
                    when (targetScreen) {
                    null -> {
                        // waiting to load pages to get an initial screen
                    }
                    is Screen.Main.Home -> {
                        val homeImportLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.GetMultipleContents()
                        ) { uris ->
                            if (uris.isNotEmpty()) {
                                viewModel.navigateTo(Screen.Main.Camera)
                                cameraViewModel.importPhotos(uris)
                            }
                        }
                        val homeOpenDocLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.OpenDocument()
                        ) { uri ->
                            if (uri != null) {
                                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                                runCatching { contentResolver.takePersistableUriPermission(uri, flags) }
                                val docName = DocumentFile.fromSingleUri(context, uri)?.name ?: "Document"
                                val tempPdf = File(cacheDir, "opened_preview.pdf")
                                runCatching {
                                    contentResolver.openInputStream(uri)?.use { input ->
                                        tempPdf.outputStream().use { output -> input.copyTo(output) }
                                    }
                                    viewModel.navigateTo(Screen.Overlay.PdfPreview(tempPdf.absolutePath, docName, isReadOnly = true))
                                }.onFailure {
                                    showToast(getString(R.string.pdf_viewer_error))
                                }
                            }
                        }
                        HomeScreen(
                            repository = scanHistoryRepo,
                            navigation = navigation,
                            activeFolderId = activeFolderId,
                            onSelectFolder = { activeFolderId = it },
                            onScanClick = {
                                viewModel.startNewDocument()
                                viewModel.navigateTo(Screen.Main.Camera)
                            },
                            onImportPhotosClick = {
                                viewModel.startNewDocument()
                                homeImportLauncher.launch("image/*")
                            },
                            onOpenPdfPickerClick = { homeOpenDocLauncher.launch(arrayOf("application/pdf")) },
                            onOpenDocument = { doc ->
                                viewModel.openSavedDocument(doc, scanHistoryRepo) {
                                    viewModel.navigateTo(
                                        Screen.Overlay.PdfPreview(
                                            filePath = doc.filePath,
                                            title = doc.title,
                                            isReadOnly = true,
                                        )
                                    )
                                }
                            },
                            onSharePdf = { file ->
                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    file
                                )
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_document)))
                            },
                        )
                    }
                    is Screen.Main.ResumeScan -> {
                        val requestNewScan = rememberConfirmedNewScan(exportViewModel::hasUnexportedChanges) {
                            viewModel.startNewDocument()
                            navigation.toCameraScreen()
                        }
                        ResumeScanScreen(
                            currentDocument = documentUiState,
                            onResumeScan = navigation.toCameraScreen,
                            onStartNewScan = requestNewScan
                        )
                    }
                    is Screen.Main.Camera -> {
                        val pickMultiple = rememberLauncherForActivityResult(
                            ActivityResultContracts.GetMultipleContents()) {
                                uris -> cameraViewModel.importPhotos(uris)
                            }
                        val openDocumentLauncher = rememberLauncherForActivityResult(
                            ActivityResultContracts.OpenDocument()
                        ) { uri ->
                            if (uri != null) {
                                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                                runCatching { contentResolver.takePersistableUriPermission(uri, flags) }
                                val docName = DocumentFile.fromSingleUri(context, uri)?.name ?: "Document"
                                val tempPdf = File(cacheDir, "opened_preview.pdf")
                                runCatching {
                                    contentResolver.openInputStream(uri)?.use { input ->
                                        tempPdf.outputStream().use { output -> input.copyTo(output) }
                                    }
                                    viewModel.navigateTo(Screen.Overlay.PdfPreview(tempPdf.absolutePath, docName, isReadOnly = true))
                                }.onFailure {
                                    showToast(getString(R.string.pdf_viewer_error))
                                }
                            }
                        }
                        CameraScreen(
                            viewModel,
                            cameraViewModel,
                            navigation,
                            liveAnalysisState,
                            importState,
                            onImageAnalyzed = { image -> cameraViewModel.liveAnalysis(image) },
                            onFinalizePressed = onExportClick,
                            cameraPermission = cameraPermission,
                            onImportClicked = {
                                cameraViewModel.onImportClicked()
                                pickMultiple.launch("image/*")
                            },
                            onOpenDocumentClicked = {
                                openDocumentLauncher.launch(arrayOf("application/pdf"))
                            },
                            onHistoryClicked = {
                                viewModel.navigateTo(Screen.Overlay.ScanHistory)
                            },
                            isOcrEnabled = settingsUiState.isOcrEnabled,
                            onOcrToggled = {
                                val next = !settingsUiState.isOcrEnabled
                                settingsViewModel.setOcrEnabled(next)
                                if (next && settingsUiState.enabledOcrLanguages.isEmpty()) {
                                    navigation.toOcrLanguagesScreen()
                                }
                            }
                        )
                    }
                    is Screen.Main.EditImage -> {
                        CropScreen(
                            pageId = documentUiState.currentPage?.key?.pageId ?: "",
                            initState = cropInitialState,
                            navigation = navigation,
                            onUpdatePageQuad = { quad -> viewModel.setCurrentPageUserQuad(quad) },
                            onAutoDetectQuad = detectQuadSuspend,
                        )
                    }
                    is Screen.Main.Document -> {
                        DocumentScreen (
                            uiState = documentUiState,
                            navigation = navigation,
                            onExportClick = onExportClick,
                            onDeleteImage =  { viewModel.deleteCurrentPage() },
                            onDeleteAll = { viewModel.deleteAllPages() },
                            onRotateImage = { clockwise -> viewModel.rotateCurrentPage(clockwise) },
                            onColorModeSelected = { viewModel.setCurrentPageColorMode(it) },
                            onCropClick = { viewModel.onClickOnCropButton() },
                            onAutoCropClick = { viewModel.autoCropCurrentPage(detectQuadSuspend) },
                            onRescanClick = { viewModel.startRescanPage(documentUiState.currentPageIndex) },
                            onPageReorder = { id, newIndex -> viewModel.movePage(id, newIndex) },
                            onPageSelected = viewModel::onPageSelected
                        )
                    }
                    is Screen.Main.Export -> {
                        ExportScreenWrapper(
                            navigation = navigation,
                            uiState = exportUiState,
                            currentDocument = document,
                            exportActions = ExportActions(
                                prepareExportIfNeeded = exportViewModel::prepareExportIfNeeded,
                                setFilename = exportViewModel::setFilename,
                                share = { exportViewModel.onShareClicked() },
                                save = { exportViewModel.onSaveClicked() },
                                open = { item -> openUri(item.uri, item.format.mimeType, logger) },
                                showInStorage = { bundle -> showInStorage(bundle, logger) },
                                cancelPreparationJob = exportViewModel::cancelPreparationJob,
                                hasUnexportedChanges = exportViewModel::hasUnexportedChanges,
                            ),
                            onCloseScan = {
                                exportViewModel.resetFilename()
                                viewModel.startNewDocument()
                                viewModel.navigateTo(Screen.Main.Home)
                            },
                            onPreviewPdf = { file, title ->
                                viewModel.navigateTo(Screen.Overlay.PdfPreview(file.absolutePath, title))
                            }
                        )
                    }
                    is Screen.Overlay.About -> {
                        LaunchedEffect(Unit) {
                            aboutViewModel.refreshLastCapturedImageState()
                        }
                        val aboutUiState by aboutViewModel.uiState.collectAsStateWithLifecycle()
                        AboutScreen(
                            aboutUiState = aboutUiState,
                            onBack = navigation.back,
                            onCopyLogs = { aboutViewModel.onCopyLogsClicked() },
                            onContactWithLastImageClicked =
                                { aboutViewModel.onContactWithLastImageClicked() },
                            onStartActivity = { intent ->
                                try {
                                    startActivity(intent)
                                } catch (_: ActivityNotFoundException) {
                                    showToast(getString(R.string.error_occurred))
                                }
                            },
                            onViewLibraries = navigation.toLibrariesScreen)
                    }
                    is Screen.Overlay.Libraries -> {
                        LibrariesScreen(onBack = navigation.back)
                    }
                    is Screen.Overlay.Settings -> {
                        SettingsScreenWrapper(settingsUiState, settingsViewModel, navigation, logger)
                    }
                    is Screen.Overlay.OcrLanguages -> {
                        OcrLanguagesScreen(
                            uiState = settingsUiState,
                            onBack = navigation.back,
                            onLanguageClick = settingsViewModel::onLanguageClick,
                            onRemoveLanguage = settingsViewModel::onRemoveLanguage,
                            onCancelOcrDownload = settingsViewModel::cancelOcrDownload,
                        )
                    }
                    is Screen.Overlay.PdfPreview -> {
                        val previewFile = File(targetScreen.filePath)
                        val isReadOnly = targetScreen.isReadOnly
                        if (!isReadOnly) {
                            LaunchedEffect(document) {
                                exportViewModel.prepareExportIfNeeded()
                            }
                        }
                        val activePdf = if (isReadOnly) {
                            previewFile
                        } else {
                            (exportUiState.result as? ExportResult.Pdf)?.file ?: previewFile
                        }
                        PdfViewerScreen(
                            file = activePdf,
                            title = if (isReadOnly) targetScreen.title else exportUiState.filename.ifBlank { targetScreen.title },
                            isRegenerating = !isReadOnly && exportUiState.isGenerating,
                            showEditToolbar = !isReadOnly,
                            documentUiState = documentUiState,
                            onColorModeSelected = { pageIndex, mode ->
                                if (!isReadOnly) {
                                    viewModel.onPageSelected(pageIndex)
                                    viewModel.setCurrentPageColorMode(mode) {
                                        exportViewModel.prepareExportIfNeeded()
                                    }
                                }
                            },
                            onCropPage = { pageIndex ->
                                if (!isReadOnly) {
                                    viewModel.onPageSelected(pageIndex)
                                    viewModel.onClickOnCropButton()
                                }
                            },
                            onAutoCropPage = { pageIndex ->
                                if (!isReadOnly) {
                                    viewModel.onPageSelected(pageIndex)
                                    viewModel.autoCropCurrentPage(detectQuadSuspend) {
                                        exportViewModel.prepareExportIfNeeded()
                                    }
                                }
                            },
                            onRotatePage = { pageIndex, clockwise ->
                                if (!isReadOnly) {
                                    viewModel.onPageSelected(pageIndex)
                                    viewModel.rotateCurrentPage(clockwise) {
                                        exportViewModel.prepareExportIfNeeded()
                                    }
                                }
                            },
                            onDeletePage = { pageIndex ->
                                if (!isReadOnly) {
                                    viewModel.onPageSelected(pageIndex)
                                    viewModel.deleteCurrentPage {
                                        exportViewModel.prepareExportIfNeeded()
                                    }
                                }
                            },
                            onDeleteAll = {
                                if (!isReadOnly) {
                                    viewModel.deleteAllPages()
                                }
                            },
                            onSharePdf = { file ->
                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    file
                                )
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_document)))
                            },
                            onBack = navigation.back,
                        )
                    }
                    is Screen.Overlay.ScanHistory -> {
                        ScanHistoryScreen(
                            repository = scanHistoryRepo,
                            onOpenPdf = { file, title ->
                                viewModel.navigateTo(
                                    Screen.Overlay.PdfPreview(
                                        filePath = file.absolutePath,
                                        title = title,
                                        isReadOnly = true,
                                    )
                                )
                            },
                            onSharePdf = { file ->
                                val uri = androidx.core.content.FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    file
                                )
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/pdf"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_document)))
                            },
                            onBack = navigation.back,
                        )
                    }
                }
                }
            }
        }
    }

    private fun resolveLaunchMode(intent: Intent?): LaunchMode {
        return when (intent?.action) {
            ACTION_SCAN_TO_PDF -> LaunchMode.EXTERNAL_SCAN_TO_PDF
            Intent.ACTION_GET_CONTENT -> LaunchMode.EXTERNAL_SCAN_TO_PDF
            else -> LaunchMode.NORMAL
        }
    }

    private fun showToast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    @Composable
    private fun SettingsScreenWrapper(
        settingsUiState: SettingsUiState,
        settingsViewModel: SettingsViewModel,
        nav: Navigation,
        logger: FileLogger,
    ) {
        val launcher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocumentTree()
        ) { uri ->
            if (uri != null) {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                try {
                    contentResolver.takePersistableUriPermission(uri, flags)
                    settingsViewModel.setExportDirUri(uri.toString())
                } catch (e: Exception) {
                    logger.e("Settings", "Failed to set export dir to $uri", e)
                    showToast(this.getString(R.string.error_file_picker_result))
                }
            }
        }
        LaunchedEffect(Unit) {
            settingsViewModel.refreshExportDirName()
        }
        SettingsScreen(
            settingsUiState,
            onThemeModeChanged = { mode -> settingsViewModel.setThemeMode(mode) },
            onOcrEnabledChanged = { enabled -> settingsViewModel.setOcrEnabled(enabled) },
            onDefaultColorModeChanged = { mode -> settingsViewModel.setDefaultColorMode(mode) },
            onChooseDirectoryClick = {
                try {
                    launcher.launch(null)
                } catch (e: Exception) {
                    val message = getString(R.string.error_file_picker_launch)
                    logger.e("Settings", message, e)
                    showToast(message)
                }
            },
            onResetExportDirClick = { settingsViewModel.setExportDirUri(null) },
            onExportFormatChanged = { format -> settingsViewModel.setExportFormat(format) },
            onExportQualityChanged = { quality -> settingsViewModel.setExportQuality(quality) },
            onDefaultFileNameStyleChanged = settingsViewModel::setDefaultFilenameStyle,
            navigation = nav,
        )
    }

    @Composable
    private fun CollectAboutEvents(
        context: Context,
        aboutViewModel: AboutViewModel,
        imageRepository: ImageRepository,
    ) {
        val clipboard = LocalClipboard.current
        val msgCopiedLogs = stringResource(R.string.copied_logs)
        LaunchedEffect(Unit) {
            aboutViewModel.events.collect { event ->
                when (event) {
                    is AboutEvent.CopyLogs -> {
                        clipboard.setClipEntry(
                            ClipData.newPlainText("SlateScan logs", event.logs).toClipEntry()
                        )
                        showToast(msgCopiedLogs)
                    }
                    is AboutEvent.PrepareEmailWithLastImage -> {
                        val file = imageRepository.lastAddedSourceFile()
                        if (file != null) {
                            startActivity(createEmailWithImageIntent(context, file))
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun CollectExportEvents(
        context: Context,
        exportViewModel: ExportViewModel,
    ) {
        val storagePermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { isGranted ->
            if (isGranted) {
                exportViewModel.onSaveClicked()
            } else {
                showToast(this.getString(R.string.storage_permission_denied))
            }
        }
        LaunchedEffect(Unit) {
            exportViewModel.events.collect { event ->
                when (event) {
                    ExportEvent.RequestSave -> {
                        checkPermissionThen(storagePermissionLauncher) {
                            exportViewModel.onRequestSave(context)
                        }
                    }
                    is ExportEvent.Share -> {
                        share(event.result)
                    }
                }
            }
        }
    }

    @Composable
    private fun CollectCameraEvents(
        cameraViewModel: CameraViewModel,
        viewModel: MainViewModel,
    ) {
        LaunchedEffect(Unit) {
            cameraViewModel.events.collect { event ->
                when (event) {
                    is CameraEvent.ImageCaptured -> viewModel.handleImageCaptured(event.page)
                }
            }
        }
    }

    private fun share(result: ExportResult) {
        if (result.files.isEmpty()) return

        val uris = result.files.map(::uriForFile)
        val intent = Intent().apply {
            action = if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE
            type = result.format.mimeType
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_SUBJECT, result.subject)

            if (uris.size == 1) {
                putExtra(Intent.EXTRA_STREAM, uris[0])
            } else {
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            }
        }
        val chooser = Intent.createChooser(intent, getString(R.string.share_document))

        val resolveInfos = packageManager.queryIntentActivities(chooser, PackageManager.MATCH_DEFAULT_ONLY)
        for (info in resolveInfos) {
            val pkg = info.activityInfo.packageName
            for (uri in uris) {
                grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        startActivity(chooser)
    }

    private fun sendActivityResult(result: ExportResult?) {
        val pdf = result as? ExportResult.Pdf ?: return

        val uri = uriForFile(pdf.file)
        val resultIntent = Intent().apply {
            data = uri
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        setResult(RESULT_OK, resultIntent)
    }

    private fun uriForFile(file: File): Uri {
        return org.fairscan.app.ui.uriForFile(this, file)
    }

    private fun checkPermissionThen(
        requestPermissionLauncher: ManagedActivityResultLauncher<String, Boolean>,
        action: () -> Unit
    ) {
        val permission = Manifest.permission.WRITE_EXTERNAL_STORAGE
        if (SDK_INT < Q && checkSelfPermission(this, permission) != PERMISSION_GRANTED
        ) {
            requestPermissionLauncher.launch(permission)
        } else {
            action()
        }
    }

    private fun openUri(fileUri: Uri?, mimeType: String, logger: FileLogger) {
        if (fileUri == null) return
        val uriToOpen: Uri =
            if (fileUri.scheme == ContentResolver.SCHEME_CONTENT) {
                fileUri
            } else {
                uriForFile(fileUri.toFile())
            }
        try {
            val openIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uriToOpen, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newUri(contentResolver, "file", uriToOpen)
            }
            val chooser = Intent.createChooser(openIntent, getString(R.string.open_file)).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            showToast(getString(R.string.error_no_app))
        } catch (e: Exception) {
            val errorMessage =
                "Failed to open URI, scheme=${uriToOpen.scheme}, authority=${uriToOpen.authority}"
            logger.e("OpenUri", errorMessage, e)
            showToast(getString(R.string.error_occurred))
        }
    }

    private fun showInStorage(
        bundle: org.fairscan.app.ui.screens.export.SavedBundle,
        logger: FileLogger,
    ) {
        val saveDir = bundle.saveDir
        if (saveDir != null) {
            val dirDocUri = runCatching {
                DocumentsContract.buildDocumentUriUsingTree(
                    saveDir.uri,
                    DocumentsContract.getTreeDocumentId(saveDir.uri)
                )
            }.getOrElse { saveDir.uri }
            val dirIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(dirDocUri, DocumentsContract.Document.MIME_TYPE_DIR)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                startActivity(dirIntent)
                return
            } catch (_: Exception) {
                // Fall through to generic storage / Downloads view
            }
        }
        try {
            startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
        } catch (_: ActivityNotFoundException) {
            try {
                val downloadsUri = Uri.parse(
                    "content://com.android.externalstorage.documents/document/primary%3ADownload"
                )
                val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(downloadsUri, DocumentsContract.Document.MIME_TYPE_DIR)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                startActivity(fallbackIntent)
            } catch (_: ActivityNotFoundException) {
                showToast(getString(R.string.error_no_app))
            } catch (e: Exception) {
                logger.e("ShowInStorage", "Failed to open storage folder", e)
                showToast(getString(R.string.error_occurred))
            }
        } catch (e: Exception) {
            logger.e("ShowInStorage", "Failed to open Downloads", e)
            showToast(getString(R.string.error_occurred))
        }
    }

    private fun initLibraries() {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(applicationContext)

        if (!OpenCVLoader.initLocal()) {
            Log.e("OpenCV", "Initialization failed")
        } else {
            Log.d("OpenCV", "Initialization successful")
        }
    }

    private fun navigation(viewModel: MainViewModel, launchMode: LaunchMode): Navigation = Navigation(
        toCameraScreen = { viewModel.navigateTo(Screen.Main.Camera) },
        toEditImageScreen = { viewModel.navigateTo(Screen.Main.EditImage) },
        toDocumentScreen = { viewModel.navigateTo(Screen.Main.Document()) },
        toExportScreen = { viewModel.navigateTo(Screen.Main.Export) },
        toAboutScreen = { viewModel.navigateTo(Screen.Overlay.About) },
        toLibrariesScreen = { viewModel.navigateTo(Screen.Overlay.Libraries) },
        toSettingsScreen = if (launchMode == LaunchMode.EXTERNAL_SCAN_TO_PDF) null else {
            {
                viewModel.navigateTo(Screen.Overlay.Settings)
            }
        },
        toOcrLanguagesScreen = { viewModel.navigateTo(Screen.Overlay.OcrLanguages) },
        back = {
            val origin = viewModel.currentScreen.value
            viewModel.navigateBack()
            val destination = viewModel.currentScreen.value
            if (destination == origin && launchMode == LaunchMode.EXTERNAL_SCAN_TO_PDF) {
                setResult(RESULT_CANCELED)
                finish()
            }
        },
        shouldDisplayBackButton = {
            viewModel.currentScreen.value !is Screen.Main.Home
                    || launchMode == LaunchMode.EXTERNAL_SCAN_TO_PDF
        }
    )

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
            if (viewModel.currentScreen.value is Screen.Main.Camera) {
                cameraViewModel.onVolumeKeyPressed()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        // Lets other apps get a scanned PDF as activity result. Also declared as intent-filter
        // in AndroidManifest.xml.
        const val ACTION_SCAN_TO_PDF = "org.fairscan.app.action.SCAN_TO_PDF"
    }
}
