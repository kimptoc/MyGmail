package com.mygmail.shared.model

sealed class EmailDetailState {
    object Idle : EmailDetailState()
    object Loading : EmailDetailState()
    data class Success(val emailDetail: EmailDetail) : EmailDetailState()
    data class Error(val message: String) : EmailDetailState()
}
