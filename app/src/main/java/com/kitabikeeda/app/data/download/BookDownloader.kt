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

        val safeName = bookId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val destFile = File(booksDir, "$safeName.${option.format.extension}")
        val tempFile = File(booksDir, "$safeName.${option.format.extension}.part")

        return@withContext runCatching {
            val request = Request.Builder().url(option.url).get().build()
            HttpClient.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Download failed (HTTP ${response.code})")
                }
                val body = response.body ?: throw IOException("Empty download stream")
                val total = body.contentLength()
                var downloaded = 0L
                val buffer = ByteArray(8 * 1024)

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        var read: Int
                        var lastEmit = 0L
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 120 || (total > 0 && downloaded == total)) {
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
        val safeName = bookId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        for (fmt in listOf(BookFormat.EPUB, BookFormat.TXT, BookFormat.PDF, BookFormat.HTML)) {
            val f = File(booksDir, "$safeName.${fmt.extension}")
            if (f.exists() && f.length() > 0L) return f.absolutePath to fmt
        }
        return null
    }

    private fun updateState(bookId: String, state: DownloadState) {
        _states.update { it + (bookId to state) }
    }
}
