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
package org.fairscan.app.ui.screens.document

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList
import net.engawapg.lib.zoomable.ZoomState
import net.engawapg.lib.zoomable.zoomable
import org.fairscan.app.R
import org.fairscan.app.domain.PageViewKey
import org.fairscan.app.domain.Rotation
import org.fairscan.app.ui.Navigation
import org.fairscan.app.ui.components.CommonPageListState
import org.fairscan.app.ui.components.ConfirmationDialog
import org.fairscan.app.ui.components.MainActionButton
import org.fairscan.app.ui.components.MyScaffold
import org.fairscan.app.ui.components.SecondaryPillButton
import org.fairscan.app.ui.dummyNavigation
import org.fairscan.app.ui.fakeDocument
import org.fairscan.app.ui.fakeImage
import org.fairscan.app.ui.theme.FairScanTheme
import org.fairscan.app.ui.theme.LiquidGlassPill
import org.fairscan.app.ui.theme.tabular
import org.fairscan.imageprocessing.ColorMode
import org.fairscan.imageprocessing.ColorMode.BLACK_AND_WHITE
import org.fairscan.imageprocessing.ColorMode.COLOR
import org.fairscan.imageprocessing.ColorMode.GRAYSCALE
import org.fairscan.imageprocessing.ColorMode.ORIGINAL

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentScreen(
    uiState: DocumentUiState,
    navigation: Navigation,
    onExportClick: () -> Unit,
    onDeleteImage: () -> Unit,
    onDeleteAll: () -> Unit = {},
    onRotateImage: (Boolean) -> Unit,
    onColorModeSelected: (ColorMode) -> Unit,
    onCropClick: () -> Unit,
    onAutoCropClick: () -> Unit = {},
    onRescanClick: () -> Unit = {},
    onPageReorder: (String, Int) -> Unit,
    onPageSelected: (Int) -> Unit,
) {
    val showDeletePageDialog = rememberSaveable { mutableStateOf(false) }
    val showDeleteAllDialog = rememberSaveable { mutableStateOf(false) }

    val document = uiState.document
    val currentPageIndex = uiState.currentPageIndex
    BackHandler { navigation.back() }

    val listState = rememberLazyListState()

    MyScaffold(
        navigation = navigation,
        pageListState = CommonPageListState(
            document,
            onPageClick = { index -> onPageSelected(index) },
            onPageReorder = onPageReorder,
            currentPageIndex = currentPageIndex,
            listState = listState,
            showPageNumbers = true,
        ),
        bottomBar = {
            BottomBar(onExportClick, navigation.toCameraScreen)
        },
    ) { modifier ->
        DocumentPreview(
            uiState,
            { showDeletePageDialog.value = true },
            { showDeleteAllDialog.value = true },
            onRotateImage,
            onColorModeSelected,
            onCropClick,
            onAutoCropClick,
            onRescanClick,
            onMovePage = { newIndex ->
                val pageId = document.pages.getOrNull(currentPageIndex)?.key?.pageId
                if (pageId != null && newIndex in 0 until document.pageCount()) {
                    onPageReorder(pageId, newIndex)
                    onPageSelected(newIndex)
                }
            },
            modifier
        )
        if (showDeletePageDialog.value) {
            ConfirmationDialog(
                title = stringResource(R.string.delete_page),
                message = stringResource(R.string.delete_page_warning),
                showDialog = showDeletePageDialog
            ) { onDeleteImage() }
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

@Composable
private fun DocumentPreview(
    uiState: DocumentUiState,
    onDeleteImage: () -> Unit,
    onDeleteAll: () -> Unit,
    onRotateImage: (Boolean) -> Unit,
    onColorModeSelected: (ColorMode) -> Unit,
    onCropClick: () -> Unit,
    onAutoCropClick: () -> Unit,
    onRescanClick: () -> Unit,
    onMovePage: (Int) -> Unit,
    modifier: Modifier,
) {
    val currentPageIndex = uiState.currentPageIndex
    val document = uiState.document
    Column(
        modifier = modifier.background(MaterialTheme.colorScheme.background)
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            val bitmap = uiState.currentPage?.bitmap
            val pageKey = uiState.currentPage?.key
            if (bitmap != null && pageKey != null) {
                val imageBitmap = bitmap.asImageBitmap()
                val zoomState = remember(pageKey) {
                    ZoomState(
                        contentSize = Size(bitmap.width.toFloat(), bitmap.height.toFloat())
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize(0.90f)
                        .padding(top = 40.dp, bottom = 56.dp)
                        .align(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = null,
                        modifier = Modifier
                            .shadow(
                                elevation = 8.dp,
                                shape = RoundedCornerShape(4.dp),
                                ambientColor = Color(0x260F172A),
                                spotColor = Color(0x260F172A),
                            )
                            .zoomable(zoomState)
                    )
                }
            }
            if (uiState.currentPage?.isLoading ?: false) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.5.dp
                    )
                }
            }

            // Top glass page counter + quick rearrange pill
            LiquidGlassPill(
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (document.pageCount() > 1) {
                        IconButton(
                            onClick = { onMovePage(currentPageIndex - 1) },
                            enabled = currentPageIndex > 0,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.move_page_left),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = "${currentPageIndex + 1} / ${document.pageCount()}",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    if (document.pageCount() > 1) {
                        IconButton(
                            onClick = { onMovePage(currentPageIndex + 1) },
                            enabled = currentPageIndex < document.pageCount() - 1,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.move_page_right),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Consolidated floating liquid-glass edit toolbar
            FloatingEditToolbar(
                uiState = uiState,
                onColorModeSelected = onColorModeSelected,
                onCropClick = onCropClick,
                onAutoCropClick = onAutoCropClick,
                onRescanClick = onRescanClick,
                onRotateImage = onRotateImage,
                onDeleteImage = onDeleteImage,
                onDeleteAll = onDeleteAll,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
            )
        }
    }
}

@Composable
private fun FloatingEditToolbar(
    uiState: DocumentUiState,
    onColorModeSelected: (ColorMode) -> Unit,
    onCropClick: () -> Unit,
    onAutoCropClick: () -> Unit,
    onRescanClick: () -> Unit,
    onRotateImage: (Boolean) -> Unit,
    onDeleteImage: () -> Unit,
    onDeleteAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassPill(
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            uiState.currentPage?.colorMode?.let {
                ColorModeButton(
                    currentColorMode = it,
                    onColorModeSelected = onColorModeSelected,
                )
            }
            if (uiState.currentPage?.canBeCropped == true) {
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
            IconButton(
                onClick = onRescanClick,
                modifier = Modifier.size(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = stringResource(R.string.rescan_page),
                    modifier = Modifier.size(20.dp)
                )
            }

            ToolbarDivider()

            // RotateLeft on the left, RotateRight on the right: for both LTR and RTL languages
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

            ToolbarDivider()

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
            if (uiState.document.pageCount() > 1) {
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

@Composable
private fun ToolbarDivider() {
    Box(
        modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(1.dp)
            .height(20.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
fun ColorModeButton(
    currentColorMode: ColorMode,
    onColorModeSelected: (ColorMode) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(38.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AutoFixHigh,
                contentDescription = stringResource(R.string.color_mode),
                modifier = Modifier.size(20.dp)
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        ) {
            ColorMode.entries.forEach { colorMode ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(colorMode.labelResource),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    onClick = {
                        onColorModeSelected(colorMode)
                        expanded = false
                    },
                    trailingIcon = {
                        if (currentColorMode == colorMode) {
                            Icon(
                                Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                )
            }
        }
    }
}

private val ColorMode.labelResource: Int
    get() = when (this) {
        ORIGINAL -> R.string.color_mode_original
        COLOR -> R.string.color_mode_color
        GRAYSCALE -> R.string.color_mode_grayscale
        BLACK_AND_WHITE -> R.string.color_mode_black_and_white
    }

@Composable
private fun BottomBar(
    onExportClick: () -> Unit,
    onAddPageClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        SecondaryPillButton(
            onClick = onAddPageClick,
            text = stringResource(R.string.add_page),
            icon = Icons.Outlined.Add,
            modifier = Modifier.weight(1f, fill = false),
        )
        MainActionButton(
            onClick = onExportClick,
            icon = Icons.Default.Done,
            text = stringResource(R.string.export),
        )
    }
}

@Composable
@Preview
@Preview(locale = "ar")
@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Preview(name = "Landscape", showBackground = true, widthDp = 640, heightDp = 320)
fun DocumentScreenPreview() {
    FairScanTheme {
        val image = fakeImage("gallica.bnf.fr-bpt6k5530456s-1", LocalContext.current).toBitmap()
        val document = fakeDocument(
            listOf(1, 2).map { "gallica.bnf.fr-bpt6k5530456s-$it" }.toImmutableList(),
            LocalContext.current
        )
        val key = PageViewKey("123", Rotation.R0, null, 0)
        DocumentScreen(
            uiState = DocumentUiState(1, CurrentPageUiState(key,image, COLOR, true), document),
            navigation = dummyNavigation(),
            onExportClick = {},
            onDeleteImage = { },
            onRotateImage = { _ -> },
            onColorModeSelected = { },
            onCropClick = { },
            onPageReorder = { _,_ -> },
            onPageSelected = { _ -> },
        )
    }
}
