package com.mygmail.shared.repository

import com.mygmail.shared.model.Email
import com.mygmail.shared.model.GmailLabel

interface GmailRepository {
    suspend fun getInboxEmails(maxResults: Int = 20): Result<List<Email>>
    suspend fun getEmailsByLabel(labelId: String, maxResults: Int = 20): Result<List<Email>>
    suspend fun getEmailById(emailId: String): Result<Email>
    suspend fun getLabels(): Result<List<GmailLabel>>
}
