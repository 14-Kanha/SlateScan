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
package org.fairscan.app.ui.screens.word

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Title
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.fairscan.app.R
import org.fairscan.app.ui.components.BackButton
import org.fairscan.app.ui.theme.LiquidGlassCard
import org.fairscan.app.ui.theme.LiquidGlassPill
import org.fairscan.app.ui.theme.tabular
import java.io.FileOutputStream

private enum class WordViewMode {
    READ,
    EDIT,
    PRINT_VIEW,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WordViewerScreen(
    uri: Uri,
    title: String,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val paragraphs = remember(uri) { mutableStateListOf<WordParagraph>() }
    var isLoading by remember(uri) { mutableStateOf(true) }
    var loadError by remember(uri) { mutableStateOf(false) }
    var mode by remember(uri) { mutableStateOf(WordViewMode.READ) }

    LaunchedEffect(uri) {
        isLoading = true
        loadError = false
        val parsed = withContext(Dispatchers.IO) {
            runCatching { DocxCodec.parseFromUri(context, uri) }.getOrNull()
        }
        if (parsed != null) {
            paragraphs.clear()
            paragraphs.addAll(parsed)
        } else {
            loadError = true
        }
        isLoading = false
    }

    val printPages = remember(paragraphs.toList(), mode) {
        if (mode == WordViewMode.PRINT_VIEW) paginateForPrintView(paragraphs) else emptyList()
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
                            text = title.ifBlank { stringResource(R.string.word_viewer_title) },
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
                        if (!isLoading && !loadError) {
                            if (mode == WordViewMode.EDIT) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            val ok = withContext(Dispatchers.IO) {
                                                DocxCodec.saveToUri(context, uri, paragraphs.toList())
                                            }
                                            Toast.makeText(
                                                context,
                                                context.getString(
                                                    if (ok) R.string.word_saved else R.string.word_save_error
                                                ),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Save,
                                        contentDescription = stringResource(R.string.word_save),
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    printWordDocument(
                                        context = context,
                                        paragraphs = paragraphs.toList(),
                                        jobName = title.ifBlank { "SlateScan Word Document" }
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
            when {
                isLoading -> {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                loadError -> {
                    Text(
                        text = stringResource(R.string.word_open_error),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                mode == WordViewMode.READ -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 20.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(paragraphs, key = { _, p -> p.id }) { _, p ->
                            if (p.text.isNotBlank()) {
                                Text(
                                    text = p.text,
                                    style = if (p.isHeading) {
                                        MaterialTheme.typography.titleLarge
                                    } else {
                                        MaterialTheme.typography.bodyLarge
                                    },
                                    fontWeight = if (p.isBold || p.isHeading) FontWeight.SemiBold else FontWeight.Normal,
                                    fontStyle = if (p.isItalic) FontStyle.Italic else FontStyle.Normal,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            } else {
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }
                mode == WordViewMode.EDIT -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 16.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(paragraphs, key = { _, p -> p.id }) { index, p ->
                            LiquidGlassCard(
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = p.text,
                                        onValueChange = { updated ->
                                            paragraphs[index] = p.copy(text = updated)
                                        },
                                        textStyle = (if (p.isHeading) {
                                            MaterialTheme.typography.titleMedium
                                        } else {
                                            MaterialTheme.typography.bodyMedium
                                        }).copy(
                                            fontWeight = if (p.isBold || p.isHeading) FontWeight.SemiBold else FontWeight.Normal,
                                            fontStyle = if (p.isItalic) FontStyle.Italic else FontStyle.Normal,
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            IconButton(
                                                onClick = { paragraphs[index] = p.copy(isHeading = !p.isHeading) },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Title,
                                                    contentDescription = null,
                                                    tint = if (p.isHeading) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { paragraphs[index] = p.copy(isBold = !p.isBold) },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.FormatBold,
                                                    contentDescription = null,
                                                    tint = if (p.isBold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { paragraphs[index] = p.copy(isItalic = !p.isItalic) },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.FormatItalic,
                                                    contentDescription = null,
                                                    tint = if (p.isItalic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        if (paragraphs.size > 1) {
                                            IconButton(
                                                onClick = { paragraphs.removeAt(index) },
                                                modifier = Modifier.size(34.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    contentDescription = stringResource(R.string.delete),
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            LiquidGlassPill(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
                                        val nextId = (paragraphs.maxOfOrNull { it.id } ?: 0L) + 1L
                                        paragraphs.add(WordParagraph(id = nextId, text = ""))
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(stringResource(R.string.word_add_paragraph), style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
                mode == WordViewMode.PRINT_VIEW -> {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 16.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        itemsIndexed(printPages) { pageIndex, pageParagraphs ->
                            // A4 white paper sheet preview
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(0.707f)
                                    .shadow(
                                        elevation = 6.dp,
                                        shape = RoundedCornerShape(8.dp),
                                        ambientColor = Color(0x260F172A),
                                        spotColor = Color(0x260F172A),
                                    )
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color.White)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 24.dp, vertical = 22.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    pageParagraphs.forEach { p ->
                                        if (p.text.isNotBlank()) {
                                            Text(
                                                text = p.text,
                                                fontSize = if (p.isHeading) 14.sp else 11.sp,
                                                lineHeight = if (p.isHeading) 18.sp else 15.sp,
                                                fontWeight = if (p.isBold || p.isHeading) FontWeight.Bold else FontWeight.Normal,
                                                fontStyle = if (p.isItalic) FontStyle.Italic else FontStyle.Normal,
                                                color = Color(0xFF111315),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.word_page_footer, pageIndex + 1, printPages.size),
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = Color(0xFF6B7280),
                                    modifier = Modifier.align(Alignment.End)
                                )
                            }
                        }
                    }
                }
            }

            if (!isLoading && !loadError) {
                WordModeSwitcher(
                    currentMode = mode,
                    onSelectMode = { mode = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun WordModeSwitcher(
    currentMode: WordViewMode,
    onSelectMode: (WordViewMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassPill(
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        modifier = modifier
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WordModeChip(
                label = stringResource(R.string.word_view_mode),
                icon = Icons.Default.Visibility,
                selected = currentMode == WordViewMode.READ,
                onClick = { onSelectMode(WordViewMode.READ) },
            )
            WordModeChip(
                label = stringResource(R.string.word_edit_mode),
                icon = Icons.Default.Edit,
                selected = currentMode == WordViewMode.EDIT,
                onClick = { onSelectMode(WordViewMode.EDIT) },
            )
            WordModeChip(
                label = stringResource(R.string.word_print_view),
                icon = Icons.Default.Print,
                selected = currentMode == WordViewMode.PRINT_VIEW,
                onClick = { onSelectMode(WordViewMode.PRINT_VIEW) },
            )
        }
    }
}

@Composable
private fun WordModeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fgColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(CircleShape)
            .background(bgColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = fgColor, modifier = Modifier.size(16.dp))
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = fgColor)
    }
}

private fun paginateForPrintView(paragraphs: List<WordParagraph>): List<List<WordParagraph>> {
    val pages = mutableListOf<MutableList<WordParagraph>>()
    var currentPage = mutableListOf<WordParagraph>()
    var estimatedLines = 0
    val maxLinesPerPage = 32

    for (p in paragraphs) {
        val lines = ((p.text.length / 55) + 1) * (if (p.isHeading) 2 else 1)
        if (estimatedLines + lines > maxLinesPerPage && currentPage.isNotEmpty()) {
            pages.add(currentPage)
            currentPage = mutableListOf()
            estimatedLines = 0
        }
        currentPage.add(p)
        estimatedLines += lines
    }
    if (currentPage.isNotEmpty() || pages.isEmpty()) {
        pages.add(currentPage)
    }
    return pages
}

private fun printWordDocument(
    context: Context,
    paragraphs: List<WordParagraph>,
    jobName: String,
) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val adapter = object : PrintDocumentAdapter() {
        private var totalPages = 1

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
            totalPages = paginateForPrintView(paragraphs).size.coerceAtLeast(1)
            val info = PrintDocumentInfo.Builder(jobName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(totalPages)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback,
        ) {
            val pdfDoc = PdfDocument()
            try {
                val pageWidth = 595
                val pageHeight = 842
                val margin = 48
                val contentWidth = pageWidth - margin * 2
                val chunked = paginateForPrintView(paragraphs)

                chunked.forEachIndexed { pageIndex, pageParagraphs ->
                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageIndex + 1).create()
                    val page = pdfDoc.startPage(pageInfo)
                    val canvas = page.canvas
                    canvas.drawColor(AndroidColor.WHITE)

                    var y = margin.toFloat()
                    for (p in pageParagraphs) {
                        if (p.text.isBlank()) {
                            y += 10f
                            continue
                        }
                        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = AndroidColor.rgb(17, 19, 21)
                            textSize = if (p.isHeading) 16f else 11.5f
                            typeface = when {
                                (p.isBold || p.isHeading) && p.isItalic -> Typeface.defaultFromStyle(Typeface.BOLD_ITALIC)
                                p.isBold || p.isHeading -> Typeface.DEFAULT_BOLD
                                p.isItalic -> Typeface.defaultFromStyle(Typeface.ITALIC)
                                else -> Typeface.DEFAULT
                            }
                        }
                        val layout = StaticLayout.Builder
                            .obtain(p.text, 0, p.text.length, paint, contentWidth)
                            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                            .setLineSpacing(2f, 1.15f)
                            .build()
                        canvas.save()
                        canvas.translate(margin.toFloat(), y)
                        layout.draw(canvas)
                        canvas.restore()
                        y += layout.height + 10f
                    }

                    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = AndroidColor.rgb(107, 114, 128)
                        textSize = 9.5f
                        textAlign = Paint.Align.RIGHT
                    }
                    canvas.drawText(
                        "Page ${pageIndex + 1} of ${chunked.size}",
                        (pageWidth - margin).toFloat(),
                        (pageHeight - 24).toFloat(),
                        footerPaint
                    )
                    pdfDoc.finishPage(page)
                }

                FileOutputStream(destination.fileDescriptor).use { out ->
                    pdfDoc.writeTo(out)
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message)
            } finally {
                pdfDoc.close()
            }
        }
    }
    printManager.print(jobName, adapter, PrintAttributes.Builder().build())
}
