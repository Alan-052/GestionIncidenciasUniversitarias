package com.example.ordinarioalansalinas.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ordinarioalansalinas.domain.model.UserRole
import com.example.ordinarioalansalinas.ui.screens.CatalogAdminScreen
import com.example.ordinarioalansalinas.ui.screens.CreateIncidentScreen
import com.example.ordinarioalansalinas.ui.screens.HomeByRoleScreen
import com.example.ordinarioalansalinas.ui.screens.IncidentDetailScreen
import com.example.ordinarioalansalinas.ui.screens.LocationSelectorScreen
import com.example.ordinarioalansalinas.ui.screens.LoginScreen
import com.example.ordinarioalansalinas.ui.viewmodel.AuthViewModel
import com.example.ordinarioalansalinas.ui.viewmodel.CatalogViewModel
import com.example.ordinarioalansalinas.ui.viewmodel.IncidentFormViewModel
import com.example.ordinarioalansalinas.ui.viewmodel.IncidentListViewModel

private object Routes {
    const val LOGIN = "login"
    const val HOME = "home"
    const val CREATE_INCIDENT = "create_incident"
    const val LOCATION = "location"
    const val CATALOG = "catalog"
    const val INCIDENT_DETAIL = "incident/{incidentId}"
    fun incidentDetail(incidentId: String): String = "incident/$incidentId"
}

@Composable
fun AppNav(
    authViewModel: AuthViewModel,
    catalogViewModel: CatalogViewModel,
    incidentFormViewModel: IncidentFormViewModel,
    incidentListViewModel: IncidentListViewModel,
) {
    val navController = rememberNavController()
    val auth by authViewModel.uiState.collectAsState()
    val activeUser = auth.activeUser

    LaunchedEffect(activeUser?.id) {
        if (activeUser != null) {
            navController.navigate(Routes.HOME) {
                popUpTo(navController.graph.id) { inclusive = false }
                launchSingleTop = true
            }
        } else if (navController.currentDestination?.route != Routes.LOGIN) {
            navController.navigate(Routes.LOGIN) {
                popUpTo(navController.graph.id) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (activeUser != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding(),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Text(
                    text = "${activeUser.name} · ${activeUser.email}",
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        NavHost(
            navController = navController,
            startDestination = Routes.LOGIN,
            modifier = Modifier.weight(1f),
        ) {
            composable(Routes.LOGIN) {
                LoginScreen(viewModel = authViewModel)
            }
            composable(Routes.HOME) {
                if (activeUser == null) {
                    LoginScreen(viewModel = authViewModel)
                } else {
                    HomeByRoleScreen(
                        authViewModel = authViewModel,
                        incidentViewModel = incidentListViewModel,
                        onCreateIncident = { navController.navigate(Routes.CREATE_INCIDENT) },
                        onOpenIncident = { id -> navController.navigate(Routes.incidentDetail(id)) },
                        onOpenCatalog = { navController.navigate(Routes.CATALOG) },
                        onSynchronize = {
                            authViewModel.synchronize()
                            incidentListViewModel.synchronize()
                            if (activeUser.hasCatalogManagementAccess) {
                                catalogViewModel.synchronize()
                            }
                        },
                    )
                }
            }
            composable(Routes.CREATE_INCIDENT) {
                if (activeUser?.role == UserRole.REPORTER) {
                    CreateIncidentScreen(
                        viewModel = incidentFormViewModel,
                        onSelectLocation = { navController.navigate(Routes.LOCATION) },
                        onBack = { navController.popBackStack() },
                        onIncidentSaved = {
                            navController.popBackStack(Routes.HOME, inclusive = false)
                        }
                    )
                } else {
                    LaunchedEffect(activeUser?.id) { navController.popBackStack() }
                }
            }
            composable(Routes.LOCATION) {
                if (activeUser != null) {
                    LocationSelectorScreen(
                        viewModel = incidentFormViewModel,
                        onBack = { navController.popBackStack() },
                    )
                } else {
                    LaunchedEffect(Unit) { navController.navigate(Routes.LOGIN) }
                }
            }
            composable(Routes.CATALOG) {
                if (activeUser?.hasCatalogManagementAccess == true || activeUser?.canManageUsers == true) {
                    CatalogAdminScreen(
                        catalogViewModel = catalogViewModel,
                        authViewModel = authViewModel,
                        onBack = { navController.popBackStack() },
                    )
                } else {
                    LaunchedEffect(activeUser?.id) { navController.popBackStack() }
                }
            }
            composable(
                route = Routes.INCIDENT_DETAIL,
                arguments = listOf(navArgument("incidentId") { type = NavType.StringType }),
            ) { entry ->
                val incidentId = entry.arguments?.getString("incidentId")
                if (activeUser != null && incidentId != null) {
                    IncidentDetailScreen(
                        incidentId = incidentId,
                        viewModel = incidentListViewModel,
                        onBack = { navController.popBackStack() },
                    )
                } else {
                    LaunchedEffect(activeUser?.id) { navController.popBackStack() }
                }
            }
        }
    }
}
