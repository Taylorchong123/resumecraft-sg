package com.example.domain

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.ResumeJsonCodec
import com.example.data.model.ResumeDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.InflaterInputStream
import java.util.zip.ZipInputStream

enum class UploadedFileType(val badge: String) {
    PDF("PDF"),
    DOCX("DOCX"),
    TEXT("TXT"),
    JSON("JSON")
}

data class UploadedResumeData(
    val fileName: String,
    val fileType: UploadedFileType,
    val extractedText: String,
    val wordCount: Int,
    val parsedDocument: ResumeDocument? = null,
    val extractionWarning: String? = null
)

object ResumeFileExtractor {

    private const val MAX_FILE_BYTES = 10 * 1024 * 1024 // 10 MB safety cap

    suspend fun extractFromUri(
        context: Context,
        uri: Uri,
        jsonCodec: ResumeJsonCodec = ResumeJsonCodec()
    ): Result<UploadedResumeData> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val displayName = queryDisplayName(context, uri) ?: "uploaded_resume"
            val mimeType = resolver.getType(uri).orEmpty().lowercase(Locale.ENGLISH)
            val ext = displayName.substringAfterLast('.', "").lowercase(Locale.ENGLISH)

            val bytes = resolver.openInputStream(uri)?.use { stream ->
                readBytesWithLimit(stream, MAX_FILE_BYTES)
            } ?: return@withContext Result.failure(IllegalStateException("Could not open the selected file."))

            if (bytes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("The selected file is empty."))
            }

            val fileType = detectType(ext, mimeType, bytes)
            when (fileType) {
                UploadedFileType.JSON -> {
                    val raw = String(bytes, StandardCharsets.UTF_8)
                    val payload = jsonCodec.decodeBackup(raw)
                    val doc = payload?.resumes?.firstOrNull()
                    if (doc != null) {
                        val plain = LocalAtsAnalyser.buildResumePlainText(doc)
                        Result.success(
                            UploadedResumeData(
                                fileName = displayName,
                                fileType = fileType,
                                extractedText = plain,
                                wordCount = countWords(plain),
                                parsedDocument = doc
                            )
                        )
                    } else {
                        val cleaned = raw.replace(Regex("[{}\\[\\]\"]"), " ").normalizeWhitespace()
                        Result.success(
                            UploadedResumeData(
                                fileName = displayName,
                                fileType = UploadedFileType.TEXT,
                                extractedText = cleaned,
                                wordCount = countWords(cleaned),
                                extractionWarning = "Parsed as plain text because this file was not a ResumeCraft SG backup."
                            )
                        )
                    }
                }

                UploadedFileType.DOCX -> {
                    val text = parseDocxBytes(bytes)
                    if (text.isBlank()) {
                        Result.failure(IllegalStateException("No readable text was found inside this DOCX file. Please check that it is not password-protected or image-only."))
                    } else {
                        Result.success(
                            UploadedResumeData(
                                fileName = displayName,
                                fileType = fileType,
                                extractedText = text,
                                wordCount = countWords(text)
                            )
                        )
                    }
                }

                UploadedFileType.PDF -> {
                    val text = parsePdfBytes(bytes)
                    val wc = countWords(text)
                    val warning = if (wc < 25) {
                        "Limited selectable text could be read from this PDF. It may be scanned, image-based, or use custom font encoding. ATS parsers struggle with image-only PDFs — try exporting as selectable PDF, DOCX, or TXT."
                    } else {
                        null
                    }
                    Result.success(
                        UploadedResumeData(
                            fileName = displayName,
                            fileType = fileType,
                            extractedText = text.ifBlank { "[No selectable text extracted from PDF]" },
                            wordCount = wc,
                            extractionWarning = warning
                        )
                    )
                }

                UploadedFileType.TEXT -> {
                    val text = String(bytes, StandardCharsets.UTF_8).normalizeWhitespace()
                    if (text.isBlank()) {
                        Result.failure(IllegalStateException("This text file appears to be empty."))
                    } else {
                        Result.success(
                            UploadedResumeData(
                                fileName = displayName,
                                fileType = fileType,
                                extractedText = text,
                                wordCount = countWords(text)
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to read the selected resume file."))
        }
    }

    internal fun parseDocxBytes(bytes: ByteArray): String {
        val xmlBuilder = StringBuilder()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.equals("word/document.xml", ignoreCase = true) ||
                    entry.name.startsWith("word/header", ignoreCase = true)
                ) {
                    val content = zis.readBytes().toString(StandardCharsets.UTF_8)
                    xmlBuilder.append(content).append('\n')
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        val rawXml = xmlBuilder.toString()
        if (rawXml.isBlank()) return ""

        val withBreaks = rawXml
            .replace(Regex("</w:p>"), "\n")
            .replace(Regex("<w:tab\\s*/>"), " ")
            .replace(Regex("<w:br\\s*/>"), "\n")
            .replace(Regex("</w:tc>"), " | ")
            .replace(Regex("</w:tr>"), "\n")
            .replace(Regex("<[^>]+>"), "")

        return decodeXmlEntities(withBreaks).normalizeWhitespace()
    }

    internal fun parsePdfBytes(bytes: ByteArray): String {
        val latin = String(bytes, StandardCharsets.ISO_8859_1)
        val extractedChunks = mutableListOf<String>()

        // 1. Decompress FlateDecode content streams and extract text operators.
        var cursor = 0
        while (cursor < latin.length) {
            val streamStart = latin.indexOf("stream", cursor)
            if (streamStart == -1) break
            val headerWindowStart = (streamStart - 256).coerceAtLeast(0)
            val dictWindow = latin.substring(headerWindowStart, streamStart)
            var dataStart = streamStart + 6
            if (dataStart < latin.length && latin[dataStart] == '\r') dataStart++
            if (dataStart < latin.length && latin[dataStart] == '\n') dataStart++
            val streamEnd = latin.indexOf("endstream", dataStart)
            if (streamEnd == -1) break

            val rawSlice = bytes.copyOfRange(dataStart, streamEnd)
            val isFlate = dictWindow.contains("/FlateDecode")
            val decodedStream = if (isFlate) {
                tryInflate(rawSlice)?.let { String(it, StandardCharsets.ISO_8859_1) }
            } else {
                String(rawSlice, StandardCharsets.ISO_8859_1)
            }
            if (!decodedStream.isNullOrBlank() && (decodedStream.contains("Tj") || decodedStream.contains("TJ"))) {
                extractedChunks.add(extractPdfTextOperators(decodedStream))
            }
            cursor = streamEnd + 9
        }

        // 2. Fallback: scan top-level text operators directly if no streams matched.
        if (extractedChunks.isEmpty()) {
            extractedChunks.add(extractPdfTextOperators(latin))
        }

        val combined = extractedChunks
            .joinToString("\n")
            .normalizeWhitespace()

        return combined
    }

    private fun tryInflate(data: ByteArray): ByteArray? {
        return try {
            val trimmed = trimTrailingNewlines(data)
            InflaterInputStream(ByteArrayInputStream(trimmed)).use { it.readBytes() }
        } catch (_: Exception) {
            null
        }
    }

    private fun trimTrailingNewlines(data: ByteArray): ByteArray {
        var end = data.size
        while (end > 0 && (data[end - 1] == '\n'.code.toByte() || data[end - 1] == '\r'.code.toByte())) {
            end--
        }
        return if (end == data.size) data else data.copyOfRange(0, end)
    }

    private fun extractPdfTextOperators(content: String): String {
        val sb = StringBuilder()
        var i = 0
        val n = content.length

        while (i < n) {
            val c = content[i]
            when {
                c == '(' -> {
                    val (decoded, nextIndex) = readPdfLiteralString(content, i)
                    val tail = content.substring(nextIndex, (nextIndex + 12).coerceAtMost(n))
                    if (tail.contains("Tj") || tail.contains("'") || tail.contains("\"")) {
                        sb.append(decoded)
                        if (tail.contains("'")) sb.append('\n') else sb.append(' ')
                    } else if (nextIndex < n) {
                        sb.append(decoded)
                    }
                    i = nextIndex
                }
                c == '[' -> {
                    val closeBracket = findMatchingBracket(content, i)
                    if (closeBracket > i) {
                        val after = content.substring(closeBracket + 1, (closeBracket + 8).coerceAtMost(n))
                        if (after.trimStart().startsWith("TJ")) {
                            var j = i + 1
                            while (j < closeBracket) {
                                when (content[j]) {
                                    '(' -> {
                                        val (part, nj) = readPdfLiteralString(content, j)
                                        sb.append(part)
                                        j = nj
                                    }
                                    '-' -> {
                                        val numStart = j
                                        j++
                                        while (j < closeBracket && (content[j].isDigit() || content[j] == '.')) j++
                                        val kerning = content.substring(numStart, j).toDoubleOrNull() ?: 0.0
                                        if (kerning <= -140.0) sb.append(' ')
                                    }
                                    else -> j++
                                }
                            }
                            sb.append(' ')
                            i = closeBracket + 1
                            continue
                        }
                    }
                    i++
                }
                c == 'T' && i + 1 < n && (content[i + 1] == 'd' || content[i + 1] == 'D' || content[i + 1] == '*') -> {
                    sb.append('\n')
                    i += 2
                }
                c == 'E' && i + 1 < n && content[i + 1] == 'T' -> {
                    sb.append('\n')
                    i += 2
                }
                else -> i++
            }
        }
        return sb.toString()
    }

    private fun readPdfLiteralString(s: String, start: Int): Pair<String, Int> {
        val raw = ByteArrayOutputStream()
        var depth = 1
        var i = start + 1
        while (i < s.length && depth > 0) {
            val ch = s[i]
            when {
                ch == '\\' && i + 1 < s.length -> {
                    val next = s[i + 1]
                    when (next) {
                        'n' -> { raw.write('\n'.code); i += 2 }
                        'r' -> { raw.write('\r'.code); i += 2 }
                        't' -> { raw.write('\t'.code); i += 2 }
                        'b' -> { raw.write('\b'.code); i += 2 }
                        'f' -> { raw.write('\u000C'.code); i += 2 }
                        '(', ')', '\\' -> { raw.write(next.code); i += 2 }
                        in '0'..'7' -> {
                            var oct = next.toString()
                            var k = i + 2
                            while (k < s.length && oct.length < 3 && s[k] in '0'..'7') {
                                oct += s[k]
                                k++
                            }
                            raw.write(oct.toInt(8))
                            i = k
                        }
                        '\r', '\n' -> {
                            i += if (next == '\r' && i + 2 < s.length && s[i + 2] == '\n') 3 else 2
                        }
                        else -> { raw.write(next.code); i += 2 }
                    }
                }
                ch == '(' -> {
                    depth++
                    raw.write('('.code)
                    i++
                }
                ch == ')' -> {
                    depth--
                    if (depth > 0) raw.write(')'.code)
                    i++
                }
                else -> {
                    raw.write(ch.code and 0xFF)
                    i++
                }
            }
        }
        val outBytes = raw.toByteArray()
        val decoded = if (outBytes.size >= 2 && outBytes[0] == 0xFE.toByte() && outBytes[1] == 0xFF.toByte()) {
            String(outBytes, 2, outBytes.size - 2, StandardCharsets.UTF_16BE)
        } else {
            String(outBytes, StandardCharsets.ISO_8859_1)
        }
        return decoded.filter { it == '\n' || it == '\t' || it.code in 32..126 || it.code >= 160 } to i
    }

    private fun findMatchingBracket(s: String, start: Int): Int {
        var i = start + 1
        while (i < s.length) {
            when (s[i]) {
                '(' -> i = readPdfLiteralString(s, i).second
                ']' -> return i
                else -> i++
            }
        }
        return -1
    }

    private fun detectType(ext: String, mime: String, bytes: ByteArray): UploadedFileType {
        val startsWithPdf = bytes.size >= 4 &&
            bytes[0] == '%'.code.toByte() &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'D'.code.toByte() &&
            bytes[3] == 'F'.code.toByte()
        val startsWithZip = bytes.size >= 4 &&
            bytes[0] == 'P'.code.toByte() &&
            bytes[1] == 'K'.code.toByte()

        return when {
            ext == "pdf" || mime.contains("pdf") || startsWithPdf -> UploadedFileType.PDF
            ext == "docx" || mime.contains("wordprocessingml") || (startsWithZip && ext != "json") -> UploadedFileType.DOCX
            ext == "json" || mime.contains("json") -> UploadedFileType.JSON
            else -> UploadedFileType.TEXT
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readBytesWithLimit(stream: java.io.InputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("File is too large. Please select a resume under 10 MB.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun decodeXmlEntities(input: String): String = input
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")

    private fun String.normalizeWhitespace(): String = this
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .lines()
        .map { it.replace(Regex("[ \\t\\u00A0]+"), " ").trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n")

    internal fun countWords(text: String): Int =
        text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
}
