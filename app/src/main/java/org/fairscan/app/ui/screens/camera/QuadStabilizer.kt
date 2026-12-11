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

import org.fairscan.imageprocessing.Point
import org.fairscan.imageprocessing.Quad
import org.fairscan.imageprocessing.norm

class QuadStabilizer {

    private var stableCount = 0
    private var missedFrames = 0
    private var lastRawQuad: Quad? = null
    private var smoothedQuad: Quad? = null

    val currentStableCount: Int get() = stableCount

    fun update(rawQuad: Quad?): Quad? {
        if (rawQuad == null) {
            missedFrames++
            if (missedFrames > 1) {
                stableCount = 0
                lastRawQuad = null
                smoothedQuad = null
            }
            return if (stableCount >= 3) smoothedQuad else null
        }

        missedFrames = 0
        val previousQuad = lastRawQuad
        lastRawQuad = rawQuad

        if (previousQuad == null) {
            stableCount = 1
            smoothedQuad = rawQuad
            return null
        }

        val dist = previousQuad.maxCornerDistanceTo(rawQuad)
        // 16f on 640x480 preview filters hand tremor while allowing steady hold
        if (dist < 16f) {
            stableCount++
            smoothedQuad = smoothedQuad?.let { lerpQuad(it, rawQuad, 0.35f) } ?: rawQuad
        } else {
            stableCount = 1
            smoothedQuad = rawQuad
        }

        return if (stableCount >= 3) smoothedQuad else null
    }

    fun autoCaptureProgress(requiredFrames: Int = 9): Float {
        if (stableCount < 3) return 0f
        return ((stableCount - 3).toFloat() / (requiredFrames - 3).coerceAtLeast(1)).coerceIn(0f, 1f)
    }
}

private fun Quad.maxCornerDistanceTo(other: Quad): Float {
    return listOf(
        norm(topLeft, other.topLeft),
        norm(topRight, other.topRight),
        norm(bottomRight, other.bottomRight),
        norm(bottomLeft, other.bottomLeft),
    ).max().toFloat()
}

fun lerp(a: Point, b: Point, alpha: Float): Point {
    return Point(
        x = a.x + alpha * (b.x - a.x),
        y = a.y + alpha * (b.y - a.y)
    )
}

fun lerpQuad(a: Quad, b: Quad, alpha: Float): Quad {
    return Quad(
        topLeft = lerp(a.topLeft, b.topLeft, alpha),
        topRight = lerp(a.topRight, b.topRight, alpha),
        bottomRight = lerp(a.bottomRight, b.bottomRight, alpha),
        bottomLeft = lerp(a.bottomLeft, b.bottomLeft, alpha),
    )
}
