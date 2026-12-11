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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.fairscan.app.R
import org.fairscan.app.ui.Navigation
import org.fairscan.app.ui.theme.CameraBackdrop
import org.fairscan.app.ui.theme.LiquidGlassIconButton
import org.fairscan.app.ui.theme.LiquidGlassSurface

@Composable
fun MyScaffold(
    navigation: Navigation,
    pageListState: CommonPageListState? = null,
    onCameraCanvas: Boolean = false,
    bottomBar: @Composable () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    val containerColor = if (onCameraCanvas) CameraBackdrop else MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(containerColor)
    ) {
        if (!isLandscape(LocalConfiguration.current)) {
            Scaffold(
                containerColor = containerColor,
                bottomBar = {
                    if (pageListState == null) {
                        bottomBar()
                    } else {
                        DocumentBar(
                            pageListState = pageListState,
                            buttonBar = bottomBar,
                            onCameraCanvas = onCameraCanvas,
                        )
                    }
                }
            ) { innerPadding ->
                content(
                    Modifier
                        .padding(innerPadding)
                        .fillMaxSize()
                )
            }
        } else {
            Scaffold(
                containerColor = containerColor,
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .padding(innerPadding)
                        .fillMaxSize()
                ) {
                    content(Modifier.weight(2f))
                    if (pageListState == null) {
                        bottomBar()
                    } else {
                        DocumentBar(
                            pageListState = pageListState,
                            buttonBar = bottomBar,
                            onCameraCanvas = onCameraCanvas,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
        if (navigation.shouldDisplayBackButton()) {
            BackButton(
                onClick = navigation.back,
                onCameraCanvas = onCameraCanvas,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
        AppOverflowMenu(
            navigation = navigation,
            onCameraCanvas = onCameraCanvas,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

@Composable
fun DocumentBar(
    pageListState: CommonPageListState,
    buttonBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onCameraCanvas: Boolean = false,
) {
    val isLandscape = isLandscape(LocalConfiguration.current)
    val glassShape = if (isLandscape) {
        RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
    } else {
        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    }

    LiquidGlassSurface(
        modifier = modifier,
        shape = glassShape,
        onCameraCanvas = onCameraCanvas,
        elevation = 8.dp,
        contentPadding = PaddingValues(0.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.then(
                if (isLandscape) Modifier.fillMaxSize() else Modifier.fillMaxWidth().navigationBarsPadding()
            )
        ) {
            Box(
                modifier = if (isLandscape) {
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp)
                }
            ) {
                CommonPageList(pageListState, modifier = Modifier.fillMaxWidth())
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = if (onCameraCanvas) Color(0x1FFFFFFF) else MaterialTheme.colorScheme.outlineVariant
            )

            if (isLandscape) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    buttonBar()
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    buttonBar()
                }
            }
        }
    }
}

fun isLandscape(configuration: Configuration): Boolean {
    return configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
}

@Composable
fun AppOverflowMenu(
    navigation: Navigation,
    modifier: Modifier = Modifier,
    onCameraCanvas: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        LiquidGlassIconButton(
            onClick = { expanded = true },
            size = 40.dp,
            onCameraCanvas = onCameraCanvas,
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = stringResource(R.string.menu),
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
            navigation.toSettingsScreen?.let { toSettings ->
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    text = {
                        Text(
                            stringResource(R.string.settings),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    onClick = {
                        expanded = false
                        toSettings()
                    }
                )
            }

            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                text = {
                    Text(
                        stringResource(R.string.about),
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                onClick = {
                    expanded = false
                    navigation.toAboutScreen()
                }
            )
        }
    }
}
