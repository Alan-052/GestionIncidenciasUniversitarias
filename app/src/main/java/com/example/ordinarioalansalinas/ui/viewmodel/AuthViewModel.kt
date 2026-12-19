package com.example.ordinarioalansalinas.ui.viewmodel

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ordinarioalansalinas.domain.model.User
import com.example.ordinarioalansalinas.domain.model.UserRole
import com.example.ordinarioalansalinas.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val activeUser: User? = null,
    val users: List<User> = emptyList(),
    val email: String = "",
    val password: String = "",
    val name: String = "",
    val selectedRole: UserRole = UserRole.REPORTER,
    val delegateCatalogManagement: Boolean = false,
    val delegateWorkerCreation: Boolean = false,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
)

class AuthViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.activeUser.collect { user ->
                _uiState.update {
                    it.copy(
                        activeUser = user,
                        selectedRole = if (user?.role == UserRole.COORDINATOR && user.canCreateWorkers) {
                            UserRole.WORKER
                        } else {
                            it.selectedRole
                        },
                    )
                }
            }
        }
        viewModelScope.launch {
            authRepository.observeUsers().collect { users ->
                _uiState.update { it.copy(users = users) }
            }
        }
    }

    fun onEmailChanged(value: String) = updateForm { copy(email = value, errorMessage = null) }

    fun onPasswordChanged(value: String) = updateForm { copy(password = value, errorMessage = null) }

    fun onNameChanged(value: String) = updateForm { copy(name = value, errorMessage = null) }

    fun onRoleSelected(role: UserRole) = updateForm {
        copy(
            selectedRole = role,
            delegateCatalogManagement = if (role == UserRole.COORDINATOR) {
                delegateCatalogManagement
            } else {
                false
            },
            delegateWorkerCreation = if (role == UserRole.COORDINATOR) {
                delegateWorkerCreation
            } else {
                false
            },
            errorMessage = null,
        )
    }

    fun onCatalogDelegationChanged(enabled: Boolean) = updateForm {
        copy(delegateCatalogManagement = enabled, errorMessage = null)
    }

    fun onWorkerCreationDelegationChanged(enabled: Boolean) = updateForm {
        copy(delegateWorkerCreation = enabled, errorMessage = null)
    }

    fun signIn() = performAuthAction {
        val state = uiState.value
        authRepository.signIn(state.email.trim(), state.password)
        _uiState.update { it.copy(password = "", infoMessage = "Sesión iniciada") }
    }

    fun register() = performAuthAction {
        val state = uiState.value
        val email = state.email.trim()
        validateInstitutionalEmail(email)
        authRepository.register(state.name.trim(), email, state.password)
        _uiState.update { it.copy(password = "", infoMessage = "Cuenta de reportante creada") }
    }

    fun signOut() = performAuthAction {
        authRepository.signOut()
        _uiState.update { it.copy(password = "", infoMessage = "Sesión cerrada") }
    }

    fun synchronize() = performAuthAction {
        authRepository.synchronizePendingChanges()
        _uiState.update { it.copy(infoMessage = "Cuentas sincronizadas") }
    }

    fun createAccount() = performAuthAction {
        val state = uiState.value
        validateAdminAccess(state.activeUser)
        if (state.name.isBlank()) error("El nombre es obligatorio")
        val email = state.email.trim()
        validateInstitutionalEmail(email)
        if (state.password.length < MINIMUM_PASSWORD_LENGTH) {
            error("La contraseña debe tener al menos $MINIMUM_PASSWORD_LENGTH caracteres")
        }
        val isSuperadmin = state.activeUser?.role == UserRole.SUPERADMIN
        val isAuthorizedCoordinator = state.activeUser?.let {
            it.isActive && it.role == UserRole.COORDINATOR && it.canCreateWorkers
        } == true
        if (!isSuperadmin && (!isAuthorizedCoordinator || state.selectedRole != UserRole.WORKER)) {
            error("Solo puedes crear cuentas de trabajador con tu permiso actual")
        }
        if (state.delegateCatalogManagement && (!isSuperadmin || state.selectedRole != UserRole.COORDINATOR)) {
            error("La administración del catálogo solo puede delegarse a un coordinador")
        }
        if (state.delegateWorkerCreation && (!isSuperadmin || state.selectedRole != UserRole.COORDINATOR)) {
            error("La creación de trabajadores solo puede delegarse a un coordinador")
        }

        authRepository.createAccount(
            name = state.name.trim(),
            email = email,
            password = state.password,
            role = state.selectedRole,
            canManageCatalog = state.delegateCatalogManagement,
            canCreateWorkers = state.delegateWorkerCreation,
        )
        _uiState.update { it.copy(password = "", infoMessage = "Cuenta creada correctamente") }
    }

    fun updateUserRole(userId: String, role: UserRole) = performAdminAction {
        validateAdminAccess(uiState.value.activeUser)
        authRepository.updateUserRole(userId, role)
    }

    fun setCatalogDelegation(userId: String, enabled: Boolean) = performAdminAction {
        validateAdminAccess(uiState.value.activeUser)
        authRepository.setCatalogManagementDelegation(userId, enabled)
    }

    fun setWorkerCreationDelegation(userId: String, enabled: Boolean) = performAdminAction {
        validateAdminAccess(uiState.value.activeUser)
        authRepository.setWorkerCreationDelegation(userId, enabled)
    }

    fun setUserActive(userId: String, isActive: Boolean) = performAdminAction {
        validateAdminAccess(uiState.value.activeUser)
        authRepository.setUserActive(userId, isActive)
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    private fun performAdminAction(action: suspend () -> Unit) {
        val currentUser = uiState.value.activeUser
        if (currentUser?.role != UserRole.SUPERADMIN) {
            _uiState.update { it.copy(errorMessage = "Acción exclusiva del superadministrador") }
            return
        }
        performAuthAction(action)
    }

    private fun validateAdminAccess(user: User?) {
        if (user?.role != UserRole.SUPERADMIN) error("Acción exclusiva del superadministrador")
    }

    private fun validateInstitutionalEmail(email: String) {
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches() ||
            !email.endsWith("@$INSTITUTIONAL_DOMAIN", ignoreCase = true)
        ) {
            error("Ingresa un correo válido terminado en @$INSTITUTIONAL_DOMAIN")
        }
    }

    private fun performAuthAction(action: suspend () -> Unit) {
        if (uiState.value.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, infoMessage = null) }
            try {
                action()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                _uiState.update {
                    it.copy(errorMessage = exception.message ?: "Ocurrió un error de autenticación")
                }
            } finally {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    private inline fun updateForm(crossinline update: AuthUiState.() -> AuthUiState) {
        _uiState.update { it.update() }
    }

    private companion object {
        const val MINIMUM_PASSWORD_LENGTH = 6
        const val INSTITUTIONAL_DOMAIN = "uamex.mx"
    }
}
