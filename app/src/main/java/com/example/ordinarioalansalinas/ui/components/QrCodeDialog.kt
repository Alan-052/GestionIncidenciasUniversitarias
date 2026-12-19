package com.example.ordinarioalansalinas.ui.components

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.Normalizer
import java.util.Locale

@Composable
fun QrCodeDialog(
    locationName: String,
    qrCode: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bitmap = remember(qrCode) { createQrBitmap(qrCode) }
    var isSaving by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Código QR") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(locationName, textAlign = TextAlign.Center)
                Text(
                    qrCode,
                    modifier = Modifier.padding(top = 4.dp),
                    textAlign = TextAlign.Center,
                )
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Código QR de $locationName",
                    modifier = Modifier.padding(top = 12.dp).size(260.dp),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSaving,
                onClick = {
                    if (isSaving) return@TextButton
                    isSaving = true
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                saveQrToGallery(context, locationName, bitmap)
                            }
                            Toast.makeText(context, "QR guardado en la galería", Toast.LENGTH_SHORT).show()
                        } catch (exception: CancellationException) {
                            throw exception
                        } catch (exception: Exception) {
                            Toast.makeText(
                                context,
                                "No se pudo guardar el QR: ${exception.message ?: "error desconocido"}",
                                Toast.LENGTH_LONG,
                            ).show()
                        } finally {
                            isSaving = false
                        }
                    }
                },
            ) {
                Text(if (isSaving) "Guardando…" else "Guardar en galería")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        },
    )
}

private fun createQrBitmap(content: String): Bitmap {
    val hints = mapOf(
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        EncodeHintType.MARGIN to 4,
        EncodeHintType.CHARACTER_SET to "UTF-8",
    )
    val matrix = MultiFormatWriter().encode(
        content,
        BarcodeFormat.QR_CODE,
        QR_IMAGE_SIZE,
        QR_IMAGE_SIZE,
        hints,
    )
    val pixels = IntArray(matrix.width * matrix.height) { index ->
        if (matrix[index % matrix.width, index / matrix.width]) BitmapColors.BLACK else BitmapColors.WHITE
    }
    return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}

private fun saveQrToGallery(context: Context, locationName: String, bitmap: Bitmap) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        throw IOException("Guardar sin permisos de almacenamiento requiere Android 10 o superior")
    }

    val safeName = Normalizer.normalize(locationName, Normalizer.Form.NFD)
        .replace("\\p{Mn}+".toRegex(), "")
        .lowercase(Locale.ROOT)
        .replace("[^a-z0-9]+".toRegex(), "_")
        .trim('_')
        .ifBlank { "ubicacion" }
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "OrdinarioQR_${safeName}_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/OrdinarioQR")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: throw IOException("No se pudo crear el archivo en la galería")

    try {
        val output = resolver.openOutputStream(uri)
            ?: throw IOException("No se pudo abrir el archivo de imagen")
        output.use {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) {
                throw IOException("No se pudo codificar la imagen PNG")
            }
        }
        val publishedValues = ContentValues().apply {
            put(MediaStore.Images.Media.IS_PENDING, 0)
        }
        if (resolver.update(uri, publishedValues, null, null) <= 0) {
            throw IOException("No se pudo publicar la imagen en la galería")
        }
    } catch (exception: Exception) {
        resolver.delete(uri, null, null)
        throw exception
    }
}

private object BitmapColors {
    const val BLACK: Int = -0x1000000
    const val WHITE: Int = -0x1
}

private const val QR_IMAGE_SIZE = 720
