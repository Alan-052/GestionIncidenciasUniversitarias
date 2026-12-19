package com.example.ordinarioalansalinas.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ordinarioalansalinas.ui.viewmodel.AuthViewModel

@Composable
fun LoginScreen(
    viewModel: AuthViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var isRegistration by remember { mutableStateOf(false) }
    var missingPermissions by remember {
        mutableStateOf(REQUIRED_PERMISSIONS.filterNot { context.hasPermission(it) })
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        missingPermissions = REQUIRED_PERMISSIONS.filterNot { permission ->
            results[permission] == true || context.hasPermission(permission)
        }
    }

    LaunchedEffect(Unit) {
        val pending = REQUIRED_PERMISSIONS.filterNot { context.hasPermission(it) }
        missingPermissions = pending
        if (pending.isNotEmpty()) {
            permissionLauncher.launch(pending.toTypedArray())
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Ordinario",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "Reportes y seguimiento de incidencias del campus",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            ElevatedCard(
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (state.activeUser != null) {
                        Text(
                            text = "Sesión activa: ${state.activeUser?.name.orEmpty()}",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Button(
                            onClick = viewModel::signOut,
                            enabled = !state.isLoading,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Cerrar sesión")
                        }
                    } else {
                        Text(
                            text = if (isRegistration) "Crear cuenta de reportante" else "Iniciar sesión",
                            style = MaterialTheme.typography.titleLarge,
                        )

                        if (isRegistration) {
                            OutlinedTextField(
                                value = state.name,
                                onValueChange = viewModel::onNameChanged,
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Nombre") },
                                singleLine = true,
                            )
                        }
                        OutlinedTextField(
                            value = state.email,
                            onValueChange = viewModel::onEmailChanged,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Correo electrónico") },
                            supportingText = if (isRegistration) {
                                { Text("Usa una dirección institucional @uamex.mx") }
                            } else {
                                null
                            },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = state.password,
                            onValueChange = viewModel::onPasswordChanged,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Contraseña") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                        )
                        Button(
                            onClick = { if (isRegistration) viewModel.register() else viewModel.signIn() },
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            if (state.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Text(if (isRegistration) "Crear cuenta reportante" else "Iniciar sesión")
                            }
                        }
                        TextButton(
                            onClick = { isRegistration = !isRegistration },
                            enabled = !state.isLoading,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text(if (isRegistration) "Ya tengo cuenta" else "Crear cuenta de reportante")
                        }
                    }

                    state.errorMessage?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    state.infoMessage?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            if (missingPermissions.isNotEmpty()) {
                TextButton(
                    onClick = {
                        val pending = REQUIRED_PERMISSIONS.filterNot { context.hasPermission(it) }
                        missingPermissions = pending
                        if (pending.isNotEmpty()) {
                            permissionLauncher.launch(pending.toTypedArray())
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Algunas funciones requieren permisos · Volver a solicitar")
                }
            }

            Text(
                text = "Las cuentas de demostración deben estar habilitadas en Firebase Authentication.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private val REQUIRED_PERMISSIONS = arrayOf(
    Manifest.permission.CAMERA,
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

private fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED