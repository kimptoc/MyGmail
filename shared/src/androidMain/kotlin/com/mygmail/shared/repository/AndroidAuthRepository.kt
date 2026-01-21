package com.mygmail.shared.repository

import android.app.Activity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import com.mygmail.shared.model.AuthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import com.google.api.services.gmail.GmailScopes

class AndroidAuthRepository(
    private val activity: Activity,
    private val clientId: String
) : AuthRepository {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val googleSignInClient: GoogleSignInClient by lazy {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(
                Scope(GmailScopes.GMAIL_READONLY),
                Scope(GmailScopes.GMAIL_MODIFY)
            )
            .build()

        GoogleSignIn.getClient(activity, gso)
    }

    init {
        // Check if already signed in
        val account = GoogleSignIn.getLastSignedInAccount(activity)
        if (account != null) {
            updateAuthState(account)
        }
    }

    override suspend fun signIn(): Result<Unit> {
        return try {
            _authState.value = AuthState.Loading

            // This will launch the Google Sign-In UI
            // In a real app, you'd use ActivityResultContracts
            // For now, we'll check the last signed-in account
            val account = GoogleSignIn.getLastSignedInAccount(activity)
                ?: return Result.failure(Exception("Sign-in required. Please trigger sign-in from UI."))

            updateAuthState(account)
            Result.success(Unit)
        } catch (e: Exception) {
            _authState.value = AuthState.Error(e.message ?: "Authentication failed")
            Result.failure(e)
        }
    }

    override suspend fun signOut() {
        try {
            googleSignInClient.signOut().await()
        } catch (e: Exception) {
            android.util.Log.e("AndroidAuthRepo", "signOut failed", e)
            // Don't block the user, but log the error
        } finally {
            _authState.value = AuthState.Unauthenticated
        }

        // Attempt to revoke access in the background, but don't wait for it
        // and don't let it block the sign-out flow.
        try {
            googleSignInClient.revokeAccess().await()
        } catch (e: Exception) {
            android.util.Log.e("AndroidAuthRepo", "revokeAccess failed", e)
        }
    }

    override suspend fun getAccessToken(): String? {
        val account = GoogleSignIn.getLastSignedInAccount(activity)
        return account?.serverAuthCode
    }

    private fun updateAuthState(account: GoogleSignInAccount) {
        _authState.value = AuthState.Authenticated(
            userEmail = account.email ?: "",
            accessToken = account.idToken ?: ""
        )
    }

    fun getSignInClient(): GoogleSignInClient = googleSignInClient

    fun checkAndUpdateAuthState() {
        val account = GoogleSignIn.getLastSignedInAccount(activity)
        android.util.Log.d("AndroidAuthRepo", "checkAndUpdateAuthState: account = $account")
        if (account != null) {
            android.util.Log.d("AndroidAuthRepo", "Account found: email=${account.email}, hasScopes=${account.grantedScopes.size}")
            updateAuthState(account)
        } else {
            android.util.Log.d("AndroidAuthRepo", "No account found, staying unauthenticated")
            _authState.value = AuthState.Unauthenticated
        }
    }
}
