package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.CodeFile
import com.example.model.CodeLanguage
import com.example.model.CodeProject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportedZipProject(
    val name: String,
    val language: CodeLanguage,
    val files: List<Triple<String, Boolean, String>>,
)

object ZipProjectManager {
    fun importProjectFromZipUri(context: Context, uri: Uri, fallbackName: String): Result<ImportedZipProject> {
        return runCatching {
            val entries = mutableListOf<Triple<String, Boolean, String>>()
            val seenDirs = mutableSetOf<String>()

            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val rawName = entry.name.replace('\\', '/').trimStart('/')
                        // Zip-slip guard: reject parent traversal or empty paths
                        val cleanParts = rawName.split('/').filter { it.isNotEmpty() && it != "." }
                        if (cleanParts.isNotEmpty() && cleanParts.none { it == ".." }) {
                            val normalized = cleanParts.joinToString("/")
                            if (entry.isDirectory) {
                                if (seenDirs.add(normalized)) {
                                    entries.add(Triple(normalized, true, ""))
                                }
                            } else {
                                // Ensure parent folders exist
                                var acc = ""
                                for (i in 0 until cleanParts.size - 1) {
                                    acc = if (acc.isEmpty()) cleanParts[i] else "$acc/${cleanParts[i]}"
                                    if (seenDirs.add(acc)) {
                                        entries.add(Triple(acc, true, ""))
                                    }
                                }
                                val buffer = ByteArrayOutputStream()
                                val chunk = ByteArray(4096)
                                var read: Int
                                var total = 0
                                while (zis.read(chunk).also { read = it } != -1) {
                                    total += read
                                    if (total <= 480_000) {
                                        buffer.write(chunk, 0, read)
                                    }
                                }
                                val text = buffer.toString(Charsets.UTF_8.name())
                                entries.add(Triple(normalized, false, text))
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: error("Unable to open selected ZIP archive")

            require(entries.any { !it.second }) { "ZIP archive contained no readable source files" }

            val detectedLang = when {
                entries.any { it.first.endsWith(".kt", true) } -> CodeLanguage.KOTLIN
                entries.any { it.first.endsWith(".java", true) } -> CodeLanguage.JAVA
                entries.any { it.first.endsWith(".html", true) } -> CodeLanguage.HTML
                entries.any { it.first.endsWith(".py", true) } -> CodeLanguage.PYTHON
                entries.any { it.first.endsWith(".cpp", true) || it.first.endsWith(".c", true) } -> CodeLanguage.CPP
                entries.any { it.first.endsWith(".js", true) } -> CodeLanguage.JAVASCRIPT
                entries.any { it.first.endsWith(".xml", true) } -> CodeLanguage.XML
                else -> CodeLanguage.KOTLIN
            }

            ImportedZipProject(
                name = fallbackName.removeSuffix(".zip").ifBlank { "ImportedProject" },
                language = detectedLang,
                files = entries,
            )
        }
    }

    fun exportProjectToZipUri(
        context: Context,
        uri: Uri,
        files: List<CodeFile>,
    ): Result<Int> = runCatching {
        val nonDir = files.filter { !it.directory }
        context.contentResolver.openOutputStream(uri)?.use { out ->
            ZipOutputStream(out).use { zos ->
                nonDir.forEach { file ->
                    zos.putNextEntry(ZipEntry(file.path))
                    zos.write(file.content.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
        } ?: error("Unable to write to destination ZIP URI")
        nonDir.size
    }

    fun createExportZipInCache(
        context: Context,
        project: CodeProject,
        files: List<CodeFile>,
        fileName: String,
    ): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, fileName)
        ZipOutputStream(outFile.outputStream()).use { zos ->
            files.filter { !it.directory }.forEach { file ->
                zos.putNextEntry(ZipEntry(file.path))
                zos.write(file.content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            // Add gradle.properties & settings.gradle.kts if missing so bundle is build-ready
            if (files.none { it.path == "settings.gradle.kts" }) {
                zos.putNextEntry(ZipEntry("settings.gradle.kts"))
                zos.write("rootProject.name = \"${project.name}\"\ninclude(\":app\")\n".toByteArray())
                zos.closeEntry()
            }
        }
        return outFile
    }

    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${file.name}"))
    }

    fun copyLocalFileToSafUri(context: Context, sourcePath: String, destUri: Uri): Result<Long> = runCatching {
        val src = File(sourcePath)
        require(src.exists()) { "Build output file not found" }
        context.contentResolver.openOutputStream(destUri)?.use { out ->
            src.inputStream().use { input -> input.copyTo(out) }
        } ?: error("Could not open destination file")
        src.length()
    }

    fun calculateCacheBytes(context: Context): Long {
        val exportDir = File(context.cacheDir, "exports")
        return exportDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    fun clearBuildCache(context: Context): Long {
        val exportDir = File(context.cacheDir, "exports")
        val freed = calculateCacheBytes(context)
        exportDir.deleteRecursively()
        return freed
    }
}
