package com.mygmail.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.mygmail.shared.manager.RecentLabelsManager
import com.mygmail.shared.repository.AndroidAuthRepository
import com.mygmail.shared.repository.AndroidGmailRepository

class EmailViewModelFactory(
    private val authRepository: AndroidAuthRepository,
    private val gmailRepository: AndroidGmailRepository,
    private val recentLabelsManager: RecentLabelsManager
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(EmailViewModel::class.java)) {
            return EmailViewModel(authRepository, gmailRepository, recentLabelsManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
