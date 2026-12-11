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

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.engawapg.lib.zoomable.ZoomState
import net.engawapg.lib.zoomable.zoomable
import org.fairscan.app.R
import org.fairscan.app.ui.components.BackButton
import org.fairscan.app.ui.components.ConfirmationDialog
import org.fairscan.app.ui.screens.document.DocumentUiState
import org.fairscan.app.ui.theme.LiquidGlassPill
import org.fairscan.app.ui.theme.tabular
import org.fairscan.imageprocessing.ColorMode
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.abs

private const val MAX_CACHED_PDF_PAGES = 6

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    file: File?,
    title: String,
    isRegenerating: Boolean,
    showEditToolbar: Boolean = true,
    documentUiState: DocumentUiState,
    onColorModeSelected: (Int, ColorMode) -> Unit,
    onCropPage: (Int) -> Unit,
    onAutoCropPage: (Int) -> Unit = {},
    onRotatePage: (Int, Boolean) -> Unit,
    onDeletePage: (Int) -> Unit,
    onDeleteAll: () -> Unit,
    onSharePdf: ((File) -> Unit)? = null,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val showDeletePageDialog = rememberSaveable { mutableStateOf(false) }
    val showDeleteAllDialog = rememberSaveable { mutableStateOf(false) }

    var pageCount by remember(file) { mutableIntStateOf(0) }
    var loadError by remember(file) { mutableStateOf(false) }
    val renderedPages = remember(file) { mutableStateMapOf<Int, Bitmap>() }
    val renderMutex = remember(file) { Mutex() }

    var pfd by remember(file) { mutableStateOf<ParcelFileDescriptor?>(null) }
    var renderer by remember(file) { mutableStateOf<PdfRenderer?>(null) }

    LaunchedEffect(file) {
        if (file == null) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            try {
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val pdfRenderer = PdfRenderer(descriptor)
                pfd = descriptor
                renderer = pdfRenderer
                pageCount = pdfRenderer.pageCount
                loadError = false
            } catch (_: Exception) {
                loadError = true
            }
        }
    }

    DisposableEffect(file) {
        onDispose {
            renderedPages.clear()
            runCatching { renderer?.close() }
            runCatching { pfd?.close() }
        }
    }

    val listState = rememberLazyListState()
    val currentVisibleIndex by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
        }
    }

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
                            text = title.ifBlank { stringResource(R.string.pdf_viewer_title) },
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                        )
                    },
                    navigationIcon = {
                        BackButton(
                            onClick = onBack,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    },
                    actions = {
                        if (pageCount > 0) {
                            LiquidGlassPill(
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                                modifier = Modifier.padding(end = 4.dp)
                            ) {
                                Text(
                                    text = "${currentVisibleIndex + 1} / $pageCount",
                                    style = MaterialTheme.typography.labelMedium.tabular(),
                                )
                            }
                        }
                        if (file != null && pageCount > 0) {
                            if (onSharePdf != null) {
                                IconButton(onClick = { onSharePdf(file) }) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = stringResource(R.string.share),
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    printPdfFile(
                                        context = context,
                                        file = file,
                                        jobName = title.ifBlank { "SlateScan Document" }
                                    )
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Print,
                                    contentDescription = stringResource(R.string.print_document),
                                )
                            }
                        }
                    }
                )
                if (isRegenerating) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else {
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues)
        ) {
            when {
                loadError -> {
                    Text(
                        text = stringResource(R.string.pdf_viewer_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                file == null || pageCount == 0 -> {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 16.dp,
                            bottom = 88.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            count = pageCount,
                            key = { index -> "${file.absolutePath}_$index" }
                        ) { index ->
                            val bitmap = renderedPages[index]
                            LaunchedEffect(index, renderer, currentVisibleIndex) {
                                val r = renderer ?: return@LaunchedEffect
                                // Skip rendering pages far outside the viewport to stay fast on 100-200+ page PDFs
                                if (abs(index - currentVisibleIndex) > 3) return@LaunchedEffect
                                if (renderedPages[index] == null) {
                                    val bmp = withContext(Dispatchers.IO) {
                                        renderMutex.withLock {
                                            if (!file.exists()) return@withLock null
                                            val page = r.openPage(index)
                                            try {
                                                val targetWidth = 960
                                                val targetHeight = ((targetWidth.toFloat() / page.width.coerceAtLeast(1)) * page.height)
                                                    .toInt()
                                                    .coerceAtLeast(1)
                                                // PdfRenderer requires ARGB_8888
                                                val out = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                                                out.eraseColor(AndroidColor.WHITE)
                                                page.render(out, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                                out
                                            } finally {
                                                page.close()
                                            }
                                        }
                                    }
                                    if (bmp != null) {
                                        // Evict furthest cached pages to cap memory even on 200+ page PDFs
                                        while (renderedPages.size >= MAX_CACHED_PDF_PAGES) {
                                            val furthestKey = renderedPages.keys.maxByOrNull { abs(it - currentVisibleIndex) }
                                                ?: break
                                            renderedPages.remove(furthestKey)
                                        }
                                        renderedPages[index] = bmp
                                    }
                                }
                            }

                            if (bitmap != null) {
                                val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
                                val zoomState = remember(file, index) {
                                    ZoomState(contentSize = Size(bitmap.width.toFloat(), bitmap.height.toFloat()))
                                }
                                Image(
                                    bitmap = imageBitmap,
                                    contentDescription = "${index + 1}",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .shadow(
                                            elevation = 4.dp,
                                            shape = RoundedCornerShape(10.dp),
                                            ambientColor = Color(0x1F0F172A),
                                            spotColor = Color(0x1F0F172A),
                                        )
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                        .zoomable(zoomState)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.707f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(strokeWidth = 2.dp)
                                }
                            }
                        }
                    }

                    // Full edit toolbar for the currently visible page
                    if (showEditToolbar) {
                        PdfViewerEditToolbar(
                            currentColorMode = documentUiState.currentPage?.colorMode,
                            canBeCropped = documentUiState.currentPage?.canBeCropped ?: true,
                            showDeleteAll = pageCount > 1,
                            onColorModeSelected = { mode -> onColorModeSelected(currentVisibleIndex, mode) },
                            onCropClick = { onCropPage(currentVisibleIndex) },
                            onAutoCropClick = { onAutoCropPage(currentVisibleIndex) },
                            onRotateImage = { clockwise -> onRotatePage(currentVisibleIndex, clockwise) },
                            onDeleteImage = { showDeletePageDialog.value = true },
                            onDeleteAll = { showDeleteAllDialog.value = true },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 16.dp)
                        )
                    }
                }
            }

            if (showDeletePageDialog.value) {
                ConfirmationDialog(
                    title = stringResource(R.string.delete_page),
                    message = stringResource(R.string.delete_page_warning),
                    showDialog = showDeletePageDialog
                ) { onDeletePage(currentVisibleIndex) }
            }
            if (showDeleteAllDialog.value) {
                ConfirmationDialog(
                    title = stringResource(R.string.delete_all),
                    message = stringResource(R.string.delete_all_warning),
                    showDialog = showDeleteAllDialog
                ) { onDeleteAll() }
            }
        }
    }
}

@Composable
private fun PdfViewerEditToolbar(
    currentColorMode: ColorMode?,
    canBeCropped: Boolean,
    showDeleteAll: Boolean,
    onColorModeSelected: (ColorMode) -> Unit,
    onCropClick: () -> Unit,
    onAutoCropClick: () -> Unit,
    onRotateImage: (Boolean) -> Unit,
    onDeleteImage: () -> Unit,
    onDeleteAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var filterExpanded by remember { mutableStateOf(false) }

    LiquidGlassPill(
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box {
                IconButton(
                    onClick = { filterExpanded = true },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = stringResource(R.string.color_mode),
                        modifier = Modifier.size(20.dp)
                    )
                }
                DropdownMenu(
                    expanded = filterExpanded,
                    onDismissRequest = { filterExpanded = false },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                ) {
                    ColorMode.entries.forEach { mode ->
                        val labelRes = when (mode) {
                            ColorMode.ORIGINAL -> R.string.color_mode_original
                            ColorMode.COLOR -> R.string.color_mode_color
                            ColorMode.GRAYSCALE -> R.string.color_mode_grayscale
                            ColorMode.BLACK_AND_WHITE -> R.string.color_mode_black_and_white
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(labelRes), style = MaterialTheme.typography.bodyMedium) },
                            onClick = {
                                onColorModeSelected(mode)
                                filterExpanded = false
                            },
                            trailingIcon = {
                                if (currentColorMode == mode) {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                            }
                        )
                    }
                }
            }

            if (canBeCropped) {
                IconButton(
                    onClick = onCropClick,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Crop,
                        contentDescription = stringResource(R.string.crop),
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onAutoCropClick,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = stringResource(R.string.crop_auto),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .width(1.dp)
                    .height(20.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    @Suppress("DEPRECATION")
                    IconButton(
                        onClick = { onRotateImage(false) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RotateLeft,
                            contentDescription = stringResource(R.string.rotate_left),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    @Suppress("DEPRECATION")
                    IconButton(
                        onClick = { onRotateImage(true) },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RotateRight,
                            contentDescription = stringResource(R.string.rotate_right),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .width(1.dp)
                    .height(20.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )

            IconButton(
                onClick = onDeleteImage,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.delete_page),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (showDeleteAll) {
                IconButton(
                    onClick = onDeleteAll,
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = stringResource(R.string.delete_all),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

private fun printPdfFile(context: Context, file: File, jobName: String) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val adapter = object : PrintDocumentAdapter() {
        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?,
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder(jobName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback,
        ) {
            try {
                FileInputStream(file).use { input ->
                    FileOutputStream(destination.fileDescriptor).use { output ->
                        input.copyTo(output)
                    }
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message)
            }
        }
    }
    printManager.print(jobName, adapter, PrintAttributes.Builder().build())
}
