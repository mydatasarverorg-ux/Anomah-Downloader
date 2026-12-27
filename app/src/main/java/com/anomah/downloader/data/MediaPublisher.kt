package com.anomah.downloader.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

object MediaPublisher {

    const val SUBFOLDER_NAME = "AnomahDownloader"

    data class PublishedFile(
        val uri: Uri,
        val fileName: String,
        val sizeBytes: Long
    )

    fun publishToDownloads(
        context: Context,
        sourceFile: File,
        mimeType: String
    ): PublishedFile {
        val safeName = sanitizeFileName(sourceFile.name)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SUBFOLDER_NAME")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Could not create file entry in Downloads")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                } ?: throw IllegalStateException("Could not open output stream for Downloads")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                PublishedFile(uri = uri, fileName = safeName, sizeBytes = sourceFile.length())
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        } else {
            @Suppress("DEPRECATION")
            val downloadsDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                SUBFOLDER_NAME
            )
            if (!downloadsDir.exists()) downloadsDir.mkdirs()

            var target = File(downloadsDir, safeName)
            var counter = 1
            val base = safeName.substringBeforeLast('.')
            val ext = safeName.substringAfterLast('.', "")
            while (target.exists()) {
                val candidate = if (ext.isNotEmpty()) "${base}_($counter).$ext" else "${base}_($counter)"
                target = File(downloadsDir, candidate)
                counter++
            }
            sourceFile.inputStream().use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            }
            MediaScannerConnection.scanFile(
                context,
                arrayOf(target.absolutePath),
                arrayOf(mimeType),
                null
            )
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                target
            )
            PublishedFile(uri = uri, fileName = target.name, sizeBytes = target.length())
        }
    }

    fun deletePublishedFile(context: Context, uriString: String): Boolean {
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "content") {
                context.contentResolver.delete(uri, null, null) > 0
            } else {
                val file = File(uri.path ?: return false)
                file.delete()
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .trim()
        return if (cleaned.isEmpty()) "anomah_video_${System.currentTimeMillis()}.mp4" else cleaned
    }
}
