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
package org.fairscan.app

import org.junit.Assert.assertEquals
import org.junit.Test

class DuplexInterleavingTest {

    @Test
    fun interleaveDuplexIds_arrangesOddThenEvenPagesInOrder() {
        val fronts = listOf("1", "3", "5", "7")
        val backs = listOf("2", "4", "6", "8")

        val arranged = MainViewModel.interleaveDuplexIds(fronts, backs)

        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", "8"), arranged)
    }

    @Test
    fun interleaveDuplexIds_handlesMissingLastBackPage() {
        val fronts = listOf("1", "3", "5")
        val backs = listOf("2", "4")

        val arranged = MainViewModel.interleaveDuplexIds(fronts, backs)

        assertEquals(listOf("1", "2", "3", "4", "5"), arranged)
    }
}
