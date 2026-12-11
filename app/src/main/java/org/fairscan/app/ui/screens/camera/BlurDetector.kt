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

import android.graphics.Bitmap
import androidx.core.graphics.scale

object BlurDetector {

    /**
     * Estimates focus sharpness via 4-neighbor Laplacian variance on a downscaled copy.
     * Returns true when variance falls below [threshold], indicating motion or focus blur.
     */
    fun isBlurry(bitmap: Bitmap, threshold: Double = 90.0): Boolean {
        val targetW = 180
        val targetH = ((bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1)) * targetW)
            .toInt()
            .coerceIn(60, 260)
        val scaled = if (bitmap.width > targetW) {
            bitmap.scale(targetW, targetH, filter = true)
        } else {
            bitmap
        }
        val w = scaled.width
        val h = scaled.height
        if (w < 3 || h < 3) return false

        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        if (scaled !== bitmap) scaled.recycle()

        val luma = DoubleArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            luma[i] = 0.299 * r + 0.587 * g + 0.114 * b
        }

        var sum = 0.0
        var sumSq = 0.0
        var count = 0
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val idx = row + x
                val lap = 4.0 * luma[idx] - luma[idx - 1] - luma[idx + 1] - luma[idx - w] - luma[idx + w]
                sum += lap
                sumSq += lap * lap
                count++
            }
        }
        if (count == 0) return false
        val mean = sum / count
        val variance = (sumSq / count) - (mean * mean)
        return variance < threshold
    }
}
