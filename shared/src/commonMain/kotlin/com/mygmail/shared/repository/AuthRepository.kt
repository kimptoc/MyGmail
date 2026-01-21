package com.mygmail.shared.repository

import com.mygmail.shared.model.AuthState
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val authState: StateFlow<AuthState>

    suspend fun signIn(): Result<Unit>
    suspend fun signOut()
    suspend fun getAccessToken(): String?
}
