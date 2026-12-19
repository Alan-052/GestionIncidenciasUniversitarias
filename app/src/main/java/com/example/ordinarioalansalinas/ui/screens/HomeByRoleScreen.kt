package com.example.ordinarioalansalinas.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ordinarioalansalinas.domain.model.UserRole
import com.example.ordinarioalansalinas.ui.viewmodel.AuthViewModel
import com.example.ordinarioalansalinas.ui.viewmodel.IncidentListViewModel

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HomeByRoleScreen(
    authViewModel: AuthViewModel,
    incidentViewModel: IncidentListViewModel,
    onCreateIncident: () -> Unit,
    onOpenIncident: (String) -> Unit,
    onOpenCatalog: () -> Unit,
    onSynchronize: () -> Unit,
) {
    val auth by authViewModel.uiState.collectAsStateWithLifecycle()
    val incidents by incidentViewModel.uiState.collectAsStateWithLifecycle()
    val user = auth.activeUser
    var selectedTab by remember { mutableStateOf("Incidencias") }
    val navigationItems = buildList {
        add("Incidencias" to Icons.AutoMirrored.Rounded.Assignment)
        if (user?.role == UserRole.REPORTER) add("Reportar" to Icons.Rounded.AddCircle)
        if (user?.hasCatalogManagementAccess == true || user?.canManageUsers == true) {
            add("Catálogo" to Icons.Rounded.Category)
        }
        add("Perfil" to Icons.Rounded.Person)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Hola, ${user?.name ?: "Usuario"}") },
                actions = {
                    IconButton(
                        onClick = onSynchronize,
                        enabled = !auth.isLoading && !incidents.isLoading,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Sincronizar",
                        )
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                navigationItems.forEach { (label, icon) ->
                    NavigationBarItem(
                        selected = selectedTab == label,
                        onClick = {
                            when (label) {
                                "Reportar" -> onCreateIncident()
                                "Catálogo" -> onOpenCatalog()
                                else -> selectedTab = label
                            }
                        },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (selectedTab == "Perfil") {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Perfil", style = MaterialTheme.typography.titleLarge)
                            Text(user?.name.orEmpty())
                            Text(user?.email.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                            Text(user?.role?.toRoleLabel().orEmpty(), style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(
                                onClick = authViewModel::signOut,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Cerrar sesión") }
                        }
                    }
                }
            } else {
                item {
                    Text(
                        text = user?.role?.toRoleLabel().orEmpty(),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                incidents.errorMessage?.let { message ->
                    item { Text(message, color = MaterialTheme.colorScheme.error) }
                }
                incidents.infoMessage?.let { message ->
                    item { Text(message, color = MaterialTheme.colorScheme.primary) }
                }
                item {
                    Text("Incidencias (${incidents.incidents.size})", style = MaterialTheme.typography.titleLarge)
                }
                if (incidents.incidents.isEmpty()) {
                    item { Text("No hay incidencias disponibles sin conexión o para este perfil.") }
                } else {
                    items(incidents.incidents, key = { it.id }) { incident ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                incidentViewModel.selectIncident(incident.id)
                                onOpenIncident(incident.id)
                            },
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(incident.title, style = MaterialTheme.typography.titleMedium)
                                Text(incident.location.displayName, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${incident.categoryName} · ${incident.status.displayName}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun UserRole.toRoleLabel(): String = when (this) {
    UserRole.SUPERADMIN -> "Superadministrador"
    UserRole.COORDINATOR -> "Coordinador"
    UserRole.WORKER -> "Trabajador"
    UserRole.REPORTER -> "Reportante"
}
