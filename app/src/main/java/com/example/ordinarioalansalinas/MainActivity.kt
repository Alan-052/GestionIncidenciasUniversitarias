package com.example.ordinarioalansalinas

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.ordinarioalansalinas.core.location.LocationHelper
import com.example.ordinarioalansalinas.core.network.NetworkMonitor
import com.example.ordinarioalansalinas.data.local.GuiDatabase
import com.example.ordinarioalansalinas.data.remote.AuthManager
import com.example.ordinarioalansalinas.data.remote.FirebaseDataSource
import com.example.ordinarioalansalinas.data.repository.AuthRepositoryImpl
import com.example.ordinarioalansalinas.data.repository.FacilityRepositoryImpl
import com.example.ordinarioalansalinas.data.repository.IncidentRepositoryImpl
import com.example.ordinarioalansalinas.domain.repository.AuthRepository
import com.example.ordinarioalansalinas.domain.repository.FacilityRepository
import com.example.ordinarioalansalinas.domain.repository.IncidentRepository
import com.example.ordinarioalansalinas.ui.navigation.AppNav
import com.example.ordinarioalansalinas.ui.theme.OrdinarioAlanSalinasTheme
import com.example.ordinarioalansalinas.ui.viewmodel.AuthViewModel
import com.example.ordinarioalansalinas.ui.viewmodel.CatalogViewModel
import com.example.ordinarioalansalinas.ui.viewmodel.IncidentFormViewModel
import com.example.ordinarioalansalinas.ui.viewmodel.IncidentListViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = GuiDatabase.getDatabase(applicationContext)
        val firebaseDataSource = FirebaseDataSource(applicationContext)
        val authRepository: AuthRepository = AuthRepositoryImpl(
            authManager = AuthManager(applicationContext),
            firebaseDataSource = firebaseDataSource,
            userDao = database.userDao(),
        )
        val facilityRepository: FacilityRepository = FacilityRepositoryImpl(
            facilityDao = database.facilityDao(),
            catalogMetaDao = database.catalogMetaDao(),
            firebaseDataSource = firebaseDataSource,
        )
        val incidentRepository: IncidentRepository = IncidentRepositoryImpl(
            context = applicationContext,
            incidentDao = database.incidentDao(),
            firebaseDataSource = firebaseDataSource,
        )
        val factory = AppViewModelFactory(
            authRepository = authRepository,
            facilityRepository = facilityRepository,
            incidentRepository = incidentRepository,
            locationHelper = LocationHelper(applicationContext),
        )
        val authViewModel = ViewModelProvider(this, factory)[AuthViewModel::class.java]
        val catalogViewModel = ViewModelProvider(this, factory)[CatalogViewModel::class.java]
        val incidentFormViewModel = ViewModelProvider(this, factory)[IncidentFormViewModel::class.java]
        val incidentListViewModel = ViewModelProvider(this, factory)[IncidentListViewModel::class.java]

        lifecycleScope.launch {
            combine(
                NetworkMonitor(applicationContext).observeInternet(),
                authViewModel.uiState.map { it.activeUser }.distinctUntilChanged(),
            ) { hasInternet, user -> hasInternet && user?.isActive == true }
                .distinctUntilChanged()
                .collect { shouldSynchronize ->
                    if (shouldSynchronize) {
                        try {
                            withContext(Dispatchers.IO) {
                                authRepository.synchronizePendingChanges()
                                facilityRepository.synchronizePendingChanges()
                                incidentRepository.synchronizePendingChanges()
                            }
                        } catch (exception: CancellationException) {
                            throw exception
                        } catch (exception: Exception) {
                            Log.e(TAG, "Automatic synchronization failed", exception)
                        }
                    }
                }
        }

        setContent {
            OrdinarioAlanSalinasTheme {
                AppNav(
                    authViewModel = authViewModel,
                    catalogViewModel = catalogViewModel,
                    incidentFormViewModel = incidentFormViewModel,
                    incidentListViewModel = incidentListViewModel,
                )
            }
        }
    }

    private companion object {
        const val TAG = "OrdinarioSync"
    }
}

private class AppViewModelFactory(
    private val authRepository: AuthRepository,
    private val facilityRepository: FacilityRepository,
    private val incidentRepository: IncidentRepository,
    private val locationHelper: LocationHelper,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val viewModel = when {
            modelClass.isAssignableFrom(AuthViewModel::class.java) ->
                AuthViewModel(authRepository)
            modelClass.isAssignableFrom(CatalogViewModel::class.java) ->
                CatalogViewModel(facilityRepository, authRepository, locationHelper)
            modelClass.isAssignableFrom(IncidentFormViewModel::class.java) ->
                IncidentFormViewModel(
                    authRepository = authRepository,
                    facilityRepository = facilityRepository,
                    incidentRepository = incidentRepository,
                    locationHelper = locationHelper,
                )
            modelClass.isAssignableFrom(IncidentListViewModel::class.java) ->
                IncidentListViewModel(authRepository, incidentRepository)
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
        return viewModel as T
    }
}
