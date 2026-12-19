package com.example.ordinarioalansalinas.ui.components

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import com.example.ordinarioalansalinas.core.media.Base64ImageConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun Base64ImageView(
    uri: Uri? = null,
    base64: String? = null,
    contentDescription: String? = null,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    if (uri != null) {
        SubcomposeAsyncImage(
            model = uri,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
            loading = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(modifier = Modifier.size(32.dp))
                }
            },
            error = {
                if (base64.isNullOrBlank()) {
                    ImagePlaceholder(
                        message = "No se pudo cargar la fotografía local",
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Base64ImageView(
                        base64 = base64,
                        contentDescription = contentDescription,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = contentScale,
                    )
                }
            },
            success = { SubcomposeAsyncImageContent() },
        )
        return
    }

    if (base64.isNullOrBlank()) {
        ImagePlaceholder(
            message = "Fotografía no disponible",
            modifier = modifier,
        )
        return
    }

    val imageState = produceState<Result<ImageBitmap>?>(initialValue = null, base64) {
        value = withContext(Dispatchers.IO) {
            try {
                Result.success(Base64ImageConverter.base64ToBitmap(base64).asImageBitmap())
            } catch (exception: Exception) {
                Result.failure(exception)
            }
        }
    }.value

    when {
        imageState == null -> Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(modifier = Modifier.size(32.dp))
        }
        imageState.isSuccess -> androidx.compose.foundation.Image(
            bitmap = imageState.getOrThrow(),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
        )
        else -> ImagePlaceholder(
            message = "No se pudo cargar la fotografía",
            modifier = modifier,
        )
    }
}

@Composable
private fun ImagePlaceholder(
    message: String,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
