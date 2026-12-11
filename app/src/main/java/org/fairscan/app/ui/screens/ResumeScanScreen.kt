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

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.toImmutableList
import org.fairscan.app.R
import org.fairscan.app.domain.PageViewKey
import org.fairscan.app.domain.Rotation
import org.fairscan.app.ui.components.MainActionButton
import org.fairscan.app.ui.components.SecondaryPillButton
import org.fairscan.app.ui.components.isLandscape
import org.fairscan.app.ui.components.pageCountText
import org.fairscan.app.ui.fakeDocument
import org.fairscan.app.ui.fakeImage
import org.fairscan.app.ui.screens.document.CurrentPageUiState
import org.fairscan.app.ui.screens.document.DocumentUiState
import org.fairscan.app.ui.theme.FairScanTheme
import org.fairscan.app.ui.theme.LiquidGlassCard
import org.fairscan.app.ui.theme.LiquidGlassPill
import org.fairscan.app.ui.theme.tabular
import org.fairscan.imageprocessing.ColorMode

@Composable
fun ResumeScanScreen(
    currentDocument: DocumentUiState,
    onResumeScan: () -> Unit,
    onStartNewScan: () -> Unit,
) {
    val pageCount = currentDocument.document.pageCount()
    val firstPageThumbnail = currentDocument.currentPage?.bitmap
    val isLandscape = isLandscape(LocalConfiguration.current)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(24.dp),
                modifier = Modifier.widthIn(max = if (isLandscape) 640.dp else 440.dp)
            ) {
                if (!isLandscape) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FirstPageThumbnail(
                            firstPageThumbnail,
                            modifier = Modifier
                                .heightIn(max = 280.dp)
                                .clickable(onClick = onResumeScan)
                        )
                        ResumeScanDetails(pageCount, onResumeScan, onStartNewScan)
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FirstPageThumbnail(
                            firstPageThumbnail,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(0.7f)
                                .clickable(onClick = onResumeScan)
                        )
                        Column(
                            modifier = Modifier.weight(1.2f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            ResumeScanDetails(pageCount, onResumeScan, onStartNewScan)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FirstPageThumbnail(firstPageThumbnail: Bitmap?, modifier: Modifier) {
    firstPageThumbnail?.let { bmp ->
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(12.dp),
                        ambientColor = Color(0x260F172A),
                        spotColor = Color(0x260F172A),
                    )
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Fit,
            )
        }
    }
}

@Composable
private fun ResumeScanDetails(
    pageCount: Int,
    onResumeScan: () -> Unit,
    onStartNewScan: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        LiquidGlassPill(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                text = "${stringResource(R.string.scan_current)} · ${pageCountText(pageCount)}",
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(4.dp))

        MainActionButton(
            onClick = onResumeScan,
            text = stringResource(R.string.scan_resume),
            icon = Icons.AutoMirrored.Filled.ArrowForward,
            modifier = Modifier.fillMaxWidth()
        )

        SecondaryPillButton(
            onClick = onStartNewScan,
            text = stringResource(R.string.scan_new),
            icon = Icons.Outlined.Add,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = stringResource(R.string.scan_discard_current),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Preview(showBackground = true, widthDp = 320, heightDp = 640)
@Preview(showBackground = true, widthDp = 640, heightDp = 320)
@Composable
fun ResumeScanScreenPreview() {
    val image = fakeImage("gallica.bnf.fr-bpt6k5530456s-1", LocalContext.current).toBitmap()
    val document = fakeDocument(
        listOf(1, 2).map { "gallica.bnf.fr-bpt6k5530456s-$it" }.toImmutableList(),
        LocalContext.current
    )
    val key = PageViewKey("123", Rotation.R0, null, 0)
    FairScanTheme {
        ResumeScanScreen(
            DocumentUiState(1, CurrentPageUiState(key, image, ColorMode.COLOR, true), document),
            {}, {}
        )
    }
}
