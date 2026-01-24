package com.mygmail.shared.model

sealed class EmailListState {
    object Loading : EmailListState()
    data class Success(
        val emails: List<Email>,
        val nextPageToken: String?,
        val isLoadingMore: Boolean
    ) : EmailListState()
    data class Error(val message: String) : EmailListState()
}
