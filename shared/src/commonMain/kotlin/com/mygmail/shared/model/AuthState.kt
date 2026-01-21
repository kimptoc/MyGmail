package com.mygmail.shared.model

sealed class AuthState {
    object Unauthenticated : AuthState()
    object Loading : AuthState()
    data class Authenticated(val userEmail: String, val accessToken: String) : AuthState()
    data class Error(val message: String) : AuthState()
}
