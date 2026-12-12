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
package org.fairscan.app.ui.screens

import android.graphics.BitmapFactory
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.fairscan.app.R
import org.fairscan.app.data.ScanFolder
import org.fairscan.app.data.ScanHistoryItem
import org.fairscan.app.data.ScanHistoryRepository
import org.fairscan.app.ui.Navigation
import org.fairscan.app.ui.components.AppOverflowMenu
import org.fairscan.app.ui.components.BackButton
import org.fairscan.app.ui.components.pageCountText
import org.fairscan.app.ui.theme.LiquidGlassCard
import org.fairscan.app.ui.theme.tabular
import java.io.File
import java.util.Date

private enum class HomeFilter {
    ALL,
    RECENT,
    FAVOURITES,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: ScanHistoryRepository,
    navigation: Navigation,
    activeFolderId: String?,
    onSelectFolder: (String?) -> Unit,
    onScanClick: () -> Unit,
    onImportPhotosClick: () -> Unit,
    onOpenPdfPickerClick: () -> Unit,
    onOpenWordPickerClick: () -> Unit,
    onOpenDocument: (ScanHistoryItem) -> Unit,
    onSharePdf: (File) -> Unit,
) {
    val context = LocalContext.current
    var refreshTrigger by remember { mutableIntStateOf(0) }
    val allDocs = remember(refreshTrigger) { repository.list() }
    val allFolders = remember(refreshTrigger) { repository.listFolders() }
    val activeFolder = remember(activeFolderId, allFolders) {
        allFolders.firstOrNull { it.id == activeFolderId }
    }

    var filter by rememberSaveable { mutableStateOf(HomeFilter.ALL) }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    var showCreateFolderDialog by rememberSaveable { mutableStateOf(false) }
    var folderToRename by remember { mutableStateOf<ScanFolder?>(null) }
    var docToRename by remember { mutableStateOf<ScanHistoryItem?>(null) }
    var docToMove by remember { mutableStateOf<ScanHistoryItem?>(null) }

    BackHandler(enabled = activeFolder != null || isSearchOpen) {
        when {
            isSearchOpen -> {
                isSearchOpen = false
                searchQuery = ""
            }
            activeFolder != null -> onSelectFolder(null)
        }
    }

    val filteredFolders = remember(allFolders, searchQuery, activeFolder) {
        if (activeFolder != null) emptyList()
        else if (searchQuery.isBlank()) allFolders
        else allFolders.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    val filteredDocs = remember(allDocs, activeFolder, filter, searchQuery) {
        var list = if (activeFolder != null) {
            allDocs.filter { it.folderId == activeFolder.id }
        } else {
            allDocs
        }
        if (filter == HomeFilter.FAVOURITES) {
            list = list.filter { it.isFavourite }
        } else if (filter == HomeFilter.RECENT) {
            val sevenDaysAgo = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
            list = list.filter { it.timestampMs >= sevenDaysAgo }
        }
        if (searchQuery.isNotBlank()) {
            list = list.filter { it.title.contains(searchQuery, ignoreCase = true) }
        }
        list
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
                    navigationIcon = {
                        if (activeFolder != null) {
                            BackButton(
                                onClick = { onSelectFolder(null) },
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    },
                    title = {
                        if (isSearchOpen) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text(stringResource(R.string.search_hint)) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text(
                                text = activeFolder?.name ?: stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            if (isSearchOpen) {
                                isSearchOpen = false
                                searchQuery = ""
                            } else {
                                isSearchOpen = true
                            }
                        }) {
                            Icon(
                                imageVector = if (isSearchOpen) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = stringResource(R.string.search_hint)
                            )
                        }
                        AppOverflowMenu(
                            navigation = navigation,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                )

                if (activeFolder == null) {
                    HomeQuickTabStrip(
                        onOpenPdfPickerClick = onOpenPdfPickerClick,
                        onOpenWordPickerClick = onOpenWordPickerClick,
                        onImportPhotosClick = onImportPhotosClick,
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 104.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(bottom = 4.dp)
                    ) {
                        HomeFilterChip(
                            label = stringResource(R.string.filter_all_docs),
                            selected = filter == HomeFilter.ALL,
                            onClick = { filter = HomeFilter.ALL }
                        )
                        HomeFilterChip(
                            label = stringResource(R.string.filter_recent),
                            selected = filter == HomeFilter.RECENT,
                            onClick = { filter = HomeFilter.RECENT }
                        )
                        HomeFilterChip(
                            label = stringResource(R.string.filter_favourites),
                            selected = filter == HomeFilter.FAVOURITES,
                            onClick = { filter = HomeFilter.FAVOURITES }
                        )
                    }
                }

                if (activeFolder == null) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.folders_count, filteredFolders.size),
                                style = MaterialTheme.typography.titleSmall.tabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            IconButton(
                                onClick = { showCreateFolderDialog = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CreateNewFolder,
                                    contentDescription = stringResource(R.string.create_folder),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    items(filteredFolders, key = { it.id }) { folder ->
                        val docCount = allDocs.count { it.folderId == folder.id }
                        FolderRowCard(
                            folder = folder,
                            docCount = docCount,
                            onClick = { onSelectFolder(folder.id) },
                            onRename = { folderToRename = folder },
                            onDelete = {
                                repository.deleteFolder(folder.id)
                                refreshTrigger++
                            }
                        )
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.documents_count, filteredDocs.size),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                    )
                }

                if (filteredDocs.isEmpty()) {
                    item {
                        LiquidGlassCard(
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(24.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.scan_history_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                } else {
                    items(filteredDocs, key = { it.id }) { doc ->
                        val file = File(doc.filePath)
                        DocumentRowCard(
                            doc = doc,
                            onOpen = { onOpenDocument(doc) },
                            onToggleFavourite = {
                                repository.toggleFavourite(doc.id)
                                refreshTrigger++
                            },
                            onMoveToFolder = { docToMove = doc },
                            onShare = {
                                if (doc.filePath.isNotEmpty() && file.exists()) {
                                    onSharePdf(file)
                                } else {
                                    onOpenDocument(doc)
                                }
                            },
                            onRename = { docToRename = doc },
                            onDelete = {
                                repository.delete(doc.id)
                                refreshTrigger++
                            }
                        )
                    }
                }
            }

            // Dual Pill FAB [ Camera | + ] matching reference Doc Scanner layout
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(18.dp)
                    .shadow(
                        elevation = 8.dp,
                        shape = CircleShape,
                        ambientColor = Color(0x330F172A),
                        spotColor = Color(0x330F172A),
                    )
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clickable(onClick = onScanClick)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = stringResource(R.string.scan_new),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.25f))
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clickable(onClick = onImportPhotosClick)
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.import_photos),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }

    if (showCreateFolderDialog) {
        TextInputDialog(
            title = stringResource(R.string.create_folder),
            initialValue = "",
            placeholder = stringResource(R.string.folder_name_hint),
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                repository.createFolder(name)
                showCreateFolderDialog = false
                refreshTrigger++
            }
        )
    }

    folderToRename?.let { folder ->
        TextInputDialog(
            title = stringResource(R.string.rename),
            initialValue = folder.name,
            placeholder = stringResource(R.string.folder_name_hint),
            onDismiss = { folderToRename = null },
            onConfirm = { name ->
                repository.renameFolder(folder.id, name)
                folderToRename = null
                refreshTrigger++
            }
        )
    }

    docToRename?.let { doc ->
        TextInputDialog(
            title = stringResource(R.string.rename),
            initialValue = doc.title,
            placeholder = stringResource(R.string.filename),
            onDismiss = { docToRename = null },
            onConfirm = { name ->
                repository.renameDocument(doc.id, name)
                docToRename = null
                refreshTrigger++
            }
        )
    }

    docToMove?.let { doc ->
        val shape = RoundedCornerShape(22.dp)
        AlertDialog(
            shape = shape,
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
            onDismissRequest = { docToMove = null },
            title = { Text(stringResource(R.string.move_to_folder), style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                repository.moveToFolder(doc.id, null)
                                docToMove = null
                                refreshTrigger++
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.root_folder), style = MaterialTheme.typography.bodyLarge)
                    }
                    allFolders.forEach { folder ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    repository.moveToFolder(doc.id, folder.id)
                                    docToMove = null
                                    refreshTrigger++
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(folder.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { docToMove = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun HomeQuickTabStrip(
    onOpenPdfPickerClick: () -> Unit,
    onOpenWordPickerClick: () -> Unit,
    onImportPhotosClick: () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
    ) {
        HomeQuickTab(
            icon = Icons.Default.Home,
            label = stringResource(R.string.tab_home),
            selected = true,
            onClick = {}
        )
        HomeQuickTab(
            icon = Icons.Default.PictureAsPdf,
            label = stringResource(R.string.tab_pdf_viewer),
            selected = false,
            onClick = onOpenPdfPickerClick
        )
        HomeQuickTab(
            icon = Icons.Default.Description,
            label = stringResource(R.string.tab_word_viewer),
            selected = false,
            onClick = onOpenWordPickerClick
        )
        HomeQuickTab(
            icon = Icons.Default.AddPhotoAlternate,
            label = stringResource(R.string.import_photos),
            selected = false,
            onClick = onImportPhotosClick
        )
    }
}

@Composable
private fun HomeQuickTab(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tint,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        }
        Spacer(Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(2.dp)
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
        )
    }
}

@Composable
private fun HomeFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, if (selected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = fg)
    }
}

@Composable
private fun FolderRowCard(
    folder: ScanFolder,
    docCount: Int,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val dateStr = remember(folder.createdAtMs) {
        DateFormat.getMediumDateFormat(context).format(Date(folder.createdAtMs))
    }
    var menuExpanded by remember { mutableStateOf(false) }

    LiquidGlassCard(
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$dateStr · $docCount",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = stringResource(R.string.menu),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.rename)) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DocumentRowCard(
    doc: ScanHistoryItem,
    onOpen: () -> Unit,
    onToggleFavourite: () -> Unit,
    onMoveToFolder: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val dateStr = remember(doc.timestampMs) {
        DateFormat.getMediumDateFormat(context).format(Date(doc.timestampMs))
    }
    val sizeStr = remember(doc.sizeInBytes) {
        Formatter.formatShortFileSize(context, doc.sizeInBytes)
    }
    val thumbBitmap = remember(doc.thumbnailPath) {
        doc.thumbnailPath?.let { path ->
            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
    }
    var menuExpanded by remember { mutableStateOf(false) }

    LiquidGlassCard(
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = 48.dp, height = 56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
            ) {
                if (thumbBitmap != null) {
                    Image(
                        bitmap = thumbBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${pageCountText(doc.pageCount)} · $sizeStr · $dateStr",
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onToggleFavourite, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (doc.isFavourite) Icons.Default.Star else Icons.Outlined.StarBorder,
                    contentDescription = stringResource(R.string.filter_favourites),
                    tint = if (doc.isFavourite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = stringResource(R.string.menu),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.open)) },
                        onClick = {
                            menuExpanded = false
                            onOpen()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.share)) },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.move_to_folder)) },
                        onClick = {
                            menuExpanded = false
                            onMoveToFolder()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.rename)) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    initialValue: String,
    placeholder: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initialValue) }
    val shape = RoundedCornerShape(22.dp)
    AlertDialog(
        shape = shape,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                placeholder = { Text(placeholder) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }) {
                Text(stringResource(R.string.yes), fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
