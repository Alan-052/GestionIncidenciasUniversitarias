package com.example.ordinarioalansalinas.core.media

import android.content.Context
import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.InputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

object Base64ImageConverter {
    data class CompressedImage(
        val base64: String,
        val jpegBytes: ByteArray,
        val width: Int,
        val height: Int,
    )

    /**
     * Encodes a bitmap as JPEG and limits the Base64 payload to keep Firestore documents small.
     * The input bitmap remains owned by the caller and is not recycled.
     */
    fun bitmapToBase64(
        bitmap: Bitmap,
        maxDimension: Int = DEFAULT_MAX_DIMENSION,
        maxBase64Bytes: Int = DEFAULT_MAX_BASE64_BYTES,
    ): String = compressBitmap(bitmap, maxDimension, maxBase64Bytes).base64

    fun compressBitmap(
        bitmap: Bitmap,
        maxDimension: Int = DEFAULT_MAX_DIMENSION,
        maxBase64Bytes: Int = DEFAULT_MAX_BASE64_BYTES,
    ): CompressedImage {
        require(maxDimension > 0) { "maxDimension must be positive" }
        require(maxBase64Bytes > 0) { "maxBase64Bytes must be positive" }
        require(!bitmap.isRecycled) { "Cannot compress a recycled bitmap" }

        val boundedBitmap = bitmap.fitWithin(maxDimension)
        try {
            return compressBoundedBitmap(boundedBitmap, maxBase64Bytes)
        } finally {
            if (boundedBitmap !== bitmap) boundedBitmap.recycle()
        }
    }

    @Throws(IOException::class)
    fun uriToBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = DEFAULT_MAX_DIMENSION,
        maxBase64Bytes: Int = DEFAULT_MAX_BASE64_BYTES,
    ): String = compressUri(context, uri, maxDimension, maxBase64Bytes).base64

    @Throws(IOException::class)
    fun compressUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = DEFAULT_MAX_DIMENSION,
        maxBase64Bytes: Int = DEFAULT_MAX_BASE64_BYTES,
    ): CompressedImage {
        require(maxDimension > 0) { "maxDimension must be positive" }
        require(maxBase64Bytes > 0) { "maxBase64Bytes must be positive" }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openInputStream(context.contentResolver, uri).use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw IOException("La fotografía seleccionada no es válida o no es compatible.")
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = openInputStream(context.contentResolver, uri).use { input ->
            BitmapFactory.decodeStream(input, null, options)
        } ?: throw IOException("No se pudo decodificar la fotografía seleccionada.")

        val oriented = try {
            val orientation = openInputStream(context.contentResolver, uri).use { ExifInterface(it).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            ) }
            decoded.applyExifOrientation(orientation)
        } catch (exception: Exception) {
            decoded.recycle()
            throw IOException("No se pudo leer la orientación de la fotografía.", exception)
        }

        if (oriented !== decoded) decoded.recycle()
        return try {
            compressBitmap(oriented, maxDimension, maxBase64Bytes)
        } finally {
            oriented.recycle()
        }
    }

    @Throws(IOException::class)
    fun copyUriToCache(context: Context, uri: Uri): File {
        val photoDirectory = File(context.cacheDir, PHOTO_CACHE_DIRECTORY)
        if ((!photoDirectory.exists() && !photoDirectory.mkdirs()) || !photoDirectory.isDirectory) {
            throw IOException("No se pudo preparar el caché para la fotografía.")
        }

        val destination = try {
            File.createTempFile(PHOTO_FILE_PREFIX, PHOTO_FILE_SUFFIX, photoDirectory)
        } catch (exception: IOException) {
            throw IOException("No se pudo preparar el archivo de la fotografía.", exception)
        }
        try {
            openInputStream(context.contentResolver, uri).use { input ->
                destination.outputStream().use { output -> input.copyTo(output) }
            }
            return destination
        } catch (exception: IOException) {
            destination.delete()
            throw exception
        } catch (exception: SecurityException) {
            destination.delete()
            throw IOException("No hay permiso para leer la fotografía seleccionada. Vuelve a elegirla.", exception)
        } catch (exception: IllegalStateException) {
            destination.delete()
            throw IOException("El proveedor de fotografías no está disponible. Vuelve a elegir la imagen.", exception)
        }
    }

    fun deleteCachedImage(context: Context, uri: Uri?) {
        if (uri == null || uri.authority != "${context.packageName}.fileprovider") return
        val segments = uri.pathSegments
        val photosIndex = segments.indexOf(PHOTO_CACHE_DIRECTORY)
        if (photosIndex < 0) return
        val fileName = segments.getOrNull(photosIndex + 1) ?: return
        val photoDirectory = File(context.cacheDir, PHOTO_CACHE_DIRECTORY).canonicalFile
        val cachedFile = File(photoDirectory, fileName).canonicalFile
        if (cachedFile.parentFile == photoDirectory && cachedFile.isFile) {
            cachedFile.delete()
        }
    }

    fun base64ToBitmap(base64: String): Bitmap {
        require(base64.isNotBlank()) { "Base64 image content must not be blank" }
        val bytes = try {
            Base64.decode(base64, Base64.DEFAULT)
        } catch (exception: IllegalArgumentException) {
            throw IllegalArgumentException("Invalid Base64 image content", exception)
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: throw IOException("Base64 content does not contain a decodable image")
    }

    fun base64ToImageBitmap(base64: String): ImageBitmap = base64ToBitmap(base64).asImageBitmap()

    private fun compressBoundedBitmap(
        bitmap: Bitmap,
        maxBase64Bytes: Int,
    ): CompressedImage {
        var current = bitmap
        var ownsCurrent = false
        try {
            var quality = INITIAL_JPEG_QUALITY
            while (true) {
                val output = ByteArrayOutputStream()
                if (!current.compress(Bitmap.CompressFormat.JPEG, quality, output)) {
                    throw IOException("Bitmap JPEG compression failed")
                }
                val jpeg = output.toByteArray()
                val encodedLength = encodedBase64Length(jpeg.size)
                if (encodedLength <= maxBase64Bytes) {
                    return CompressedImage(
                        base64 = Base64.encodeToString(jpeg, Base64.NO_WRAP),
                        jpegBytes = jpeg,
                        width = current.width,
                        height = current.height,
                    )
                }

                if (quality > MIN_JPEG_QUALITY) {
                    quality = max(MIN_JPEG_QUALITY, quality - JPEG_QUALITY_STEP)
                    continue
                }

                if (current.width == 1 && current.height == 1) {
                    throw IOException("Unable to compress image below the configured Base64 size limit")
                }
                val nextWidth = max(1, (current.width * RESIZE_FACTOR).roundToInt())
                val nextHeight = max(1, (current.height * RESIZE_FACTOR).roundToInt())
                val resized = Bitmap.createScaledBitmap(current, nextWidth, nextHeight, true)
                if (ownsCurrent) current.recycle()
                current = resized
                ownsCurrent = current !== bitmap
                quality = INITIAL_JPEG_QUALITY
            }
        } finally {
            if (ownsCurrent) current.recycle()
        }
    }

    private fun Bitmap.fitWithin(maxDimension: Int): Bitmap {
        val largestSide = max(width, height)
        if (largestSide <= maxDimension) return this
        val scale = maxDimension.toFloat() / largestSide
        return Bitmap.createScaledBitmap(
            this,
            max(1, (width * scale).roundToInt()),
            max(1, (height * scale).roundToInt()),
            true,
        )
    }

    private fun Bitmap.applyExifOrientation(orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return this
        }
        return Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var sampleSize = 1
        while (width / sampleSize > maxDimension * 2 ||
            height / sampleSize > maxDimension * 2
        ) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun openInputStream(resolver: ContentResolver, uri: Uri): InputStream =
        try {
            resolver.openInputStream(uri)
                ?: throw FileNotFoundException("No se pudo abrir la fotografía seleccionada. Vuelve a elegirla.")
        } catch (exception: SecurityException) {
            throw IOException("No hay permiso para acceder a la fotografía seleccionada. Vuelve a elegirla.", exception)
        } catch (exception: IllegalStateException) {
            throw IOException("El proveedor de fotografías no está disponible. Vuelve a elegir la imagen.", exception)
        } catch (exception: FileNotFoundException) {
            throw IOException("No se encontró la fotografía seleccionada. Vuelve a elegirla.", exception)
        }

    private fun encodedBase64Length(byteCount: Int): Int = ((byteCount + 2) / 3) * 4

    private const val PHOTO_CACHE_DIRECTORY = "photos"
    private const val PHOTO_FILE_PREFIX = "selected_"
    private const val PHOTO_FILE_SUFFIX = ".jpg"
    private const val DEFAULT_MAX_DIMENSION = 1280
    private const val DEFAULT_MAX_BASE64_BYTES = 512 * 1024
    private const val INITIAL_JPEG_QUALITY = 82
    private const val MIN_JPEG_QUALITY = 50
    private const val JPEG_QUALITY_STEP = 8
    private const val RESIZE_FACTOR = 0.8
}
