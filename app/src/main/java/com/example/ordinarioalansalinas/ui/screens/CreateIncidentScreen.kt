package com.example.ordinarioalansalinas.ui.screens

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ordinarioalansalinas.core.media.LocalVideoEvidence
import com.example.ordinarioalansalinas.ui.components.Base64ImageView
import com.example.ordinarioalansalinas.ui.components.displayLabelWithCoordinates
import com.example.ordinarioalansalinas.core.media.Base64ImageConverter
import com.example.ordinarioalansalinas.ui.viewmodel.IncidentFormViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CreateIncidentScreen(
    viewModel: IncidentFormViewModel,
    onSelectLocation: () -> Unit,
    onBack: () -> Unit,
    onIncidentSaved: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingVideoCaptureUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var lastPhotoUri by remember { mutableStateOf(state.photoUri) }
    var photoError by remember { mutableStateOf<String?>(null) }
    var videoError by remember { mutableStateOf<String?>(null) }
    var isPhotoProcessing by remember { mutableStateOf(false) }
    var isVideoProcessing by remember { mutableStateOf(false) }
    var currentStep by rememberSaveable { mutableIntStateOf(0) }
    var stepError by rememberSaveable { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(state.photoUri) {
        if (state.photoUri != null) {
            lastPhotoUri = state.photoUri
        } else if (lastPhotoUri != null) {
            Base64ImageConverter.deleteCachedImage(context, lastPhotoUri)
            lastPhotoUri = null
        }
    }
    LaunchedEffect(state.createdIncidentId) {
        if (state.createdIncidentId != null) {
            Base64ImageConverter.deleteCachedImage(context, state.photoUri)
            Base64ImageConverter.deleteCachedImage(context, pendingCameraUri)
            LocalVideoEvidence.deleteOwnedVideo(context, pendingVideoCaptureUri)
            pendingCameraUri = null
            pendingVideoCaptureUri = null
            viewModel.resetAfterSuccessfulSubmission()
            onIncidentSaved()
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            isPhotoProcessing = true
            photoError = null
            coroutineScope.launch {
                var copiedFile: File? = null
                try {
                    copiedFile = withContext(Dispatchers.IO) {
                        val file = Base64ImageConverter.copyUriToCache(context, uri)
                        try {
                            currentCoroutineContext().ensureActive()
                            file
                        } catch (exception: CancellationException) {
                            file.delete()
                            throw exception
                        }
                    }
                    val cachedUri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        copiedFile,
                    )
                    Base64ImageConverter.deleteCachedImage(context, state.photoUri)
                    viewModel.onPhotoSelected(cachedUri)
                } catch (exception: CancellationException) {
                    copiedFile?.delete()
                    throw exception
                } catch (exception: Exception) {
                    copiedFile?.delete()
                    photoError = exception.message ?: "No se pudo procesar la fotografía. Vuelve a elegirla."
                } finally {
                    isPhotoProcessing = false
                }
            }
        }
    }

    val cameraCapture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val capturedUri = pendingCameraUri
        pendingCameraUri = null
        if (success && capturedUri != null) {
            Base64ImageConverter.deleteCachedImage(context, state.photoUri)
            photoError = null
            viewModel.onPhotoSelected(capturedUri)
        } else {
            Base64ImageConverter.deleteCachedImage(context, capturedUri)
        }
    }
    val launchCamera = remember(context) {
        {
            var photoFile: File? = null
            try {
                val photoDirectory = File(context.cacheDir, "photos")
                if ((!photoDirectory.exists() && !photoDirectory.mkdirs()) || !photoDirectory.isDirectory) {
                    throw IOException("No se pudo preparar el caché para la fotografía.")
                }
                photoFile = File.createTempFile("camera_", ".jpg", photoDirectory)
                val photoUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    photoFile,
                )
                pendingCameraUri = photoUri
                photoError = null
                cameraCapture.launch(photoUri)
            } catch (exception: SecurityException) {
                photoFile?.delete()
                pendingCameraUri = null
                photoError = "No se pudo acceder a la cámara. Revisa el permiso e inténtalo de nuevo."
            } catch (exception: IOException) {
                photoFile?.delete()
                photoError = exception.message ?: "No se pudo preparar la fotografía."
            } catch (exception: IllegalArgumentException) {
                photoFile?.delete()
                photoError = "No se pudo preparar el archivo de la fotografía."
            } catch (exception: ActivityNotFoundException) {
                photoFile?.delete()
                pendingCameraUri = null
                photoError = "No hay una aplicación de cámara disponible en este dispositivo."
            }
        }
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (
            granted &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            launchCamera()
        } else if (granted) {
            photoError = "No se pudo confirmar el permiso de cámara. Vuelve a intentarlo."
        } else {
            photoError = "Se requiere permiso de cámara para tomar una fotografía. Puedes continuar sin foto."
        }
    }
    fun processVideo(sourceUri: Uri, temporaryCaptureUri: Uri? = null) {
        if (isVideoProcessing) {
            LocalVideoEvidence.deleteOwnedVideo(context, temporaryCaptureUri)
            return
        }
        isVideoProcessing = true
        videoError = null
        coroutineScope.launch {
            var copiedFile: File? = null
            try {
                val durationMillis = withContext(Dispatchers.IO) {
                    LocalVideoEvidence.durationMillis(context, sourceUri)
                }
                if (durationMillis !in MIN_VIDEO_DURATION_MILLIS..MAX_VIDEO_DURATION_MILLIS) {
                    videoError = "El video debe durar entre 5 y 15 segundos."
                    return@launch
                }
                copiedFile = withContext(Dispatchers.IO) {
                    val file = LocalVideoEvidence.copyToAppFiles(context, sourceUri)
                    try {
                        currentCoroutineContext().ensureActive()
                        file
                    } catch (exception: CancellationException) {
                        file.delete()
                        throw exception
                    }
                }
                val storedUri = LocalVideoEvidence.contentUri(context, copiedFile)
                LocalVideoEvidence.deleteOwnedVideo(context, state.videoUri)
                viewModel.onVideoSelected(storedUri, ((durationMillis + 500L) / 1_000L).toInt())
            } catch (exception: CancellationException) {
                copiedFile?.delete()
                throw exception
            } catch (exception: Exception) {
                copiedFile?.delete()
                videoError = exception.message ?: "No se pudo procesar el video seleccionado."
            } finally {
                LocalVideoEvidence.deleteOwnedVideo(context, temporaryCaptureUri)
                isVideoProcessing = false
            }
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(::processVideo)
    }
    val videoCapture = rememberLauncherForActivityResult(ActivityResultContracts.CaptureVideo()) { success ->
        val capturedUri = pendingVideoCaptureUri
        pendingVideoCaptureUri = null
        if (success && capturedUri != null) {
            processVideo(capturedUri, capturedUri)
        } else {
            LocalVideoEvidence.deleteOwnedVideo(context, capturedUri)
        }
    }
    val launchVideoCapture = remember(context) {
        {
            var videoFile: File? = null
            try {
                videoFile = LocalVideoEvidence.createCaptureFile(context)
                val videoUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    videoFile,
                )
                pendingVideoCaptureUri = videoUri
                videoCapture.launch(videoUri)
            } catch (exception: SecurityException) {
                videoFile?.delete()
                pendingVideoCaptureUri = null
                videoError = "No se pudo acceder a la cámara. Revisa el permiso e inténtalo de nuevo."
            } catch (exception: ActivityNotFoundException) {
                videoFile?.delete()
                pendingVideoCaptureUri = null
                videoError = "No hay una aplicación de cámara disponible para grabar video."
            } catch (exception: Exception) {
                videoFile?.delete()
                pendingVideoCaptureUri = null
                videoError = exception.message ?: "No se pudo iniciar la grabación de video."
            }
        }
    }
    val videoCameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (
            granted &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            launchVideoCapture()
        } else if (granted) {
            videoError = "No se pudo confirmar el permiso de cámara. Vuelve a intentarlo."
        } else {
            videoError = "Se requiere permiso de cámara para grabar un video."
        }
    }
    val cancelForm = {
        Base64ImageConverter.deleteCachedImage(context, state.photoUri)
        Base64ImageConverter.deleteCachedImage(context, pendingCameraUri)
        LocalVideoEvidence.deleteOwnedVideo(context, state.videoUri)
        LocalVideoEvidence.deleteOwnedVideo(context, pendingVideoCaptureUri)
        pendingCameraUri = null
        pendingVideoCaptureUri = null
        viewModel.onPhotoSelected(null)
        viewModel.onVideoSelected(null, null)
        onBack()
    }

    val goBack = {
        if (currentStep > 0) {
            currentStep -= 1
            stepError = null
        } else {
            cancelForm()
        }
    }
    BackHandler(onBack = goBack)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nueva incidencia") },
                navigationIcon = {
                    androidx.compose.material3.TextButton(
                        onClick = goBack,
                    ) { Text("Volver") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val stepTitles = listOf("Ubicación", "Categoría y detalles", "Foto y video", "Revisión")
            Text(
                "Paso ${currentStep + 1} de ${stepTitles.size}: ${stepTitles[currentStep]}",
                style = MaterialTheme.typography.titleMedium,
            )
            LinearProgressIndicator(
                progress = { (currentStep + 1) / stepTitles.size.toFloat() },
                modifier = Modifier.fillMaxWidth(),
            )

            when (currentStep) {
                0 -> {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Ubicación", style = MaterialTheme.typography.titleMedium)
                            Text(state.selectedLocation?.displayLabelWithCoordinates() ?: "Aún no seleccionada")
                            Text(if (state.isLocationConfirmed) "Ubicación confirmada" else "Confirma la ubicación para continuar")
                            OutlinedButton(onClick = onSelectLocation) { Text("Seleccionar ubicación") }
                        }
                    }
                }
                1 -> {
                    OutlinedTextField(
                        value = state.title,
                        onValueChange = viewModel::onTitleChanged,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Título") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = state.description,
                        onValueChange = viewModel::onDescriptionChanged,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Descripción") },
                        minLines = 3,
                    )
                    Text("Categoría", style = MaterialTheme.typography.titleMedium)
                    state.categories.forEach { category ->
                        androidx.compose.material3.FilterChip(
                            selected = state.selectedCategoryId == category.id,
                            onClick = { viewModel.onCategorySelected(category.id) },
                            label = { Text(category.name) },
                        )
                    }
                }
                2 -> {
                    Text("Fotografía de evidencia (obligatoria)", style = MaterialTheme.typography.titleMedium)
                    state.photoUri?.let { uri ->
                        Base64ImageView(
                            uri = uri,
                            contentDescription = "Fotografía de la incidencia",
                            modifier = Modifier.fillMaxWidth().height(220.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                galleryPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isPhotoProcessing,
                        ) { Text("Galería") }
                        OutlinedButton(
                            onClick = {
                                if (ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA,
                                    ) == PackageManager.PERMISSION_GRANTED
                                ) {
                                    launchCamera()
                                } else {
                                    try {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    } catch (exception: SecurityException) {
                                        photoError = "No se pudo solicitar el permiso de cámara. Inténtalo de nuevo."
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isPhotoProcessing,
                        ) {
                            Text("Tomar foto")
                        }
                        if (isPhotoProcessing) CircularProgressIndicator()
                        photoError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        if (state.photoUri != null) {
                            androidx.compose.material3.TextButton(
                                onClick = {
                                    Base64ImageConverter.deleteCachedImage(context, state.photoUri)
                                    lastPhotoUri = null
                                    photoError = null
                                    viewModel.onPhotoSelected(null)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Quitar foto")
                            }
                        }
                    }

                    Text("Video de evidencia (5 a 15 segundos)", style = MaterialTheme.typography.titleMedium)
                    if (state.videoUri != null) {
                        Text("Video adjunto · ${state.videoDurationSec ?: "?"} s")
                        OutlinedButton(
                            onClick = {
                                LocalVideoEvidence.deleteOwnedVideo(context, state.videoUri)
                                viewModel.onVideoSelected(null, null)
                                videoError = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isVideoProcessing,
                        ) {
                            Text("Quitar video")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            videoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isVideoProcessing,
                    ) {
                        Text(if (state.videoUri == null) "Seleccionar video" else "Cambiar video desde galería")
                    }
                    OutlinedButton(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA,
                                ) == PackageManager.PERMISSION_GRANTED
                            ) {
                                launchVideoCapture()
                            } else {
                                try {
                                    videoCameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                } catch (exception: SecurityException) {
                                    videoError = "No se pudo solicitar el permiso de cámara. Inténtalo de nuevo."
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isVideoProcessing,
                    ) {
                        Text(if (state.videoUri == null) "Grabar video" else "Grabar otro video")
                    }
                    if (isVideoProcessing) CircularProgressIndicator()
                    videoError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
                else -> {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(state.title, style = MaterialTheme.typography.titleLarge)
                            Text(state.description.ifBlank { "Sin descripción adicional" })
                            Text("Categoría: ${state.categories.firstOrNull { it.id == state.selectedCategoryId }?.name ?: "Sin seleccionar"}")
                            Text("Ubicación: ${state.selectedLocation?.displayLabelWithCoordinates() ?: "Sin seleccionar"}")
                            Text("Foto: ${if (state.photoUri == null) "No adjunta" else "Adjunta en Base64"}")
                            Text("Video: ${state.videoDurationSec?.let { "Adjunto · $it s" } ?: "No adjunto"}")
                            state.photoUri?.let { uri ->
                                Base64ImageView(
                                    uri = uri,
                                    contentDescription = "Vista previa de fotografía",
                                    modifier = Modifier.fillMaxWidth().height(200.dp),
                                )
                            }
                        }
                    }
                }
            }

            stepError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            state.errorMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            state.infoMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = goBack,
                    modifier = Modifier.weight(1f),
                    enabled = !state.isLoading && !isPhotoProcessing && !isVideoProcessing,
                ) {
                    Text(if (currentStep == 0) "Cancelar" else "Anterior")
                }
                Button(
                    onClick = {
                        val validationError = when (currentStep) {
                            0 -> if (state.selectedLocation == null || !state.isLocationConfirmed) {
                                "Selecciona y confirma una ubicación para continuar."
                            } else {
                                null
                            }
                            1 -> when {
                                state.title.isBlank() -> "El título es obligatorio."
                                state.categories.none { it.id == state.selectedCategoryId } ->
                                    "Selecciona una categoría para continuar."
                                else -> null
                            }
                            2 -> if (state.photoUri == null) {
                                "Adjunta una fotografía de evidencia para continuar. El video es opcional."
                            } else {
                                null
                            }
                            3 -> if (state.photoUri == null) {
                                "Adjunta una fotografía de evidencia antes de guardar. El video es opcional."
                            } else {
                                null
                            }
                            else -> null
                        }
                        stepError = validationError
                        if (validationError == null) {
                            if (currentStep == 3) viewModel.submitIncident() else currentStep += 1
                        }
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !state.isLoading && !isPhotoProcessing && !isVideoProcessing,
                ) {
                    Text(
                        when {
                            state.isLoading -> "Guardando…"
                            currentStep == 3 -> "Guardar incidencia"
                            else -> "Continuar"
                        },
                    )
                }
            }
        }

    }
}

private const val MIN_VIDEO_DURATION_MILLIS = 5_000L
private const val MAX_VIDEO_DURATION_MILLIS = 15_000L
