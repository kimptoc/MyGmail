package com.mygmail.shared.model

sealed class LabelsState {
    object Loading : LabelsState()
    data class Success(val labels: List<GmailLabel>) : LabelsState()
    data class Error(val message: String) : LabelsState()
}
