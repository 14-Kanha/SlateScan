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

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.fairscan.app.R

@Composable
fun rememberConfirmedNewScan(
    hasUnexportedChanges: suspend () -> Boolean,
    onNewScan: () -> Unit,
): () -> Unit {
    val showDialog = rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val currentCheck by rememberUpdatedState(hasUnexportedChanges)
    val currentOnNewScan by rememberUpdatedState(onNewScan)

    if (showDialog.value) {
        NewScanDialog(currentOnNewScan, showDialog, stringResource(R.string.scan_new))
    }
    return {
        if (!showDialog.value) {
            scope.launch {
                if (currentCheck()) showDialog.value = true else currentOnNewScan()
            }
        }
    }
}

@Composable
fun NewScanDialog(onConfirm: () -> Unit, showDialog: MutableState<Boolean>, title: String) {
    ConfirmationDialog(title, stringResource(R.string.new_document_warning), showDialog, onConfirm)
}

@Composable
fun ConfirmationDialog(
    title: String,
    message: String,
    showDialog: MutableState<Boolean>,
    onConfirm: () -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    AlertDialog(
        shape = shape,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            TextButton(onClick = {
                showDialog.value = false
                onConfirm()
            }) {
                Text(
                    text = stringResource(R.string.yes),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = { showDialog.value = false }) {
                Text(
                    text = stringResource(R.string.cancel),
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        onDismissRequest = { showDialog.value = false },
    )
}
