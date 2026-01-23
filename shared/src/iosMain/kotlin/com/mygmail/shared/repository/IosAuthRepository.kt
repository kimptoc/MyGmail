package com.mygmail.shared.repository

import com.mygmail.shared.model.AuthState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import platform.UIKit.UIViewController
import cocoapods.GoogleSignIn.*
import kotlinx.coroutines.suspendCancellableCoroutine
import com.mygmail.shared.Secrets
import kotlin.coroutines.resume

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
class IosAuthRepository(
    private val rootViewController: UIViewController,
) : AuthRepository {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Unauthenticated)
    override val authState: StateFlow<AuthState> = _authState.asStateFlow()

    override suspend fun signIn(): Result<Unit> = suspendCancellableCoroutine { continuation ->
        _authState.value = AuthState.Loading
        val config = GIDConfiguration(clientID = Secrets.IOS_GOOGLE_CLIENT_ID)
        GIDSignIn.sharedInstance.configuration = config

        GIDSignIn.sharedInstance.signInWithPresentingViewController(rootViewController) { result, error ->
            if (error != null) {
                _authState.value = AuthState.Error(error.localizedDescription())
                continuation.resume(Result.failure(Exception(error.localizedDescription())))
                return@signInWithPresentingViewController
            }

            if (result != null) {
                val user = result.user
                val authState = AuthState.Authenticated(
                    userEmail = user?.profile?.email ?: "",
                    accessToken = user?.idToken?.tokenString ?: ""
                )
                _authState.value = authState
                continuation.resume(Result.success(Unit))
            } else {
                 _authState.value = AuthState.Error("Unknown error")
                continuation.resume(Result.failure(Exception("Unknown error")))
            }
        }
    }

    override suspend fun signOut() {
        GIDSignIn.sharedInstance.signOut()
        _authState.value = AuthState.Unauthenticated
    }

    override suspend fun getAccessToken(): String? {
        val user = GIDSignIn.sharedInstance.currentUser
        return user?.idToken?.tokenString
    }
}
