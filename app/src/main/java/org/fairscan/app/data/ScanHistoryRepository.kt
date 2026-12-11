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
package org.fairscan.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ScanFolder(
    val id: String,
    val name: String,
    val createdAtMs: Long,
)

data class ScanHistoryItem(
    val id: String,
    val title: String,
    val filePath: String,
    val pageCount: Int,
    val sizeInBytes: Long,
    val timestampMs: Long,
    val sourceKey: String = "",
    val folderId: String? = null,
    val isFavourite: Boolean = false,
    val thumbnailPath: String? = null,
)

class ScanHistoryRepository(context: Context) {

    private val historyDir = File(context.filesDir, "scan_history").apply { mkdirs() }
    private val indexFile = File(historyDir, "index.json")
    private val foldersFile = File(historyDir, "folders.json")
    private val lock = Any()

    fun list(): List<ScanHistoryItem> = synchronized(lock) {
        readIndex().filter { File(it.filePath).exists() }
    }

    fun listFolders(): List<ScanFolder> = synchronized(lock) {
        readFolders()
    }

    fun createFolder(name: String): ScanFolder = synchronized(lock) {
        historyDir.mkdirs()
        val folders = readFolders().toMutableList()
        val folder = ScanFolder(
            id = "folder_${System.currentTimeMillis()}",
            name = name.trim().ifBlank { "New Folder" },
            createdAtMs = System.currentTimeMillis(),
        )
        folders.add(0, folder)
        writeFolders(folders)
        folder
    }

    fun renameFolder(folderId: String, newName: String) = synchronized(lock) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return@synchronized
        val folders = readFolders().map {
            if (it.id == folderId) it.copy(name = trimmed) else it
        }
        writeFolders(folders)
    }

    fun deleteFolder(folderId: String) = synchronized(lock) {
        val folders = readFolders().filterNot { it.id == folderId }
        writeFolders(folders)
        val updatedDocs = readIndex().map {
            if (it.folderId == folderId) it.copy(folderId = null) else it
        }
        writeIndex(updatedDocs)
    }

    fun archivePdf(
        sourceFile: File,
        title: String,
        pageCount: Int,
        sourceKey: String,
        folderId: String? = null,
        thumbnailBytes: ByteArray? = null,
    ): ScanHistoryItem = synchronized(lock) {
        historyDir.mkdirs()
        val existing = readIndex().toMutableList()
        val existingForKey = existing.firstOrNull { it.sourceKey == sourceKey && sourceKey.isNotEmpty() }
        if (existingForKey != null) {
            val dest = File(existingForKey.filePath)
            sourceFile.copyTo(dest, overwrite = true)
            val thumbPath = existingForKey.thumbnailPath ?: if (thumbnailBytes != null) {
                val tf = File(historyDir, "${existingForKey.id}_thumb.jpg")
                tf.writeBytes(thumbnailBytes)
                tf.absolutePath
            } else null
            val updated = existingForKey.copy(
                title = title.ifBlank { existingForKey.title },
                pageCount = pageCount,
                sizeInBytes = dest.length(),
                timestampMs = System.currentTimeMillis(),
                folderId = folderId ?: existingForKey.folderId,
                thumbnailPath = thumbPath,
            )
            val idx = existing.indexOf(existingForKey)
            existing[idx] = updated
            writeIndex(existing)
            return@synchronized updated
        }

        val now = System.currentTimeMillis()
        val id = "scan_$now"
        val destFile = File(historyDir, "$id.pdf")
        sourceFile.copyTo(destFile, overwrite = true)
        val thumbPath = if (thumbnailBytes != null) {
            val tf = File(historyDir, "${id}_thumb.jpg")
            tf.writeBytes(thumbnailBytes)
            tf.absolutePath
        } else null
        val item = ScanHistoryItem(
            id = id,
            title = title.ifBlank { "Scan $now" },
            filePath = destFile.absolutePath,
            pageCount = pageCount,
            sizeInBytes = destFile.length(),
            timestampMs = now,
            sourceKey = sourceKey,
            folderId = folderId,
            thumbnailPath = thumbPath,
        )
        existing.add(0, item)
        writeIndex(existing)
        item
    }

    fun toggleFavourite(id: String) = synchronized(lock) {
        val updated = readIndex().map {
            if (it.id == id) it.copy(isFavourite = !it.isFavourite) else it
        }
        writeIndex(updated)
    }

    fun renameDocument(id: String, newTitle: String) = synchronized(lock) {
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty()) return@synchronized
        val updated = readIndex().map {
            if (it.id == id) it.copy(title = trimmed) else it
        }
        writeIndex(updated)
    }

    fun moveToFolder(id: String, folderId: String?) = synchronized(lock) {
        val updated = readIndex().map {
            if (it.id == id) it.copy(folderId = folderId) else it
        }
        writeIndex(updated)
    }

    fun delete(id: String) = synchronized(lock) {
        val current = readIndex().toMutableList()
        val target = current.firstOrNull { it.id == id }
        if (target != null) {
            File(target.filePath).delete()
            target.thumbnailPath?.let { File(it).delete() }
            current.remove(target)
            writeIndex(current)
        }
    }

    private fun readIndex(): List<ScanHistoryItem> {
        if (!indexFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(indexFile.readText())
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ScanHistoryItem(
                            id = obj.getString("id"),
                            title = obj.getString("title"),
                            filePath = obj.getString("filePath"),
                            pageCount = obj.optInt("pageCount", 1),
                            sizeInBytes = obj.optLong("sizeInBytes", 0L),
                            timestampMs = obj.optLong("timestampMs", 0L),
                            sourceKey = obj.optString("sourceKey", ""),
                            folderId = obj.optString("folderId", "").ifEmpty { null },
                            isFavourite = obj.optBoolean("isFavourite", false),
                            thumbnailPath = obj.optString("thumbnailPath", "").ifEmpty { null },
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeIndex(items: List<ScanHistoryItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("filePath", item.filePath)
                    put("pageCount", item.pageCount)
                    put("sizeInBytes", item.sizeInBytes)
                    put("timestampMs", item.timestampMs)
                    put("sourceKey", item.sourceKey)
                    put("folderId", item.folderId ?: "")
                    put("isFavourite", item.isFavourite)
                    put("thumbnailPath", item.thumbnailPath ?: "")
                }
            )
        }
        indexFile.writeText(arr.toString())
    }

    private fun readFolders(): List<ScanFolder> {
        if (!foldersFile.exists()) return emptyList()
        return try {
            val arr = JSONArray(foldersFile.readText())
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        ScanFolder(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun writeFolders(folders: List<ScanFolder>) {
        val arr = JSONArray()
        folders.forEach { folder ->
            arr.put(
                JSONObject().apply {
                    put("id", folder.id)
                    put("name", folder.name)
                    put("createdAtMs", folder.createdAtMs)
                }
            )
        }
        foldersFile.writeText(arr.toString())
    }
}
