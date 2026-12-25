package com.example.domain

import android.content.Context
import com.example.data.local.ProjectFileEntity
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ExtractedProjectFile(
    val path: String,
    val content: String,
    val language: String,
    val sizeBytes: Long
)

data class ExtractionReport(
    val files: List<ExtractedProjectFile>,
    val skippedUnsupported: List<String>,
    val skippedTooLarge: List<String>
)

object ArchiveManager {
    private const val MAX_FILE_BYTES = 512L * 1024L // 512 KB per text source file in SQLite
    private const val MAX_TOTAL_BYTES = 12L * 1024L * 1024L // 12 MB per imported archive
    private const val MAX_FILES = 150

    fun sanitizeEntryPath(rawPath: String): String? {
        val normalized = rawPath.replace('\\', '/').trim().removePrefix("/")
        if (normalized.isEmpty()) return null
        if (normalized.contains("..") || normalized.contains(":") || normalized.contains('\u0000')) {
            return null // Prevent path traversal (Zip Slip)
        }
        val segments = normalized.split('/').filter { it.isNotEmpty() && it != "." }
        if (segments.isEmpty()) return null
        return segments.joinToString("/")
    }

    fun extractZip(inputStream: InputStream, stripSingleRootFolder: Boolean = true): ExtractionReport {
        val rawEntries = mutableListOf<ExtractedProjectFile>()
        val skippedUnsupported = mutableListOf<String>()
        val skippedTooLarge = mutableListOf<String>()
        var totalRead = 0L

        ZipInputStream(inputStream.buffered()).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null && rawEntries.size < MAX_FILES) {
                if (!entry.isDirectory) {
                    val safePath = sanitizeEntryPath(entry.name)
                    if (safePath == null) {
                        skippedUnsupported += entry.name
                    } else if (!ProjectAnalyzer.isSupportedFile(safePath) || isIgnoredPath(safePath)) {
                        if (!isIgnoredPath(safePath)) skippedUnsupported += safePath
                    } else {
                        val buffer = ByteArrayOutputStream()
                        val chunk = ByteArray(8192)
                        var bytesForFile = 0L
                        var overflow = false
                        while (true) {
                            val read = zis.read(chunk)
                            if (read <= 0) break
                            bytesForFile += read
                            totalRead += read
                            if (bytesForFile > MAX_FILE_BYTES || totalRead > MAX_TOTAL_BYTES) {
                                overflow = true
                                break
                            }
                            buffer.write(chunk, 0, read)
                        }
                        if (overflow) {
                            skippedTooLarge += safePath
                        } else {
                            val text = buffer.toString(Charsets.UTF_8.name())
                            if (!looksBinary(text)) {
                                rawEntries += ExtractedProjectFile(
                                    path = safePath,
                                    content = text,
                                    language = ProjectAnalyzer.detectFileLanguage(safePath),
                                    sizeBytes = bytesForFile
                                )
                            } else {
                                skippedUnsupported += safePath
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val finalFiles = if (stripSingleRootFolder && rawEntries.isNotEmpty()) {
            val firstSegments = rawEntries.map { it.path.substringBefore('/') }.toSet()
            if (firstSegments.size == 1 && rawEntries.all { it.path.contains('/') }) {
                val prefix = "${firstSegments.first()}/"
                rawEntries.map { it.copy(path = it.path.removePrefix(prefix)) }
            } else rawEntries
        } else rawEntries

        return ExtractionReport(finalFiles, skippedUnsupported.take(25), skippedTooLarge.take(25))
    }

    private fun isIgnoredPath(path: String): Boolean {
        val lower = path.lowercase()
        return lower.contains("/node_modules/") || lower.startsWith("node_modules/") ||
            lower.contains("/.git/") || lower.startsWith(".git/") ||
            lower.contains("/build/") || lower.startsWith("build/") ||
            lower.contains("/.gradle/") || lower.startsWith(".gradle/") ||
            lower.contains("__macosx/") || lower.endsWith(".ds_store")
    }

    private fun looksBinary(text: String): Boolean {
        val sample = text.take(512)
        return sample.count { it == '\u0000' } > 0
    }

    fun writeProjectZip(
        context: Context,
        fileName: String,
        files: List<ProjectFileEntity>,
        extraFiles: Map<String, String> = emptyMap()
    ): File {
        val safeName = fileName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
        val dir = File(context.filesDir, "artifacts").apply { mkdirs() }
        val outFile = File(dir, safeName)

        ZipOutputStream(outFile.outputStream().buffered()).use { zos ->
            val used = mutableSetOf<String>()
            files.forEach { file ->
                val clean = sanitizeEntryPath(file.path) ?: return@forEach
                if (used.add(clean)) {
                    zos.putNextEntry(ZipEntry(clean))
                    zos.write(file.content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
            extraFiles.forEach { (name, content) ->
                val clean = sanitizeEntryPath(name) ?: return@forEach
                if (used.add(clean)) {
                    zos.putNextEntry(ZipEntry(clean))
                    zos.write(content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
        }
        return outFile
    }

    fun writeTextArtifact(context: Context, fileName: String, content: String): File {
        val safeName = fileName.replace(Regex("""[^a-zA-Z0-9._-]"""), "_")
        val dir = File(context.filesDir, "artifacts").apply { mkdirs() }
        val outFile = File(dir, safeName)
        outFile.writeText(content, Charsets.UTF_8)
        return outFile
    }

    fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                md.update(buf, 0, read)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun buildInlineWebPreviewHtml(files: List<ProjectFileEntity>): String {
        val htmlFile = files.firstOrNull { it.path.equals("index.html", true) }
            ?: files.firstOrNull { it.path.endsWith(".html", true) || it.path.endsWith(".htm", true) }
            ?: return """
                <!DOCTYPE html>
                <html><body style="font-family:sans-serif;background:#090d16;color:#f1f5f9;padding:24px;">
                <h2>No HTML entry file found</h2>
                <p>Add an <code>index.html</code> file to preview this project live.</p>
                </body></html>
            """.trimIndent()

        var html = htmlFile.content
        val cssFiles = files.filter { it.path.endsWith(".css", true) }
        val jsFiles = files.filter {
            it.path.endsWith(".js", true) && !it.path.endsWith("config.js", true)
        }

        // Inline referenced or sibling CSS safely
        val combinedCss = StringBuilder()
        cssFiles.forEach { css ->
            val baseName = css.path.substringAfterLast('/')
            val linkRegex = Regex(
                """<link[^>]+href\s*=\s*["'](?:\./)?(?:[^"']*/)?${Regex.escape(baseName)}["'][^>]*>""",
                RegexOption.IGNORE_CASE
            )
            if (linkRegex.containsMatchIn(html)) {
                html = linkRegex.replace(html) { "<style>\n${css.content}\n</style>" }
            } else {
                combinedCss.append("\n/* ${css.path} */\n").append(css.content)
            }
        }
        if (combinedCss.isNotBlank()) {
            html = if (html.contains("</head>", true)) {
                html.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "<style>$combinedCss</style>\n</head>")
            } else {
                "<style>$combinedCss</style>\n$html"
            }
        }

        // Inline referenced or sibling JS safely
        val combinedJs = StringBuilder()
        jsFiles.forEach { js ->
            val baseName = js.path.substringAfterLast('/')
            val scriptRegex = Regex(
                """<script[^>]+src\s*=\s*["'](?:\./)?(?:[^"']*/)?${Regex.escape(baseName)}["'][^>]*>\s*</script>""",
                RegexOption.IGNORE_CASE
            )
            if (scriptRegex.containsMatchIn(html)) {
                html = scriptRegex.replace(html) { "<script>\n${js.content}\n</script>" }
            } else {
                combinedJs.append("\n/* ${js.path} */\n").append(js.content)
            }
        }
        if (combinedJs.isNotBlank()) {
            html = if (html.contains("</body>", true)) {
                html.replaceFirst(Regex("</body>", RegexOption.IGNORE_CASE), "<script>$combinedJs</script>\n</body>")
            } else {
                "$html\n<script>$combinedJs</script>"
            }
        }

        return html
    }

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${"%.1f".format(bytes / 1024.0)} KB"
        else -> "${"%.2f".format(bytes / (1024.0 * 1024.0))} MB"
    }

    fun clearTempExports(context: Context): Long {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) return 0L
        var freed = 0L
        dir.walkTopDown().forEach {
            if (it.isFile) {
                freed += it.length()
                it.delete()
            }
        }
        return freed
    }
}
