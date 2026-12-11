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
package org.fairscan.app.ui.components

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.fairscan.app.THUMBNAIL_SIZE_DP
import org.fairscan.app.ui.state.DocumentUiModel
import org.fairscan.app.ui.theme.tabular
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

const val PAGE_LIST_ELEMENT_SIZE_DP = THUMBNAIL_SIZE_DP

data class CommonPageListState(
    val document: DocumentUiModel,
    val onPageClick: (Int) -> Unit,
    val onPageReorder: (String, Int) -> Unit,
    val listState: LazyListState,
    val showPageNumbers: Boolean,
    val currentPageIndex: Int? = null,
    val onLastItemPosition: ((Offset) -> Unit)? = null,
)

@Composable
fun CommonPageList(
    state: CommonPageListState,
    modifier: Modifier = Modifier,
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val reorderableLazyListState = rememberReorderableLazyListState(state.listState) { from, to ->
        val pageId = state.document.pages[from.index].key.pageId
        state.onPageReorder(pageId, to.index)
    }
    val content: LazyListScope.() -> Unit = {
        itemsIndexed(state.document.pages.map { it.key }, key = { _, item -> item.pageId }) { index, item ->
            ReorderableItem(reorderableLazyListState, key = item.pageId) { isDragging ->
                val dragBorderColor =
                    if (isDragging) MaterialTheme.colorScheme.primary else Color.Transparent
                val itemModifier = Modifier
                    .longPressDraggableHandle()
                    .border(
                        width = 2.dp,
                        color = dragBorderColor,
                        shape = RoundedCornerShape(10.dp)
                    )
                val image = state.document.thumbnail(index)
                if (image != null) {
                    PageThumbnail(image, index, state, itemModifier)
                }
            }
        }
    }
    if (isLandscape) {
        LazyColumn(
            state = state.listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = modifier,
            content = content,
        )
    } else {
        LazyRow(
            state = state.listState,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
    if (state.document.isEmpty()) {
        val layoutDirection = LocalLayoutDirection.current
        Box(
            modifier = Modifier
                .height(THUMBNAIL_SIZE_DP.dp)
                .addPositionCallback(
                    state.onLastItemPosition, LocalDensity.current, 0.5f, layoutDirection
                )
        ) {}
    }
}

@Composable
private fun PageThumbnail(
    image: Bitmap,
    index: Int,
    state: CommonPageListState,
    modifier: Modifier,
) {
    val bitmap = image.asImageBitmap()
    val isSelected = index == state.currentPageIndex
    val borderStroke = if (isSelected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, Color(0x33FFFFFF))
    }
    val maxImageSize = PAGE_LIST_ELEMENT_SIZE_DP.dp
    var imageModifier =
        if (bitmap.height > bitmap.width)
            Modifier.height(maxImageSize)
        else
            Modifier.width(maxImageSize)
    if (index == state.document.lastIndex()) {
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        imageModifier = imageModifier.addPositionCallback(
            state.onLastItemPosition, density, 1.0f, layoutDirection
        )
    }
    Box(modifier = modifier.height(PAGE_LIST_ELEMENT_SIZE_DP.dp)) {
        Card(
            elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 1.dp),
            shape = RoundedCornerShape(10.dp),
            border = borderStroke,
            modifier = Modifier
                .padding(3.dp)
                .align(Alignment.Center)
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = "${index + 1}",
                modifier = imageModifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { state.onPageClick(index) }
            )
        }
        if (state.showPageNumbers) {
            PageNumberBadge(index, isSelected)
        }
    }
}

@Composable
private fun BoxScope.PageNumberBadge(index: Int, isSelected: Boolean) {
    val bgColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        Color(0xCC0B101B)
    }
    val textColor = if (isSelected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        Color(0xFFF8FAFC)
    }
    Box(
        modifier = Modifier
            .padding(7.dp)
            .align(Alignment.BottomCenter)
            .background(bgColor, shape = CircleShape)
            .border(0.5.dp, Color(0x33FFFFFF), CircleShape)
            .padding(vertical = 1.dp, horizontal = 7.dp)
    ) {
        Text(
            text = "${index + 1}",
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            style = MaterialTheme.typography.labelSmall.tabular(),
            textAlign = TextAlign.Center,
        )
    }
}

fun Modifier.addPositionCallback(
    callback: ((Offset) -> Unit)?,
    density: Density,
    xFactor: Float,
    layoutDirection: LayoutDirection
): Modifier {
    if (callback == null) {
        return this
    }

    return this.onGloballyPositioned { coordinates ->
        with(density) {
            val width = PAGE_LIST_ELEMENT_SIZE_DP.dp.toPx()

            val x = when (layoutDirection) {
                LayoutDirection.Ltr -> width * xFactor
                LayoutDirection.Rtl -> width * (0.5f - xFactor)
            }

            callback(
                coordinates.localToWindow(Offset(x = x, y = width / 2))
            )
        }
    }
}
