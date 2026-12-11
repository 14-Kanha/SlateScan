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
import android.net.Uri
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class WordParagraph(
    val id: Long,
    val text: String,
    val isHeading: Boolean = false,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
)

object DocxCodec {

    fun parseFromUri(context: Context, uri: Uri): List<WordParagraph> {
        val documentXmlBytes = context.contentResolver.openInputStream(uri)?.use { input ->
            extractEntry(ZipInputStream(input), "word/document.xml")
        } ?: error("Cannot open input stream for $uri")

        return parseDocumentXml(documentXmlBytes)
    }

    fun parseDocumentXml(xmlBytes: ByteArray): List<WordParagraph> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        val paragraphs = mutableListOf<WordParagraph>()
        var nextId = 1L

        var inParagraph = false
        var inRun = false
        var inRunProps = false
        var inText = false
        var isHeading = false
        var isBold = false
        var isItalic = false
        val textBuffer = StringBuilder()

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            val tagName = parser.name?.substringAfter(':')
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (tagName) {
                        "p" -> {
                            inParagraph = true
                            isHeading = false
                            isBold = false
                            isItalic = false
                            textBuffer.clear()
                        }
                        "pStyle" -> if (inParagraph) {
                            val styleVal = parser.getAttributeValue(null, "w:val")
                                ?: parser.getAttributeValue(null, "val")
                            if (styleVal?.startsWith("Heading", ignoreCase = true) == true ||
                                styleVal?.equals("Title", ignoreCase = true) == true
                            ) {
                                isHeading = true
                            }
                        }
                        "r" -> if (inParagraph) inRun = true
                        "rPr" -> if (inRun) inRunProps = true
                        "b" -> if (inRunProps) {
                            val v = parser.getAttributeValue(null, "w:val")
                                ?: parser.getAttributeValue(null, "val")
                            if (v != "0" && v != "false") isBold = true
                        }
                        "i" -> if (inRunProps) {
                            val v = parser.getAttributeValue(null, "w:val")
                                ?: parser.getAttributeValue(null, "val")
                            if (v != "0" && v != "false") isItalic = true
                        }
                        "t" -> if (inRun) inText = true
                        "tab" -> if (inRun) textBuffer.append("    ")
                        "br" -> if (inRun) textBuffer.append('\n')
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inText) {
                        textBuffer.append(parser.text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (tagName) {
                        "t" -> inText = false
                        "rPr" -> inRunProps = false
                        "r" -> inRun = false
                        "p" -> {
                            if (inParagraph) {
                                paragraphs.add(
                                    WordParagraph(
                                        id = nextId++,
                                        text = textBuffer.toString(),
                                        isHeading = isHeading,
                                        isBold = isBold || isHeading,
                                        isItalic = isItalic,
                                    )
                                )
                                inParagraph = false
                            }
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        if (paragraphs.isEmpty()) {
            paragraphs.add(WordParagraph(id = 1L, text = ""))
        }
        return paragraphs
    }

    fun saveToUri(context: Context, uri: Uri, paragraphs: List<WordParagraph>): Boolean {
        return try {
            val newXml = buildDocumentXml(paragraphs)
            val tempFile = File.createTempFile("slatescan_docx_", ".docx", context.cacheDir)
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    ZipInputStream(input).use { zipIn ->
                        ZipOutputStream(tempFile.outputStream()).use { zipOut ->
                            var entry = zipIn.nextEntry
                            while (entry != null) {
                                zipOut.putNextEntry(ZipEntry(entry.name))
                                if (entry.name == "word/document.xml") {
                                    zipOut.write(newXml)
                                } else {
                                    zipIn.copyTo(zipOut)
                                }
                                zipOut.closeEntry()
                                zipIn.closeEntry()
                                entry = zipIn.nextEntry
                            }
                        }
                    }
                } ?: return false

                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    tempFile.inputStream().use { it.copyTo(out) }
                } ?: return false
                true
            } finally {
                tempFile.delete()
            }
        } catch (_: Exception) {
            false
        }
    }

    fun buildDocumentXml(paragraphs: List<WordParagraph>): ByteArray {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">")
        sb.append("<w:body>")
        for (p in paragraphs) {
            sb.append("<w:p>")
            if (p.isHeading) {
                sb.append("<w:pPr><w:pStyle w:val=\"Heading1\"/></w:pPr>")
            }
            sb.append("<w:r>")
            if (p.isBold || p.isItalic) {
                sb.append("<w:rPr>")
                if (p.isBold) sb.append("<w:b/>")
                if (p.isItalic) sb.append("<w:i/>")
                sb.append("</w:rPr>")
            }
            sb.append("<w:t xml:space=\"preserve\">")
            sb.append(escapeXml(p.text))
            sb.append("</w:t>")
            sb.append("</w:r>")
            sb.append("</w:p>")
        }
        sb.append("<w:sectPr/></w:body></w:document>")
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun extractEntry(zipIn: ZipInputStream, targetName: String): ByteArray? {
        zipIn.use { zin ->
            var entry = zin.nextEntry
            while (entry != null) {
                if (entry.name == targetName) {
                    val out = ByteArrayOutputStream()
                    zin.copyTo(out)
                    return out.toByteArray()
                }
                zin.closeEntry()
                entry = zin.nextEntry
            }
        }
        return null
    }

    private fun escapeXml(text: String): String {
        return buildString(text.length) {
            for (ch in text) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&apos;")
                    else -> append(ch)
                }
            }
        }
    }
}
