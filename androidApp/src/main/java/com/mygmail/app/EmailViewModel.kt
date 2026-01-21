package com.mygmail.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mygmail.shared.manager.RecentLabelsManager
import com.mygmail.shared.model.AuthState
import com.mygmail.shared.model.Email
import com.mygmail.shared.model.GmailLabel
import com.mygmail.shared.repository.AndroidAuthRepository
import com.mygmail.shared.repository.AndroidGmailRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class EmailListState {
    object Loading : EmailListState()
    data class Success(val emails: List<Email>) : EmailListState()
    data class Error(val message: String) : EmailListState()
}

sealed class LabelsState {
    object Loading : LabelsState()
    data class Success(val labels: List<GmailLabel>) : LabelsState()
    data class Error(val message: String) : LabelsState()
}

class EmailViewModel(
    private val authRepository: AndroidAuthRepository,
    private val gmailRepository: AndroidGmailRepository,
    private val recentLabelsManager: RecentLabelsManager
) : ViewModel() {

    val authState: StateFlow<AuthState> = authRepository.authState

    private val _emailListState = MutableStateFlow<EmailListState>(EmailListState.Loading)
    val emailListState: StateFlow<EmailListState> = _emailListState.asStateFlow()

    private val _labelsState = MutableStateFlow<LabelsState>(LabelsState.Loading)
    val labelsState: StateFlow<LabelsState> = _labelsState.asStateFlow()

    private val _currentLabel = MutableStateFlow(GmailLabel.INBOX)
    val currentLabel: StateFlow<GmailLabel> = _currentLabel.asStateFlow()

    // Expose recent label IDs from the manager
    val recentLabelIds: StateFlow<List<String>> = recentLabelsManager.recentLabelIds
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun loadLabels() {
        viewModelScope.launch {
            _labelsState.value = LabelsState.Loading

            val result = gmailRepository.getLabels()

            result.fold(
                onSuccess = { labels ->
                    _labelsState.value = LabelsState.Success(labels)
                },
                onFailure = { error ->
                    _labelsState.value = LabelsState.Error(
                        error.message ?: "Failed to load labels"
                    )
                }
            )
        }
    }

    fun selectLabel(label: GmailLabel) {
        _currentLabel.value = label
        loadEmailsForCurrentLabel()

        // Track this label in recent labels
        viewModelScope.launch {
            recentLabelsManager.addRecentLabel(label.id)
        }
    }

    fun loadEmails() {
        loadEmailsForCurrentLabel()
    }

    private fun loadEmailsForCurrentLabel() {
        viewModelScope.launch {
            _emailListState.value = EmailListState.Loading

            val result = gmailRepository.getEmailsByLabel(_currentLabel.value.id)

            result.fold(
                onSuccess = { emails ->
                    _emailListState.value = EmailListState.Success(emails)
                },
                onFailure = { error ->
                    _emailListState.value = EmailListState.Error(
                        error.message ?: "Failed to load emails"
                    )
                }
            )
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
            _emailListState.value = EmailListState.Loading
        }
    }
}
