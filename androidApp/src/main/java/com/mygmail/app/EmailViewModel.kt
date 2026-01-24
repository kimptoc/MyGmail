package com.mygmail.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mygmail.shared.manager.RecentLabelsManager
import com.mygmail.shared.model.AuthState
import com.mygmail.shared.model.Email
import com.mygmail.shared.model.EmailDetail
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
    data class Success(
        val emails: List<Email>,
        val nextPageToken: String? = null,
        val isLoadingMore: Boolean = false
    ) : EmailListState()
    data class Error(val message: String) : EmailListState()
}

sealed class LabelsState {
    object Loading : LabelsState()
    data class Success(val labels: List<GmailLabel>) : LabelsState()
    data class Error(val message: String) : LabelsState()
}

sealed class EmailDetailState {
    object Idle : EmailDetailState()
    object Loading : EmailDetailState()
    data class Success(val emailDetail: EmailDetail) : EmailDetailState()
    data class Error(val message: String) : EmailDetailState()
}

class EmailViewModel(
    private val authRepository: AndroidAuthRepository,
    private val gmailRepository: AndroidGmailRepository,
    private val recentLabelsManager: RecentLabelsManager
) : ViewModel() {

    init {
        // Load recent move labels
        viewModelScope.launch {
            recentLabelsManager.recentMoveLabelIds.collect { labelIds ->
                _recentMoveLabelIds.value = labelIds
            }
        }
    }

    val authState: StateFlow<AuthState> = authRepository.authState

    private val _emailListState = MutableStateFlow<EmailListState>(EmailListState.Loading)
    val emailListState: StateFlow<EmailListState> = _emailListState.asStateFlow()

    private val _labelsState = MutableStateFlow<LabelsState>(LabelsState.Loading)
    val labelsState: StateFlow<LabelsState> = _labelsState.asStateFlow()

    private val _currentLabel = MutableStateFlow(GmailLabel.INBOX)
    val currentLabel: StateFlow<GmailLabel> = _currentLabel.asStateFlow()

    private val _emailDetailState = MutableStateFlow<EmailDetailState>(EmailDetailState.Idle)
    val emailDetailState: StateFlow<EmailDetailState> = _emailDetailState.asStateFlow()

    // Expose recent label IDs from the manager
    val recentLabelIds: StateFlow<List<String>> = recentLabelsManager.recentLabelIds
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    // Move dialog state
    private val _showMoveDialog = MutableStateFlow(false)
    val showMoveDialog: StateFlow<Boolean> = _showMoveDialog.asStateFlow()

    private val _recentMoveLabelIds = MutableStateFlow<List<String>>(emptyList())
    val recentMoveLabelIds: StateFlow<List<String>> = _recentMoveLabelIds.asStateFlow()

    // State for showing move dialog in detail view
    private val _showDetailMoveDialog = MutableStateFlow(false)
    val showDetailMoveDialog: StateFlow<Boolean> = _showDetailMoveDialog.asStateFlow()

    // Show/dismiss the move dialog for detail view
    fun showDetailMoveDialog() {
        _showDetailMoveDialog.value = true
    }

    fun dismissDetailMoveDialog() {
        _showDetailMoveDialog.value = false
    }

    // Remove current label from single email (returns to list)
    fun removeLabelFromEmail(emailId: String, labelId: String) {
        viewModelScope.launch {
            val result = gmailRepository.removeLabelFromEmails(listOf(emailId), labelId)
            result.fold(
                onSuccess = {
                    // Clear detail and reload list
                    clearEmailDetail()
                    loadEmails()
                },
                onFailure = { /* optionally handle error */ }
            )
        }
    }

    // Move single email to another label (returns to list)
    fun moveEmailToLabel(emailId: String, currentLabelId: String, targetLabel: GmailLabel) {
        viewModelScope.launch {
            if (targetLabel.id == currentLabelId) {
                dismissDetailMoveDialog()
                return@launch
            }

            val result = gmailRepository.moveEmailsToLabel(
                emailIds = listOf(emailId),
                targetLabelId = targetLabel.id,
                currentLabelId = currentLabelId
            )

            result.fold(
                onSuccess = {
                    recentLabelsManager.addRecentMoveLabel(targetLabel.id)
                    // Clear detail and reload list
                    clearEmailDetail()
                    loadEmails()
                    dismissDetailMoveDialog()
                },
                onFailure = {
                    dismissDetailMoveDialog()
                }
            )
        }
    }

    private val _selectedEmailIds = MutableStateFlow<Set<String>>(emptySet())
    val selectedEmailIds: StateFlow<Set<String>> = _selectedEmailIds.asStateFlow()

    fun toggleEmailSelection(emailId: String) {
        val currentSelection = _selectedEmailIds.value.toMutableSet()
        if (currentSelection.contains(emailId)) {
            currentSelection.remove(emailId)
        } else {
            currentSelection.add(emailId)
        }
        _selectedEmailIds.value = currentSelection
    }

    fun selectAllEmails() {
        val currentState = _emailListState.value
        if (currentState is EmailListState.Success) {
            _selectedEmailIds.value = currentState.emails.map { it.id }.toSet()
        }
    }

    fun clearEmailSelections() {
        _selectedEmailIds.value = emptySet()
    }

    // Show the move dialog
    fun showMoveToFolderDialog() {
        _showMoveDialog.value = true
    }

    // Dismiss the move dialog
    fun dismissMoveToFolderDialog() {
        _showMoveDialog.value = false
    }

    // Perform the move operation
    fun moveSelectedEmailsToLabel(targetLabel: GmailLabel) {
        viewModelScope.launch {
            val selectedIds = _selectedEmailIds.value.toList()
            val currentLabelId = _currentLabel.value.id

            if (selectedIds.isEmpty() || targetLabel.id == currentLabelId) {
                dismissMoveToFolderDialog()
                return@launch
            }

            // Show loading state (optional)
            val currentState = _emailListState.value
            if (currentState is EmailListState.Success) {
                _emailListState.value = currentState.copy(isLoadingMore = true)
            }

            // Perform the move
            val result = gmailRepository.moveEmailsToLabel(
                emailIds = selectedIds,
                targetLabelId = targetLabel.id,
                currentLabelId = currentLabelId
            )

            result.fold(
                onSuccess = {
                    // Track this label as recently used for moves
                    recentLabelsManager.addRecentMoveLabel(targetLabel.id)

                    // Clear selections
                    clearEmailSelections()

                    // Refresh email list
                    loadEmails()

                    // Dismiss dialog
                    dismissMoveToFolderDialog()
                },
                onFailure = { error ->
                    // Handle error (show snackbar, etc.)
                    _emailListState.value = EmailListState.Error(
                        error.message ?: "Failed to move emails"
                    )
                    dismissMoveToFolderDialog()
                }
            )
        }
    }

    fun removeLabelFromSelectedEmails() {
        val currentLabelId = _currentLabel.value.id
        val selectedIds = _selectedEmailIds.value.toList()

        if (selectedIds.isEmpty()) return

        viewModelScope.launch {
            val result = gmailRepository.removeLabelFromEmails(selectedIds, currentLabelId)
            result.fold(
                onSuccess = {
                    // Refresh the email list
                    loadEmailsForCurrentLabel()
                },
                onFailure = { error ->
                    // Optionally, you can expose this error to the UI
                    // For now, we'll just log it or handle it silently
                }
            )
        }
    }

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
        _selectedEmailIds.value = emptySet()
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
            _selectedEmailIds.value = emptySet()
            _emailListState.value = EmailListState.Loading

            val result = gmailRepository.getEmailsByLabel(_currentLabel.value.id)

            result.fold(
                onSuccess = { emailsResult ->
                    _emailListState.value = EmailListState.Success(
                        emails = emailsResult.emails,
                        nextPageToken = emailsResult.nextPageToken
                    )
                },
                onFailure = { error ->
                    _emailListState.value = EmailListState.Error(
                        error.message ?: "Failed to load emails"
                    )
                }
            )
        }
    }

    // New function to load more emails
    fun loadMoreEmails() {
        val currentState = _emailListState.value
        if (currentState !is EmailListState.Success || currentState.nextPageToken == null) {
            return
        }

        viewModelScope.launch {
            // Set loading more state
            _emailListState.value = currentState.copy(isLoadingMore = true)

            val result = gmailRepository.getEmailsByLabel(
                labelId = _currentLabel.value.id,
                pageToken = currentState.nextPageToken
            )

            result.fold(
                onSuccess = { emailsResult ->
                    _emailListState.value = EmailListState.Success(
                        emails = currentState.emails + emailsResult.emails,
                        nextPageToken = emailsResult.nextPageToken,
                        isLoadingMore = false
                    )
                },
                onFailure = { error ->
                    // Keep existing emails, just stop loading
                    _emailListState.value = currentState.copy(isLoadingMore = false)
                }
            )
        }
    }

    fun loadEmailDetail(emailId: String) {
        viewModelScope.launch {
            // First, mark the email as read
            val markAsReadResult = gmailRepository.markAsRead(emailId)
            if (markAsReadResult.isSuccess) {
                // Update the local list to reflect the change immediately
                val currentListState = _emailListState.value
                if (currentListState is EmailListState.Success) {
                    val updatedEmails = currentListState.emails.map {
                        if (it.id == emailId) {
                            it.copy(isUnread = false)
                        } else {
                            it
                        }
                    }
                    _emailListState.value = currentListState.copy(emails = updatedEmails)
                }
            }

            // Then, load the full detail
            _emailDetailState.value = EmailDetailState.Loading

            val result = gmailRepository.getEmailDetail(emailId)

            result.fold(
                onSuccess = { emailDetail ->
                    _emailDetailState.value = EmailDetailState.Success(emailDetail)
                },
                onFailure = { error ->
                    _emailDetailState.value = EmailDetailState.Error(
                        error.message ?: "Failed to load email"
                    )
                }
            )
        }
    }

    fun clearEmailDetail() {
        _emailDetailState.value = EmailDetailState.Idle
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
            _emailListState.value = EmailListState.Loading
        }
    }
}
