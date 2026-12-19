package com.example.ordinarioalansalinas.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun QrScannerSheet(
    onQrCodeScanned: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var scannedCode by remember { mutableStateOf<String?>(null) }
    var scannerError by remember { mutableStateOf<String?>(null) }
    var isRequestingPermission by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        isRequestingPermission = false
        if (!granted) scannerError = "Se requiere permiso de cámara para escanear un QR"
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !isRequestingPermission) {
            isRequestingPermission = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    if (hasCameraPermission && scannedCode == null) {
        val cameraProviderFuture = remember(context) { ProcessCameraProvider.getInstance(context) }
        DisposableEffect(cameraProviderFuture, lifecycleOwner, hasCameraPermission) {
            val executor = Executors.newSingleThreadExecutor()
            val scannerOptions = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
            val barcodeScanner = BarcodeScanning.getClient(scannerOptions)
            val isProcessing = AtomicBoolean(false)
            var cameraProvider: ProcessCameraProvider? = null
            var previewUseCase: Preview? = null
            var analysisUseCase: ImageAnalysis? = null
            var disposed = false

            val listener = Runnable {
                if (disposed) return@Runnable
                try {
                    val provider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()
                        .also { analysis ->
                            analysis.setAnalyzer(executor) { imageProxy ->
                                val mediaImage = imageProxy.image
                                if (mediaImage == null || !isProcessing.compareAndSet(false, true)) {
                                    imageProxy.close()
                                    return@setAnalyzer
                                }
                                val inputImage = InputImage.fromMediaImage(
                                    mediaImage,
                                    imageProxy.imageInfo.rotationDegrees,
                                )
                                barcodeScanner.process(inputImage)
                                    .addOnSuccessListener(ContextCompat.getMainExecutor(context)) { barcodes ->
                                        val code = barcodes.firstNotNullOfOrNull { it.rawValue?.takeIf(String::isNotBlank) }
                                        if (code != null && !disposed && scannedCode == null) {
                                            scannedCode = code
                                            scannerError = null
                                        }
                                    }
                                    .addOnFailureListener(ContextCompat.getMainExecutor(context)) { exception ->
                                        if (!disposed) {
                                            scannerError = exception.message ?: "No se pudo analizar la imagen"
                                        }
                                    }
                                    .addOnCompleteListener {
                                        isProcessing.set(false)
                                        imageProxy.close()
                                    }
                            }
                        }
                    cameraProvider = provider
                    previewUseCase = preview
                    analysisUseCase = analysis

                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                } catch (exception: Exception) {
                    scannerError = exception.message ?: "No se pudo iniciar la cámara"
                }
            }

            cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))
            onDispose {
                disposed = true
                cameraProvider?.let { provider ->
                    previewUseCase?.let { provider.unbind(it) }
                    analysisUseCase?.let { provider.unbind(it) }
                }
                analysisUseCase?.clearAnalyzer()
                barcodeScanner.close()
                executor.shutdown()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Escanear código QR") },
        text = {
            Column(
                modifier = modifier,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when {
                    scannedCode != null -> {
                        Text("Código detectado. Confírmalo para buscarlo en el catálogo.")
                        Text(scannedCode.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Si el QR identifica un edificio, tendrás que complementar la selección con planta y espacio.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    hasCameraPermission -> {
                        AndroidView(
                            factory = { previewView },
                            modifier = Modifier.fillMaxWidth().height(300.dp),
                        )
                        Text("Enfoca el código QR dentro del encuadre.")
                    }
                    isRequestingPermission -> {
                        CircularProgressIndicator()
                        Text("Solicitando permiso de cámara…")
                    }
                    else -> {
                        Text(scannerError ?: "No se concedió permiso de cámara.")
                        TextButton(
                            onClick = {
                                scannerError = null
                                isRequestingPermission = true
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                        ) {
                            Text("Solicitar permiso")
                        }
                    }
                }
                if (scannerError != null && hasCameraPermission) {
                    Text(scannerError.orEmpty(), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            if (scannedCode != null) {
                Button(onClick = { onQrCodeScanned(scannedCode.orEmpty()) }) {
                    Text("Buscar código")
                }
            } else {
                TextButton(onClick = onDismiss) { Text("Cerrar") }
            }
        },
        dismissButton = {
            if (scannedCode != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { scannedCode = null }) { Text("Reintentar") }
                    TextButton(onClick = onDismiss) { Text("Cancelar") }
                }
            }
        },
    )
}
