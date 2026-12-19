package com.example.ordinarioalansalinas.core.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

object LocalVideoEvidence {
    fun durationMillis(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?: throw IOException("No se pudo leer la duración del video.")
        } catch (exception: IllegalArgumentException) {
            throw IOException("El video seleccionado no es válido o no es compatible.", exception)
        } finally {
            retriever.release()
        }
    }

    @Throws(IOException::class)
    fun copyToAppFiles(context: Context, uri: Uri): File {
        val directory = File(context.filesDir, EVIDENCE_VIDEO_DIRECTORY)
        if ((!directory.exists() && !directory.mkdirs()) || !directory.isDirectory) {
            throw IOException("No se pudo preparar el almacenamiento local para el video.")
        }
        val destination = File.createTempFile(EVIDENCE_FILE_PREFIX, VIDEO_FILE_SUFFIX, directory)
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw FileNotFoundException("No se pudo abrir el video seleccionado.")
            input.use { source ->
                destination.outputStream().use { output -> source.copyTo(output) }
            }
            return destination
        } catch (exception: Exception) {
            destination.delete()
            if (exception is CancellationException) throw exception
            if (exception is IOException) throw exception
            throw IOException("No se pudo copiar el video al almacenamiento local.", exception)
        }
    }

    fun contentUri(context: Context, file: File): Uri =
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )

    fun deleteOwnedVideo(context: Context, uri: Uri?) {
        if (uri == null || uri.authority != "${context.packageName}.fileprovider") return
        val pathSegments = uri.pathSegments
        val rootName = pathSegments.firstOrNull() ?: return
        if (pathSegments.size != 2) return
        val fileName = pathSegments.lastOrNull() ?: return
        val parentDirectory = when (rootName) {
            CAPTURE_FILE_PROVIDER_ROOT -> File(context.cacheDir, CAPTURE_VIDEO_DIRECTORY)
            EVIDENCE_FILE_PROVIDER_ROOT -> File(context.filesDir, EVIDENCE_VIDEO_DIRECTORY)
            else -> return
        }.canonicalFile
        val file = File(parentDirectory, fileName).canonicalFile
        if (file.parentFile == parentDirectory && file.isFile) file.delete()
    }

    fun exists(context: Context, uri: Uri): Boolean {
        if (uri.scheme != "content" || uri.authority != "${context.packageName}.fileprovider") return false
        val pathSegments = uri.pathSegments
        val rootName = pathSegments.firstOrNull() ?: return false
        if (pathSegments.size != 2) return false
        val fileName = pathSegments.lastOrNull() ?: return false
        val parentDirectory = when (rootName) {
            EVIDENCE_FILE_PROVIDER_ROOT -> File(context.filesDir, EVIDENCE_VIDEO_DIRECTORY)
            CAPTURE_FILE_PROVIDER_ROOT -> File(context.cacheDir, CAPTURE_VIDEO_DIRECTORY)
            else -> return false
        }.canonicalFile
        val file = File(parentDirectory, fileName).canonicalFile
        return file.parentFile == parentDirectory && file.isFile
    }

    fun createCaptureFile(context: Context): File {
        val directory = File(context.cacheDir, CAPTURE_VIDEO_DIRECTORY)
        if ((!directory.exists() && !directory.mkdirs()) || !directory.isDirectory) {
            throw IOException("No se pudo preparar el caché para grabar el video.")
        }
        return File.createTempFile(CAPTURE_FILE_PREFIX, VIDEO_FILE_SUFFIX, directory)
    }

    private const val CAPTURE_VIDEO_DIRECTORY = "video_captures"
    private const val EVIDENCE_VIDEO_DIRECTORY = "videos"
    private const val CAPTURE_FILE_PROVIDER_ROOT = "incident_video_captures"
    private const val EVIDENCE_FILE_PROVIDER_ROOT = "incident_videos"
    private const val CAPTURE_FILE_PREFIX = "capture_"
    private const val EVIDENCE_FILE_PREFIX = "evidence_"
    private const val VIDEO_FILE_SUFFIX = ".mp4"
}
