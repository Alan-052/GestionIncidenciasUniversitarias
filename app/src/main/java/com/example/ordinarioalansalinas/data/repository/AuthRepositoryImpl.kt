package com.example.ordinarioalansalinas.data.repository

import com.example.ordinarioalansalinas.data.local.dao.UserDao
import com.example.ordinarioalansalinas.data.local.entity.UserEntity
import com.example.ordinarioalansalinas.data.mapper.toDomain
import com.example.ordinarioalansalinas.data.mapper.toEntity
import com.example.ordinarioalansalinas.data.remote.AuthManager
import com.example.ordinarioalansalinas.data.remote.FirebaseDataSource
import com.example.ordinarioalansalinas.data.remote.dto.UserDto
import com.example.ordinarioalansalinas.domain.model.User
import com.example.ordinarioalansalinas.domain.model.UserRole
import com.example.ordinarioalansalinas.domain.repository.AuthRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class AuthRepositoryImpl(
    private val authManager: AuthManager,
    private val firebaseDataSource: FirebaseDataSource,
    private val userDao: UserDao,
) : AuthRepository {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override val activeUser: Flow<User?> = callbackFlow {
        val listener = com.google.firebase.auth.FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.uid)
        }
        val firebaseAuth = com.google.firebase.auth.FirebaseAuth.getInstance()
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }
        .distinctUntilChanged()
        .flatMapLatest { userId ->
            if (userId == null) flowOf(null)
            else userDao.observeUser(userId).map { entity -> entity?.toDomain() }
        }

    override suspend fun signIn(email: String, password: String): User {
        val firebaseUser = authManager.signIn(email, password)
        loadOrCreateLocalProfile(firebaseUser)
        if (firebaseDataSource.isNetworkAvailable()) synchronizePendingChanges()
        return (userDao.getUserById(firebaseUser.uid)
            ?: error("Authenticated user profile was not saved locally")).toDomain()
    }

    override suspend fun register(name: String, email: String, password: String): User {
        require(name.isNotBlank()) { "Name must not be blank" }
        val firebaseUser = authManager.register(email, password)
        val user = User(
            id = firebaseUser.uid,
            name = name.trim(),
            email = firebaseUser.email ?: email.trim(),
            role = UserRole.REPORTER,
        )
        val pendingProfile = user.toEntity(remoteId = null, isSynced = false)
        userDao.insertUser(pendingProfile)
        if (firebaseDataSource.isNetworkAvailable()) synchronizeUser(pendingProfile)
        return (userDao.getUserById(firebaseUser.uid)
            ?: error("Registered user profile was not saved locally")).toDomain()
    }

    override suspend fun signOut() {
        authManager.signOut()
    }

    override suspend fun getActiveUser(): User? {
        val firebaseUser = authManager.currentUser ?: return null
        val local = userDao.getUserById(firebaseUser.uid)
        if (local != null) return local.toDomain()

        val profile = loadOrCreateLocalProfile(firebaseUser)
        if (firebaseDataSource.isNetworkAvailable() && !profile.isSynced) {
            synchronizeUser(profile)
        }
        return userDao.getUserById(firebaseUser.uid)?.toDomain()
    }

    override fun observeUsers(): Flow<List<User>> =
        userDao.observeUsers().map { users -> users.map(UserEntity::toDomain) }

    override suspend fun createAccount(
        name: String,
        email: String,
        password: String,
        role: UserRole,
        canManageCatalog: Boolean,
        canCreateWorkers: Boolean,
    ): User {
        val actor = getActiveUser()
        require(
            actor?.isActive == true &&
                (actor.role == UserRole.SUPERADMIN ||
                    actor.role == UserRole.COORDINATOR && actor.canCreateWorkers && role == UserRole.WORKER),
        ) {
            "Only a superadministrator or an authorized coordinator creating a worker can create accounts"
        }
        require(name.isNotBlank()) { "Name must not be blank" }
        require(!canManageCatalog || role == UserRole.COORDINATOR && actor.role == UserRole.SUPERADMIN) {
            "Catalog management can only be delegated to a coordinator"
        }
        require(!canCreateWorkers || role == UserRole.COORDINATOR && actor.role == UserRole.SUPERADMIN) {
            "Worker creation can only be delegated to a coordinator by a superadministrator"
        }

        val firebaseUser = authManager.createAccountWithoutReplacingCurrentSession(email, password)
        val user = User(
            id = firebaseUser.id,
            name = name.trim(),
            email = firebaseUser.email ?: email.trim(),
            role = role,
            canManageCatalog = canManageCatalog,
            canCreateWorkers = canCreateWorkers,
        )
        val pendingProfile = user.toEntity(remoteId = null, isSynced = false)
        userDao.insertUser(pendingProfile)
        if (firebaseDataSource.isNetworkAvailable()) synchronizeUser(pendingProfile)
        return (userDao.getUserById(user.id)
            ?: error("Created user profile was not saved locally")).toDomain()
    }

    override suspend fun updateUserRole(userId: String, role: UserRole) {
        requireSuperadmin()
        val user = requireNotNull(userDao.getUserById(userId)) { "User not found: $userId" }
        val catalogDelegation = role == UserRole.COORDINATOR && user.canManageCatalog
        val workerCreationDelegation = role == UserRole.COORDINATOR && user.canCreateWorkers
        userDao.updateRoleAndCatalogPermission(
            userId,
            role.name,
            catalogDelegation,
            workerCreationDelegation,
        )
        synchronizeIfOnline(userId)
    }

    override suspend fun setCatalogManagementDelegation(userId: String, canManageCatalog: Boolean) {
        requireSuperadmin()
        val user = requireNotNull(userDao.getUserById(userId)) { "User not found: $userId" }
        require(user.role == UserRole.COORDINATOR.name || !canManageCatalog) {
            "Catalog management can only be delegated to a coordinator"
        }
        userDao.setCatalogManagementDelegation(userId, canManageCatalog)
        synchronizeIfOnline(userId)
    }

    override suspend fun setWorkerCreationDelegation(userId: String, canCreateWorkers: Boolean) {
        requireSuperadmin()
        val user = requireNotNull(userDao.getUserById(userId)) { "User not found: $userId" }
        require(user.role == UserRole.COORDINATOR.name || !canCreateWorkers) {
            "Worker creation can only be delegated to a coordinator"
        }
        userDao.setWorkerCreationDelegation(userId, canCreateWorkers)
        synchronizeIfOnline(userId)
    }

    override suspend fun setUserActive(userId: String, isActive: Boolean) {
        requireSuperadmin()
        requireNotNull(userDao.getUserById(userId)) { "User not found: $userId" }
        userDao.setUserActive(userId, isActive)
        synchronizeIfOnline(userId)
    }

    override suspend fun synchronizePendingChanges() {
        if (!firebaseDataSource.isNetworkAvailable()) return
        val currentUserId = authManager.currentUser?.uid ?: return
        val currentUser = userDao.getUserById(currentUserId) ?: return
        val pendingUsers = if (currentUser.role == UserRole.SUPERADMIN.name) {
            userDao.getUnsyncedUsers()
        } else {
            listOfNotNull(currentUser.takeIf { !it.isSynced })
        }
        pendingUsers.forEach { synchronizeUser(it) }
        firebaseDataSource.getUsers().forEach { remote ->
            userDao.upsertRemoteUser(remote.toEntity())
        }
    }

    private suspend fun requireSuperadmin() {
        require(getActiveUser()?.let { it.isActive && it.role == UserRole.SUPERADMIN } == true) {
            "Only a superadministrator can manage user accounts and roles"
        }
    }

    private suspend fun loadOrCreateLocalProfile(firebaseUser: FirebaseUser): UserEntity {
        val localProfile = userDao.getUserById(firebaseUser.uid)
        if (localProfile != null && !localProfile.isSynced) return localProfile

        val remoteProfile = if (firebaseDataSource.isNetworkAvailable()) {
            firebaseDataSource.getUser(firebaseUser.uid)
        } else {
            null
        }
        if (remoteProfile != null) {
            return remoteProfile.toEntity()
                .also { userDao.insertUser(it) }
        }

        if (localProfile != null) return localProfile

        val fallbackUser = User(
            id = firebaseUser.uid,
            name = firebaseUser.displayName?.takeIf(String::isNotBlank)
                ?: firebaseUser.email?.substringBefore('@')
                ?: firebaseUser.uid,
            email = firebaseUser.email ?: error("Firebase user has no email address"),
            role = UserRole.REPORTER,
        )
        return fallbackUser.toEntity(remoteId = null, isSynced = false)
            .also { userDao.insertUser(it) }
    }

    private suspend fun synchronizeIfOnline(userId: String) {
        if (!firebaseDataSource.isNetworkAvailable()) return
        val user = requireNotNull(userDao.getUserById(userId)) { "User not found: $userId" }
        synchronizeUser(user)
    }

    private suspend fun synchronizeUser(user: UserEntity) {
        val domainUser = user.toDomain()
        val dto = UserDto(
            id = domainUser.id,
            name = domainUser.name,
            email = domainUser.email,
            role = domainUser.role.name,
            canManageCatalog = domainUser.canManageCatalog,
            canCreateWorkers = domainUser.canCreateWorkers,
            isActive = domainUser.isActive,
        )
        val remoteId = firebaseDataSource.saveUser(dto)
        userDao.markUserSynced(user.id, remoteId)
    }
}
