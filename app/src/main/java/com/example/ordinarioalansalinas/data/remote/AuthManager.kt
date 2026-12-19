package com.example.ordinarioalansalinas.data.remote

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.tasks.await
import java.util.UUID

class AuthManager(context: Context) {
    private val appContext = context.applicationContext
    private val auth = FirebaseAuth.getInstance()

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    data class CreatedAccount(
        val id: String,
        val email: String?,
    )

    suspend fun signIn(email: String, password: String): FirebaseUser {
        require(email.isNotBlank()) { "Email must not be blank" }
        require(password.isNotBlank()) { "Password must not be blank" }
        return auth.signInWithEmailAndPassword(email.trim(), password).await().user
            ?: error("Firebase Authentication returned no user after sign in")
    }

    suspend fun register(email: String, password: String): FirebaseUser {
        require(email.isNotBlank()) { "Email must not be blank" }
        require(password.length >= MINIMUM_PASSWORD_LENGTH) {
            "Password must contain at least $MINIMUM_PASSWORD_LENGTH characters"
        }
        return auth.createUserWithEmailAndPassword(email.trim(), password).await().user
            ?: error("Firebase Authentication returned no user after registration")
    }

    suspend fun createAccountWithoutReplacingCurrentSession(
        email: String,
        password: String,
    ): CreatedAccount {
        require(email.isNotBlank()) { "Email must not be blank" }
        require(password.length >= MINIMUM_PASSWORD_LENGTH) {
            "Password must contain at least $MINIMUM_PASSWORD_LENGTH characters"
        }

        val defaultApp = FirebaseApp.getInstance()
        val secondaryApp = FirebaseApp.initializeApp(
            appContext,
            defaultApp.options,
            "account-creation-${UUID.randomUUID()}",
        )

        return try {
            val user = FirebaseAuth.getInstance(secondaryApp)
                .createUserWithEmailAndPassword(email.trim(), password)
                .await()
                .user
                ?: error("Firebase Authentication returned no user after account creation")
            CreatedAccount(id = user.uid, email = user.email)
        } finally {
            secondaryApp.delete()
        }
    }

    suspend fun signOut() {
        auth.signOut()
    }

    private companion object {
        const val MINIMUM_PASSWORD_LENGTH = 6
    }
}
