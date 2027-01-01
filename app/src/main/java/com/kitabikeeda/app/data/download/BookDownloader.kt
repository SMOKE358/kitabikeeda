package com.kitabikeeda.app.data.download

import android.content.Context
import com.kitabikeeda.app.data.remote.HttpClient
import com.kitabikeeda.app.model.BookFormat
import com.kitabikeeda.app.model.DownloadOption
import com.kitabikeeda.app.model.DownloadState
import com.kitabikeeda.app.model.DownloadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile

class BookDownloader(context: Context) {

    private val booksDir = File(context.filesDir, "books").apply { mkdirs() }

    private val _states = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val states: StateFlow<Map<String, DownloadState>> = _states.asStateFlow()

    suspend fun download(bookId: String, option: DownloadOption): Result<File> = withContext(Dispatchers.IO) {
        updateState(
            bookId,
            DownloadState(
                bookId = bookId,
                status = DownloadStatus.DOWNLOADING,
                progress = 0f,
                format = option.format,
            )
        )

        val safeName = safeFileName(bookId)
        val destFile = File(booksDir, "$safeName.${option.format.extension}")
        val tempFile = File(booksDir, "$safeName.${option.format.extension}.part")

        return@withContext runCatching {
            val request = Request.Builder()
                .url(option.url)
                .header("Accept", acceptHeaderFor(option.format))
                .get()
                .build()

            HttpClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Server returned HTTP ${response.code} for ${option.label}")
                }
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                val finalUrl = response.request.url.toString().lowercase()

                // Reject HTML/verification pages when expecting a binary ebook format
                if (option.format == BookFormat.EPUB || option.format == BookFormat.PDF) {
                    if (contentType.contains("text/html") ||
                        contentType.contains("application/xhtml") ||
                        finalUrl.contains("human-verifications")
                    ) {
                        throw IOException("This site returned a web page instead of a direct ${option.format.label} file. Try opening on the web or another source.")
                    }
                }

                val body = response.body ?: throw IOException("Empty download stream")
                val total = body.contentLength()
                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        var read: Int
                        var lastEmit = 0L
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 150 || (total > 0 && downloaded == total)) {
                                lastEmit = now
                                val progress = if (total > 0) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                updateState(
                                    bookId,
                                    DownloadState(
                                        bookId = bookId,
                                        status = DownloadStatus.DOWNLOADING,
                                        progress = progress,
                                        bytesDownloaded = downloaded,
                                        totalBytes = total,
                                        format = option.format,
                                    )
                                )
                            }
                        }
                    }
                }
            }

            if (tempFile.length() == 0L) {
                tempFile.delete()
                throw IOException("Downloaded file was empty")
            }

            if (!hasValidSignature(tempFile, option.format)) {
                tempFile.delete()
                throw IOException("Downloaded file is not a valid ${option.format.label}. Try Plain Text or Open on Web.")
            }

            if (destFile.exists()) destFile.delete()
            if (!tempFile.renameTo(destFile)) {
                tempFile.copyTo(destFile, overwrite = true)
                tempFile.delete()
            }

            updateState(
                bookId,
                DownloadState(
                    bookId = bookId,
                    status = DownloadStatus.COMPLETED,
                    progress = 1f,
                    bytesDownloaded = destFile.length(),
                    totalBytes = destFile.length(),
                    localPath = destFile.absolutePath,
                    format = option.format,
                )
            )
            destFile
        }.onFailure { error ->
            tempFile.delete()
            updateState(
                bookId,
                DownloadState(
                    bookId = bookId,
                    status = DownloadStatus.FAILED,
                    format = option.format,
                    error = error.message ?: "Download failed",
                )
            )
        }
    }

    fun isValidLocalFile(path: String?, format: BookFormat?): Boolean {
        if (path.isNullOrBlank() || format == null) return false
        val file = File(path)
        if (!file.exists() || file.length() == 0L) return false
        return hasValidSignature(file, format)
    }

    fun deleteFile(localPath: String?) {
        if (!localPath.isNullOrBlank()) {
            runCatching { File(localPath).delete() }
        }
    }

    fun storageUsedBytes(): Long =
        booksDir.listFiles()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L

    fun clearAllDownloads(): Int {
        val files = booksDir.listFiles() ?: return 0
        var count = 0
        for (file in files) {
            if (file.isFile && file.delete()) count++
        }
        return count
    }

    fun existingFormatPath(bookId: String): Pair<String, BookFormat>? {
        val safeName = safeFileName(bookId)
        for (fmt in listOf(BookFormat.EPUB, BookFormat.TXT, BookFormat.PDF, BookFormat.HTML)) {
            val f = File(booksDir, "$safeName.${fmt.extension}")
            if (f.exists() && f.length() > 0L) {
                if (hasValidSignature(f, fmt)) {
                    return f.absolutePath to fmt
                } else {
                    // Self-heal corrupt files saved previously
                    f.delete()
                }
            }
        }
        return null
    }

    private fun hasValidSignature(file: File, format: BookFormat): Boolean {
        if (file.length() < 4) return format == BookFormat.TXT && file.length() > 0
        return runCatching {
            val header = ByteArray(16)
            val read = RandomAccessFile(file, "r").use { raf ->
                raf.read(header)
            }
            if (read <= 0) return@runCatching false
            when (format) {
                BookFormat.EPUB -> read >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte() // "PK"
                BookFormat.PDF -> read >= 4 && String(header, 0, 4, Charsets.US_ASCII) == "%PDF"
                BookFormat.TXT -> {
                    val sample = String(header, 0, read, Charsets.UTF_8).trimStart().lowercase()
                    !sample.startsWith("<!doctype html") && !sample.startsWith("<html")
                }
                BookFormat.HTML -> true
            }
        }.getOrDefault(false)
    }

    private fun acceptHeaderFor(format: BookFormat): String = when (format) {
        BookFormat.EPUB -> "application/epub+zip, application/octet-stream, */*"
        BookFormat.TXT -> "text/plain, */*"
        BookFormat.PDF -> "application/pdf, application/octet-stream, */*"
        BookFormat.HTML -> "text/html, application/xhtml+xml, */*"
    }

    private fun safeFileName(bookId: String): String =
        bookId.replace(Regex("[^a-zA-Z0-9._-]"), "_")

    private fun updateState(bookId: String, state: DownloadState) {
        _states.update { it + (bookId to state) }
    }
}
