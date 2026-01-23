package com.mygmail.shared.repository

import com.mygmail.shared.model.Email
import com.mygmail.shared.model.EmailDetail
import com.mygmail.shared.model.GmailLabel

data class EmailsResult(
    val emails: List<Email>,
    val nextPageToken: String?
)

interface GmailRepository {
    suspend fun getInboxEmails(maxResults: Int = 20): Result<List<Email>>
    suspend fun getEmailsByLabel(
        labelId: String,
        maxResults: Int = 20,
        pageToken: String? = null
    ): Result<EmailsResult>
    suspend fun getEmailById(emailId: String): Result<Email>
    suspend fun getLabels(): Result<List<GmailLabel>>
    suspend fun getEmailDetail(emailId: String): Result<EmailDetail>
    suspend fun markAsRead(emailId: String): Result<Unit>
    suspend fun removeLabelFromEmails(emailIds: List<String>, labelIdToRemove: String): Result<Unit>
    suspend fun moveEmailsToLabel(emailIds: List<String>, targetLabelId: String, currentLabelId: String): Result<Unit>
}
