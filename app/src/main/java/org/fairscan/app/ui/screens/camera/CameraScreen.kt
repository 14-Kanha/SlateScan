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
package org.fairscan.app.ui.screens.camera

import android.content.res.Configuration
import android.util.Log
import androidx.camera.core.CameraState
import androidx.camera.core.ImageProxy
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Highlight
import androidx.compose.material.icons.filled.GridOff
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import org.fairscan.app.MainViewModel
import org.fairscan.app.R
import org.fairscan.app.domain.CapturedPage
import org.fairscan.app.domain.Jpeg
import org.fairscan.app.domain.PageMetadata
import org.fairscan.app.domain.Rotation.R0
import org.fairscan.app.ui.Navigation
import org.fairscan.app.ui.Screen
import org.fairscan.app.ui.components.CameraPermissionState
import org.fairscan.app.ui.components.CommonPageList
import org.fairscan.app.ui.components.CommonPageListState
import org.fairscan.app.ui.components.MainActionButton
import org.fairscan.app.ui.components.addPositionCallback
import org.fairscan.app.ui.dummyNavigation
import org.fairscan.app.ui.fakeDocument
import org.fairscan.app.ui.theme.CameraBackdrop
import org.fairscan.app.ui.theme.FairScanTheme
import org.fairscan.app.ui.theme.LiquidGlassPill
import org.fairscan.app.ui.theme.LiquidGlassSurface
import org.fairscan.app.ui.theme.tabular
import org.fairscan.imageprocessing.ColorMode
import org.fairscan.imageprocessing.Point
import org.fairscan.imageprocessing.Quad

const val CAPTURED_IMAGE_DISPLAY_DURATION = 1500L
const val ANIMATION_DURATION = 200

@Composable
fun CameraScreen(
    viewModel: MainViewModel,
    cameraViewModel: CameraViewModel,
    navigation: Navigation,
    liveAnalysisState: LiveAnalysisState,
    importState: ImportState,
    onImageAnalyzed: (ImageProxy) -> Unit,
    onFinalizePressed: () -> Unit,
    cameraPermission: CameraPermissionState,
    onImportClicked: () -> Unit,
    onOpenDocumentClicked: () -> Unit = {},
    onHistoryClicked: () -> Unit = {},
    isOcrEnabled: Boolean = true,
    onOcrToggled: () -> Unit = {},
) {
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    val document by viewModel.documentUiModel.collectAsStateWithLifecycle()
    val duplexState by viewModel.duplexState.collectAsStateWithLifecycle()
    val rescanPageIndex by viewModel.rescanPageIndex.collectAsStateWithLifecycle()
    val thumbnailCoords = remember { mutableStateOf(Offset.Zero) }
    var isDebugMode by remember { mutableStateOf(false) }
    val isTorchEnabled by cameraViewModel.isTorchEnabled.collectAsStateWithLifecycle()
    val flashMode by cameraViewModel.flashMode.collectAsStateWithLifecycle()
    val isAutoCaptureEnabled by cameraViewModel.isAutoCaptureEnabled.collectAsStateWithLifecycle()
    val isLastCaptureBlurry by cameraViewModel.isLastCaptureBlurry.collectAsStateWithLifecycle()
    val isCameraStable by rememberCameraStability()
    var pendingManualCapture by remember { mutableStateOf(false) }

    val captureController = remember { CameraCaptureController() }
    DisposableEffect(Unit) {
        onDispose {
            captureController.shutdown()
        }
    }
    val camera = captureController.camera
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(camera, lifecycleOwner, isTorchEnabled) {
        // CameraX resets the torch on stop; restore it each time the camera opens.
        val observer = Observer<CameraState> { state ->
            if (state.type == CameraState.Type.OPEN) {
                camera?.cameraControl?.enableTorch(isTorchEnabled)
            }
        }
        camera?.cameraInfo?.cameraState?.observe(lifecycleOwner, observer)
        onDispose {
            camera?.cameraInfo?.cameraState?.removeObserver(observer)
        }
    }
    val torchState = TorchState(camera?.cameraInfo?.hasFlashUnit() == true, isTorchEnabled, flashMode)

    val captureState by cameraViewModel.captureState.collectAsStateWithLifecycle()
    if (captureState is CaptureState.CapturePreview) {
        LaunchedEffect(captureState) {
            delay(CAPTURED_IMAGE_DISPLAY_DURATION)
            cameraViewModel.addProcessedImage()
        }
    }

    var showDetectionError by remember { mutableStateOf(false) }
    LaunchedEffect(captureState) {
        if (captureState is CaptureState.CaptureError) {
            showDetectionError = true
            delay(1000)
            showDetectionError = false
            cameraViewModel.afterCaptureError()
        }
    }

    LaunchedEffect(Unit) {
        cameraViewModel.resetLiveAnalysis()
    }

    DisposableEffect(Unit) {
        onDispose {
            cameraViewModel.cancelImport()
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(document.pageCount()) {
        if (!document.isEmpty()) {
            listState.animateScrollToItem(document.lastIndex())
        }
    }

    val onCapture = {
        previewView?.bitmap?.let {
            Log.i("FairScan", "Pressed <Capture>")
            cameraViewModel.onCapturePressed(it)
            captureController.takePicture(
                flashMode = flashMode,
                onImageCaptured = { imageProxy, opticalMeasures ->
                    cameraViewModel.onImageCaptured(imageProxy, opticalMeasures)
                }
            )
        }?: Unit
    }
    LaunchedEffect(Unit) {
        cameraViewModel.volumeKeyEvent.collect {
            if (isCameraStable) onCapture() else pendingManualCapture = true
        }
    }

    LaunchedEffect(pendingManualCapture, isCameraStable) {
        if (pendingManualCapture && isCameraStable) {
            pendingManualCapture = false
            onCapture()
        }
    }

    LaunchedEffect(pendingManualCapture) {
        if (pendingManualCapture) {
            delay(1200L)
            if (pendingManualCapture) {
                pendingManualCapture = false
                onCapture()
            }
        }
    }

    var lastAutoCaptureTime by remember { mutableLongStateOf(0L) }
    LaunchedEffect(
        isAutoCaptureEnabled,
        isCameraStable,
        liveAnalysisState.autoCaptureProgress,
        captureState,
        importState,
    ) {
        val now = System.currentTimeMillis()
        if (isAutoCaptureEnabled &&
            isCameraStable &&
            liveAnalysisState.autoCaptureProgress >= 1f &&
            captureState is CaptureState.Idle &&
            importState is ImportState.Idle &&
            now - lastAutoCaptureTime > 2500L
        ) {
            lastAutoCaptureTime = now
            onCapture()
        }
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    CameraScreenScaffold(
        cameraPreview = {
            CameraPreview(
                onImageAnalyzed = onImageAnalyzed,
                captureController = captureController,
                onPreviewViewReady = { view ->
                    previewView = view
                    captureController.previewView = view
                },
                cameraPermission = cameraPermission,
                onError = { message, throwable -> cameraViewModel.logError(message, throwable) }
            )
        },
        pageListState =
            CommonPageListState(
                document = document,
                onPageClick = { index ->
                    viewModel.navigateTo(Screen.Main.Document(index))
                },
                onPageReorder = { id, index -> viewModel.movePage(id, index) },
                listState = listState,
                showPageNumbers = false,
                onLastItemPosition = { offset -> thumbnailCoords.value = offset },
            ),
        cameraUiState = CameraUiState(
            document.pageCount(),
            liveAnalysisState,
            captureState,
            importState,
            showDetectionError,
            isLandscape = isLandscape,
            isDebugMode,
            torchState,
            isAutoCaptureEnabled = isAutoCaptureEnabled),
        duplexState = duplexState,
        rescanPageNumber = rescanPageIndex?.plus(1),
        onCancelRescan = { viewModel.cancelRescanPage() },
        isCameraStable = isCameraStable,
        pendingManualCapture = pendingManualCapture,
        isLastCaptureBlurry = isLastCaptureBlurry,
        onRetakeBlurry = {
            cameraViewModel.dismissBlurWarning()
            viewModel.deleteLastPage()
        },
        onDismissBlurWarning = { cameraViewModel.dismissBlurWarning() },
        onCapture = {
            if (isCameraStable) {
                onCapture()
            } else {
                pendingManualCapture = true
            }
        },
        onFinalizePressed = {
            if (captureState is CaptureState.CapturePreview) {
                cameraViewModel.addProcessedImage()
            }
            if (duplexState.phase == MainViewModel.DuplexPhase.BACK) {
                viewModel.finishDuplexAndArrange(onFinalizePressed)
            } else {
                onFinalizePressed()
            }
        },
        onDebugModeSwitched = { isDebugMode = !isDebugMode },
        onTorchSwitched = {
            cameraViewModel.cycleFlashMode()
        },
        onAutoCaptureToggled = {
            cameraViewModel.setAutoCaptureEnabled(!isAutoCaptureEnabled)
        },
        onDuplexToggled = { viewModel.toggleDuplexMode() },
        onDuplexScanBacks = {
            if (captureState is CaptureState.CapturePreview) {
                cameraViewModel.addProcessedImage()
            }
            viewModel.startDuplexBackPhase()
        },
        onDuplexArrangeDone = {
            if (captureState is CaptureState.CapturePreview) {
                cameraViewModel.addProcessedImage()
            }
            viewModel.finishDuplexAndArrange(onFinalizePressed)
        },
        thumbnailCoords = thumbnailCoords,
        navigation = navigation,
        captureController,
        isCameraPermissionGranted = cameraPermission.isGranted,
        onRequestCameraPermission = { cameraPermission.request() },
        onImportClicked = onImportClicked,
        onOpenDocumentClicked = onOpenDocumentClicked,
        onHistoryClicked = onHistoryClicked,
        isOcrEnabled = isOcrEnabled,
        onOcrToggled = onOcrToggled,
    )
}

@Composable
private fun CameraScreenScaffold(
    cameraPreview: @Composable () -> Unit,
    pageListState: CommonPageListState,
    cameraUiState: CameraUiState,
    duplexState: MainViewModel.DuplexState = MainViewModel.DuplexState(),
    rescanPageNumber: Int? = null,
    onCancelRescan: () -> Unit = {},
    isCameraStable: Boolean = true,
    pendingManualCapture: Boolean = false,
    isLastCaptureBlurry: Boolean = false,
    onRetakeBlurry: () -> Unit = {},
    onDismissBlurWarning: () -> Unit = {},
    onCapture: () -> Unit,
    onFinalizePressed: () -> Unit,
    onDebugModeSwitched: () -> Unit,
    onTorchSwitched: () -> Unit,
    onAutoCaptureToggled: () -> Unit = {},
    onDuplexToggled: () -> Unit = {},
    onDuplexScanBacks: () -> Unit = {},
    onDuplexArrangeDone: () -> Unit = {},
    thumbnailCoords: MutableState<Offset>,
    navigation: Navigation,
    captureController: CameraCaptureController,
    isCameraPermissionGranted: Boolean,
    onRequestCameraPermission: () -> Unit,
    onImportClicked: () -> Unit,
    onOpenDocumentClicked: () -> Unit = {},
    onHistoryClicked: () -> Unit = {},
    isOcrEnabled: Boolean = true,
    onOcrToggled: () -> Unit = {},
) {
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            delay(1000)
            focusPoint = null
        }
    }

    var tapCount by remember { mutableLongStateOf(0) }
    var lastTapTime by remember { mutableLongStateOf(0L) }
    val tapThreshold = 500L
    val onPageCountClick = {
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastTapTime < tapThreshold) {
            tapCount++
            if (tapCount >= 3) {
                onDebugModeSwitched()
                tapCount = 0
            }
        } else {
            tapCount = 1
        }
        lastTapTime = currentTime
    }

    var showGrid by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CameraBackdrop)
    ) {
        if (cameraUiState.isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                Box(modifier = Modifier.weight(2f).fillMaxHeight()) {
                    CameraCenterContent(
                        cameraPreview = cameraPreview,
                        cameraUiState = cameraUiState,
                        duplexState = duplexState,
                        rescanPageNumber = rescanPageNumber,
                        onCancelRescan = onCancelRescan,
                        isCameraStable = isCameraStable,
                        pendingManualCapture = pendingManualCapture,
                        isLastCaptureBlurry = isLastCaptureBlurry,
                        showGrid = showGrid,
                        focusPoint = focusPoint,
                        isCameraPermissionGranted = isCameraPermissionGranted,
                        onRequestCameraPermission = onRequestCameraPermission,
                        onTapFocus = { offset ->
                            focusPoint = offset
                            captureController.tapToFocus(offset)
                            onPageCountClick()
                        },
                        onDuplexScanBacks = onDuplexScanBacks,
                        onDuplexArrangeDone = onDuplexArrangeDone,
                        onRetakeBlurry = onRetakeBlurry,
                        onDismissBlurWarning = onDismissBlurWarning,
                        modifier = Modifier.fillMaxSize()
                    )
                    CameraTopBar(
                        navigation = navigation,
                        torchState = cameraUiState.torchState,
                        showGrid = showGrid,
                        onTorchSwitched = onTorchSwitched,
                        onToggleGrid = { showGrid = !showGrid },
                        onImportClicked = onImportClicked,
                        onOpenDocumentClicked = onOpenDocumentClicked,
                        onHistoryClicked = onHistoryClicked,
                        isOcrEnabled = isOcrEnabled,
                        onOcrToggled = onOcrToggled,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    ModeSelectorStrip(
                        isDuplex = duplexState.phase != MainViewModel.DuplexPhase.OFF,
                        onSelectSingle = {
                            if (duplexState.phase != MainViewModel.DuplexPhase.OFF) onDuplexToggled()
                        },
                        onSelectDuplex = {
                            if (duplexState.phase == MainViewModel.DuplexPhase.OFF) onDuplexToggled()
                        },
                    )
                    if (!pageListState.document.isEmpty()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            CommonPageList(pageListState, modifier = Modifier.fillMaxSize())
                        }
                    }
                    CameraBottomControls(
                        pageCount = cameraUiState.pageCount,
                        isAutoCaptureEnabled = cameraUiState.isAutoCaptureEnabled,
                        autoCaptureProgress = cameraUiState.liveAnalysisState.autoCaptureProgress,
                        lastThumbnail = pageListState.document.thumbnail(pageListState.document.lastIndex()),
                        thumbnailCoords = thumbnailCoords,
                        onAutoCaptureToggled = onAutoCaptureToggled,
                        onCapture = onCapture,
                        onFinalizePressed = onFinalizePressed,
                        onReviewPages = {
                            if (cameraUiState.pageCount > 0) {
                                pageListState.onPageClick(pageListState.document.lastIndex())
                            }
                        },
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CameraBackdrop)
            ) {
                CameraTopBar(
                    navigation = navigation,
                    torchState = cameraUiState.torchState,
                    showGrid = showGrid,
                    onTorchSwitched = onTorchSwitched,
                    onToggleGrid = { showGrid = !showGrid },
                    onImportClicked = onImportClicked,
                    onOpenDocumentClicked = onOpenDocumentClicked,
                    onHistoryClicked = onHistoryClicked,
                    isOcrEnabled = isOcrEnabled,
                    onOcrToggled = onOcrToggled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CameraCenterContent(
                        cameraPreview = cameraPreview,
                        cameraUiState = cameraUiState,
                        duplexState = duplexState,
                        rescanPageNumber = rescanPageNumber,
                        onCancelRescan = onCancelRescan,
                        isCameraStable = isCameraStable,
                        pendingManualCapture = pendingManualCapture,
                        isLastCaptureBlurry = isLastCaptureBlurry,
                        showGrid = showGrid,
                        focusPoint = focusPoint,
                        isCameraPermissionGranted = isCameraPermissionGranted,
                        onRequestCameraPermission = onRequestCameraPermission,
                        onTapFocus = { offset ->
                            focusPoint = offset
                            captureController.tapToFocus(offset)
                            onPageCountClick()
                        },
                        onDuplexScanBacks = onDuplexScanBacks,
                        onDuplexArrangeDone = onDuplexArrangeDone,
                        onRetakeBlurry = onRetakeBlurry,
                        onDismissBlurWarning = onDismissBlurWarning,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                ModeSelectorStrip(
                    isDuplex = duplexState.phase != MainViewModel.DuplexPhase.OFF,
                    onSelectSingle = {
                        if (duplexState.phase != MainViewModel.DuplexPhase.OFF) onDuplexToggled()
                    },
                    onSelectDuplex = {
                        if (duplexState.phase == MainViewModel.DuplexPhase.OFF) onDuplexToggled()
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                CameraBottomControls(
                    pageCount = cameraUiState.pageCount,
                    isAutoCaptureEnabled = cameraUiState.isAutoCaptureEnabled,
                    autoCaptureProgress = cameraUiState.liveAnalysisState.autoCaptureProgress,
                    lastThumbnail = pageListState.document.thumbnail(pageListState.document.lastIndex()),
                    thumbnailCoords = thumbnailCoords,
                    onAutoCaptureToggled = onAutoCaptureToggled,
                    onCapture = onCapture,
                    onFinalizePressed = onFinalizePressed,
                    onReviewPages = {
                        if (cameraUiState.pageCount > 0) {
                            pageListState.onPageClick(pageListState.document.lastIndex())
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 16.dp)
                )
            }
        }

        if (cameraUiState.captureState is CaptureState.CapturePreview) {
            val page = cameraUiState.captureState.capturedPage.pageImage.toBitmap()
            CapturedImage(page.asImageBitmap(), thumbnailCoords)
        }
    }
}

@Composable
private fun CameraTopBar(
    navigation: Navigation,
    torchState: TorchState,
    showGrid: Boolean,
    onTorchSwitched: () -> Unit,
    onToggleGrid: () -> Unit,
    onImportClicked: () -> Unit,
    onOpenDocumentClicked: () -> Unit,
    onHistoryClicked: () -> Unit,
    isOcrEnabled: Boolean,
    onOcrToggled: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (navigation.shouldDisplayBackButton()) {
            IconButton(onClick = navigation.back) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    tint = Color(0xFFF8FAFC)
                )
            }
        } else {
            Spacer(Modifier.size(48.dp))
        }

        IconButton(
            onClick = onTorchSwitched,
            enabled = torchState.isAvailable
        ) {
            val tint = when {
                !torchState.isAvailable -> Color(0xFF475569)
                torchState.flashMode == FlashMode.OFF -> Color(0xFF94A3B8)
                else -> Color(0xFFF8FAFC)
            }
            val icon = when (torchState.flashMode) {
                FlashMode.AUTO -> Icons.Default.FlashAuto
                FlashMode.ON -> Icons.Default.FlashOn
                FlashMode.TORCH -> Icons.Default.Highlight
                FlashMode.OFF -> Icons.Default.FlashOff
            }
            val desc = when (torchState.flashMode) {
                FlashMode.AUTO -> stringResource(R.string.flash_auto)
                FlashMode.ON -> stringResource(R.string.turn_on_torch)
                FlashMode.TORCH -> stringResource(R.string.turn_off_torch)
                FlashMode.OFF -> stringResource(R.string.turn_on_torch)
            }
            Icon(
                imageVector = icon,
                contentDescription = desc,
                tint = tint
            )
        }

        IconButton(onClick = onToggleGrid) {
            Icon(
                imageVector = if (showGrid) Icons.Default.GridOn else Icons.Default.GridOff,
                contentDescription = stringResource(R.string.grid_toggle),
                tint = if (showGrid) Color(0xFFF8FAFC) else Color(0xFFCBD5E1)
            )
        }

        IconButton(onClick = onImportClicked) {
            Icon(
                imageVector = Icons.Default.AddPhotoAlternate,
                contentDescription = stringResource(R.string.import_photos),
                tint = Color(0xFFCBD5E1)
            )
        }

        IconButton(onClick = onOpenDocumentClicked) {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = stringResource(R.string.open_document),
                tint = Color(0xFFCBD5E1)
            )
        }

        IconButton(onClick = onHistoryClicked) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = stringResource(R.string.scan_history),
                tint = Color(0xFFCBD5E1)
            )
        }

        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(if (isOcrEnabled) Color(0xFFF8FAFC) else Color(0x33FFFFFF))
                .clickable(onClick = onOcrToggled)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = stringResource(R.string.ocr_toggle),
                style = MaterialTheme.typography.labelSmall,
                color = if (isOcrEnabled) Color(0xFF090D14) else Color(0xFF94A3B8)
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = stringResource(R.string.menu),
                    tint = Color(0xFFF8FAFC)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            ) {
                navigation.toSettingsScreen?.let { toSettings ->
                    DropdownMenuItem(
                        leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                        text = { Text(stringResource(R.string.settings)) },
                        onClick = {
                            menuExpanded = false
                            toSettings()
                        }
                    )
                }
                DropdownMenuItem(
                    leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                    text = { Text(stringResource(R.string.about)) },
                    onClick = {
                        menuExpanded = false
                        navigation.toAboutScreen()
                    }
                )
            }
        }
    }
}

@Composable
private fun CameraCenterContent(
    cameraPreview: @Composable () -> Unit,
    cameraUiState: CameraUiState,
    duplexState: MainViewModel.DuplexState,
    rescanPageNumber: Int?,
    onCancelRescan: () -> Unit,
    isCameraStable: Boolean,
    pendingManualCapture: Boolean,
    isLastCaptureBlurry: Boolean,
    showGrid: Boolean,
    focusPoint: Offset?,
    isCameraPermissionGranted: Boolean,
    onRequestCameraPermission: () -> Unit,
    onTapFocus: (Offset) -> Unit,
    onDuplexScanBacks: () -> Unit,
    onDuplexArrangeDone: () -> Unit,
    onRetakeBlurry: () -> Unit,
    onDismissBlurWarning: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when {
        cameraUiState.importState is ImportState.Selecting -> Unit
        cameraUiState.importState is ImportState.Importing -> {
            ImportInProgress(cameraUiState.importState, modifier)
        }
        !isCameraPermissionGranted -> {
            CameraPermissionRationale(onRequestCameraPermission, modifier)
        }
        else -> {
            Box(
                modifier = modifier.pointerInput(Unit) {
                    detectTapGestures { offset -> onTapFocus(offset) }
                },
                contentAlignment = Alignment.Center
            ) {
                CameraPreviewWithOverlay(
                    cameraPreview = cameraPreview,
                    cameraUiState = cameraUiState,
                    showGrid = showGrid,
                    modifier = Modifier.align(Alignment.Center)
                )

                if (cameraUiState.isDebugMode) {
                    MessageBox(
                        cameraUiState.liveAnalysisState.inferenceTime,
                        modifier = Modifier.align(Alignment.TopStart)
                    )
                }

                FocusOverlay(focusPoint)

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 14.dp, start = 16.dp, end = 16.dp)
                ) {
                    if (rescanPageNumber != null) {
                        LiquidGlassPill(
                            onCameraCanvas = true,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.rescanning_page, rescanPageNumber),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFF8FAFC),
                                )
                                Text(
                                    text = stringResource(R.string.cancel),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF090D14),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFFF8FAFC))
                                        .clickable(onClick = onCancelRescan)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (duplexState.phase != MainViewModel.DuplexPhase.OFF) {
                        DuplexPhaseBanner(
                            duplexState = duplexState,
                            totalPageCount = cameraUiState.pageCount,
                            onScanBacks = onDuplexScanBacks,
                            onArrangeDone = onDuplexArrangeDone,
                        )
                    }

                    if (isLastCaptureBlurry) {
                        LiquidGlassPill(
                            onCameraCanvas = true,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.blurry_scan_detected),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFFCA5A5),
                                )
                                Text(
                                    text = stringResource(R.string.retake_scan),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFF090D14),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFFF8FAFC))
                                        .clickable(onClick = onRetakeBlurry)
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                                Text(
                                    text = stringResource(R.string.keep_scan),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFCBD5E1),
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable(onClick = onDismissBlurWarning)
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    val isDetected = cameraUiState.liveAnalysisState.stableQuad != null
                    val statusText = when {
                        !isCameraStable || pendingManualCapture -> stringResource(R.string.hold_camera_steady)
                        isDetected -> stringResource(R.string.document_detected)
                        else -> stringResource(R.string.finding_document)
                    }
                    LiquidGlassPill(
                        onCameraCanvas = true,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFF8FAFC),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSelectorStrip(
    isDuplex: Boolean,
    onSelectSingle: () -> Unit,
    onSelectDuplex: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModeTab(
            label = stringResource(R.string.single_sided),
            selected = !isDuplex,
            onClick = onSelectSingle
        )
        Spacer(Modifier.width(28.dp))
        ModeTab(
            label = stringResource(R.string.two_sided),
            selected = isDuplex,
            onClick = onSelectDuplex
        )
    }
}

@Composable
private fun ModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color(0xFFF8FAFC) else Color(0xFF94A3B8),
        )
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(2.dp)
                .background(
                    if (selected) Color(0xFFF8FAFC) else Color.Transparent,
                    CircleShape
                )
        )
    }
}

@Composable
private fun CameraBottomControls(
    pageCount: Int,
    isAutoCaptureEnabled: Boolean,
    autoCaptureProgress: Float,
    lastThumbnail: android.graphics.Bitmap?,
    thumbnailCoords: MutableState<Offset>,
    onAutoCaptureToggled: () -> Unit,
    onCapture: () -> Unit,
    onFinalizePressed: () -> Unit,
    onReviewPages: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: MANUAL / AUTO toggle (matches reference screenshot)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .width(72.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onAutoCaptureToggled)
                .padding(vertical = 6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CompareArrows,
                contentDescription = null,
                tint = if (isAutoCaptureEnabled) Color(0xFFF8FAFC) else Color(0xFF94A3B8),
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = stringResource(
                    if (isAutoCaptureEnabled) R.string.auto_capture else R.string.manual_capture
                ),
                style = MaterialTheme.typography.labelSmall,
                color = if (isAutoCaptureEnabled) Color(0xFFF8FAFC) else Color(0xFF94A3B8),
            )
        }

        // Center: Precision shutter button
        CaptureButton(
            onClick = onCapture,
            autoCaptureProgress = if (isAutoCaptureEnabled) autoCaptureProgress else 0f,
            modifier = Modifier
        )

        // Right: Thumbnail + Done badge
        Box(
            modifier = Modifier
                .width(72.dp)
                .addPositionCallback(
                    { offset -> thumbnailCoords.value = offset },
                    density,
                    0.5f,
                    layoutDirection
                ),
            contentAlignment = Alignment.Center
        ) {
            if (pageCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (lastThumbnail != null) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.5.dp, Color(0xFFF8FAFC), RoundedCornerShape(8.dp))
                                .clickable(onClick = onReviewPages)
                        ) {
                            Image(
                                bitmap = lastThumbnail.asImageBitmap(),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF8FAFC))
                            .clickable(onClick = onFinalizePressed),
                        contentAlignment = Alignment.Center
                    ) {
                        if (lastThumbnail == null) {
                            Icon(
                                imageVector = Icons.Default.Done,
                                contentDescription = stringResource(R.string.export),
                                tint = Color(0xFF090D14),
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Text(
                                text = "$pageCount",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = Color(0xFF090D14),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ImportInProgress(state: ImportState.Importing, modifier: Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f)),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            onCameraCanvas = true,
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = LocalResources.current.getQuantityString(
                        R.plurals.importing_photos,
                        state.total,
                        state.total
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFF8FAFC)
                )

                Spacer(Modifier.height(16.dp))

                if (state.total > 1) {
                    LinearProgressIndicator(
                        progress = { state.processed.toFloat() / state.total },
                        color = Color(0xFFF8FAFC),
                        trackColor = Color(0x33FFFFFF),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                    )
                } else {
                    LinearProgressIndicator(
                        color = Color(0xFFF8FAFC),
                        trackColor = Color(0x33FFFFFF),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
private fun CapturedImage(image: ImageBitmap, thumbnailCoords: MutableState<Offset>) {
    Surface(
        color = Color.Black.copy(alpha = 0.3f),
        modifier = Modifier.fillMaxSize(),
    ) {}

    var isAnimating by remember { mutableStateOf(false) }
    LaunchedEffect(image) {
        delay(CAPTURED_IMAGE_DISPLAY_DURATION - ANIMATION_DURATION)
        isAnimating = true
    }
    var targetOffsetX by remember { mutableFloatStateOf(0f) }
    var targetOffsetY by remember { mutableFloatStateOf(0f) }

    val transition = updateTransition(targetState = isAnimating, label = "captureAnimation")
    val tween = tween<Float>(durationMillis = ANIMATION_DURATION)
    val offsetX by transition.animateFloat({ tween }, "offsetX") { if (it) targetOffsetX else 0f }
    val offsetY by transition.animateFloat({ tween }, "offsetY") { if (it) targetOffsetY else 0f }
    val scale by transition.animateFloat({ tween }, "scale") { if (it) 0.3f else 1f }

    val density = LocalDensity.current
    Box (contentAlignment = Alignment.BottomStart,
        modifier = Modifier
            .fillMaxHeight(0.8f)
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow()
                val centerX = bounds.left + bounds.width / 2
                val centerY = bounds.top + bounds.height / 2
                with(density) {
                    targetOffsetX = thumbnailCoords.value.x - centerX
                    targetOffsetY = thumbnailCoords.value.y - centerY
                }
            }
    ) {
        Image(
            bitmap = image,
            contentDescription = null,
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .graphicsLayer {
                    translationX = offsetX
                    translationY = offsetY
                    scaleX = scale
                    scaleY = scale
                }
        )
    }
}

@Composable
private fun DuplexPhaseBanner(
    duplexState: MainViewModel.DuplexState,
    totalPageCount: Int,
    onScanBacks: () -> Unit,
    onArrangeDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentFrontCount = duplexState.frontPageIds.size
    val currentBackCount = duplexState.backPageIds.size

    LiquidGlassPill(
        onCameraCanvas = true,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (duplexState.phase) {
                MainViewModel.DuplexPhase.FRONT -> {
                    Text(
                        text = stringResource(R.string.duplex_front_phase, currentFrontCount),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFF8FAFC),
                    )
                    if (currentFrontCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFFF8FAFC))
                                .clickable(onClick = onScanBacks)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.duplex_scan_backs),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF090D14),
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = Color(0xFF090D14),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                MainViewModel.DuplexPhase.BACK -> {
                    Text(
                        text = stringResource(
                            R.string.duplex_back_phase,
                            currentBackCount,
                            currentFrontCount
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFF8FAFC),
                    )
                    if (currentBackCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFFF8FAFC))
                                .clickable(onClick = onArrangeDone)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.duplex_arrange_done,
                                    currentFrontCount + currentBackCount
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF090D14),
                            )
                        }
                    }
                }
                MainViewModel.DuplexPhase.OFF -> {}
            }
        }
    }
}

@Composable
fun CaptureButton(
    onClick: () -> Unit,
    modifier: Modifier,
    autoCaptureProgress: Float = 0f,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val innerScale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(stiffness = 800f),
        label = "shutterScale"
    )
    Box(
        modifier = modifier
            .size(78.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(74.dp)
                .border(
                    width = 2.5.dp,
                    color = Color(0x66F8FAFC),
                    shape = CircleShape
                )
        )
        if (autoCaptureProgress > 0f) {
            Canvas(modifier = Modifier.size(74.dp)) {
                drawArc(
                    color = Color(0xFFF8FAFC),
                    startAngle = -90f,
                    sweepAngle = 360f * autoCaptureProgress,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx())
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .border(
                        width = 2.5.dp,
                        color = Color(0xE6F8FAFC),
                        shape = CircleShape
                    )
            )
        }
        Box(
            modifier = Modifier
                .size(58.dp)
                .graphicsLayer {
                    scaleX = innerScale
                    scaleY = innerScale
                }
                .background(color = Color(0xFFF8FAFC), shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CameraAlt,
                contentDescription = null,
                tint = Color(0xFF090D14),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun CameraPreviewWithOverlay(
    cameraPreview: @Composable () -> Unit,
    cameraUiState: CameraUiState,
    showGrid: Boolean = false,
    modifier: Modifier,
) {
    val captureState = cameraUiState.captureState

    var showShutter by remember { mutableStateOf(false) }
    LaunchedEffect(captureState.frozenImage) {
        if (captureState.frozenImage != null) {
            showShutter = true
            delay(200)
            showShutter = false
        }
    }

    Box(
        modifier = if (cameraUiState.isLandscape) {
            modifier.fillMaxHeight().aspectRatio(4f / 3f)
        } else {
            modifier.fillMaxWidth().aspectRatio(3f / 4f)
        }
    ) {
        cameraPreview()
        AnalysisOverlay(cameraUiState.liveAnalysisState, cameraUiState.isDebugMode)
        if (showGrid) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val stroke = 1.dp.toPx()
                val gridColor = Color(0x4DFFFFFF)
                val w = size.width
                val h = size.height
                drawLine(gridColor, Offset(w / 3f, 0f), Offset(w / 3f, h), stroke)
                drawLine(gridColor, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), stroke)
                drawLine(gridColor, Offset(0f, h / 3f), Offset(w, h / 3f), stroke)
                drawLine(gridColor, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), stroke)
            }
        }
        captureState.frozenImage?.let {
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
            )

        }
        if (showShutter) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = 0.6f))
            )
        }
        if (cameraUiState.showCaptureError) {
            LiquidGlassPill(
                onCameraCanvas = true,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = stringResource(R.string.error_occurred),
                    color = Color(0xFFF8FAFC),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Composable
fun FocusOverlay(focusPoint: Offset?) {
    if (focusPoint == null) return
    Canvas(modifier = Modifier.fillMaxSize()) {
        val size = 76f
        drawRoundRect(
            color = Color(0xFFF8FAFC),
            topLeft = Offset(
                focusPoint.x - size / 2,
                focusPoint.y - size / 2
            ),
            size = Size(size, size),
            cornerRadius = CornerRadius(14f, 14f),
            style = Stroke(width = 3f)
        )
    }
}

@Composable
fun MessageBox(inferenceTime: Long, modifier: Modifier = Modifier) {
    if (inferenceTime == 0L) return
    LiquidGlassPill(
        onCameraCanvas = true,
        modifier = modifier.padding(16.dp)
    ) {
        Text(
            text = "Segmentation: ${inferenceTime} ms",
            style = MaterialTheme.typography.labelMedium,
            color = Color(0xFFE2E8F0),
        )
    }
}

@Composable
private fun CameraPermissionRationale(onRequestCameraPermission: () -> Unit, modifier: Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        LiquidGlassSurface(
            onCameraCanvas = true,
            shape = RoundedCornerShape(22.dp),
            contentPadding = PaddingValues(24.dp),
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.camera_permission_rationale),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE2E8F0),
                    textAlign = TextAlign.Center,
                )
                MainActionButton(
                    onClick = onRequestCameraPermission,
                    text = stringResource(R.string.grant_permission),
                    onCameraCanvas = true,
                )
            }
        }
    }
}

@Preview(name="Pixel 1", showSystemUi = true, device = Devices.PIXEL)
@Preview(name="Pixel 4", showSystemUi = true, device = Devices.PIXEL_4)
@Preview(name="Pixel 9 pro XL", showSystemUi = true, device = Devices.PIXEL_9_PRO_XL)
@Composable
fun CameraScreenPreview() {
    ScreenPreview(CaptureState.Idle)
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun CameraScreenPreviewWithProcessedImage() {
    val p = Point(0 , 0)
    val quad = Quad(p, p, p, p)
    ScreenPreview(CaptureState.CapturePreview(
        debugImage("uncropped/img01.jpg").toBitmap(),
        CapturedPage(
            debugImage("gallica.bnf.fr-bpt6k5530456s-1.jpg"),
            CompletableDeferred(Jpeg(ByteArray(0))),
            PageMetadata(quad, R0, ColorMode.COLOR, null, null),
            ColorMode.COLOR)))
}

@Preview(showBackground = true, widthDp = 640, heightDp = 320)
@Composable
fun CameraScreenPreviewInLandscapeMode() {
    ScreenPreview(CaptureState.Idle, rotationDegrees = 90f)
}

@Preview
@Composable
fun CameraScreenPreviewWithNoPermission() {
    ScreenPreview(CaptureState.Idle, isCameraPermissionGranted = false)
}

@Preview
@Composable
fun CameraScreenPreviewImporting() {
    ScreenPreview(CaptureState.Idle, ImportState.Importing(2, 3))
}

@Composable
private fun ScreenPreview(
    captureState: CaptureState,
    importState: ImportState = ImportState.Idle,
    rotationDegrees: Float = 0f,
    isCameraPermissionGranted: Boolean = true,
) {
    FairScanTheme {
        val thumbnailCoords = remember { mutableStateOf(Offset.Zero) }
        CameraScreenScaffold(
            cameraPreview = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.DarkGray),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Image(
                        debugImage("uncropped/img01.jpg").toBitmap().asImageBitmap(),
                        modifier=Modifier.rotate(rotationDegrees),
                        contentDescription = null
                    )
                }
            },
            pageListState =
                CommonPageListState(
                    document = fakeDocument(
                        listOf(1, 2)
                            .map { "gallica.bnf.fr-bpt6k5530456s-$it" }
                            .toImmutableList(),
                        LocalContext.current),
                    onPageClick = {},
                    onPageReorder = { _, _ -> },
                    listState = LazyListState(),
                    showPageNumbers = false,
                ),
            cameraUiState = CameraUiState(pageCount = 4, LiveAnalysisState(), captureState,
                importState, false, rotationDegrees > 0, false, TorchState(true, false)),
            onCapture = {},
            onFinalizePressed = {},
            onDebugModeSwitched = {},
            onTorchSwitched = {},
            thumbnailCoords = thumbnailCoords,
            navigation = dummyNavigation(),
            captureController = CameraCaptureController(),
            isCameraPermissionGranted = isCameraPermissionGranted,
            onRequestCameraPermission = {},
            onImportClicked = {},
        )
    }
}

@Composable
private fun debugImage(imgName: String): Jpeg {
    val context = LocalContext.current
    return Jpeg(context.assets.open(imgName).readBytes())
}
