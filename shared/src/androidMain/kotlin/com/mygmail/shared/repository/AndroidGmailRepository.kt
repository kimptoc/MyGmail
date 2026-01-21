package com.mygmail.shared.repository

import android.content.Context
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.gmail.Gmail
import com.google.api.services.gmail.GmailScopes
import com.mygmail.shared.model.Email
import com.mygmail.shared.model.GmailLabel
import com.mygmail.shared.model.LabelType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class AndroidGmailRepository(
    private val context: Context,
    private val appName: String = "MyGmail"
) : GmailRepository {

    private var gmailService: Gmail? = null

    private fun initializeGmailService(): Gmail? {
        val account = GoogleSignIn.getLastSignedInAccount(context) ?: return null

        val credential = GoogleAccountCredential.usingOAuth2(
            context,
            listOf(GmailScopes.GMAIL_READONLY)
        )
        credential.selectedAccount = account.account

        return Gmail.Builder(
            NetHttpTransport(),
            GsonFactory.getDefaultInstance(),
            credential
        )
            .setApplicationName(appName)
            .build()
    }

    override suspend fun getInboxEmails(maxResults: Int): Result<List<Email>> = withContext(Dispatchers.IO) {
        try {
            val service = gmailService ?: initializeGmailService()
                ?: return@withContext Result.failure(Exception("Not authenticated"))

            gmailService = service

            // List messages in inbox
            val response = service.users().messages()
                .list("me")
                .setQ("in:inbox")
                .setMaxResults(maxResults.toLong())
                .execute()

            val messages = response.messages ?: emptyList()

            // Fetch full details for each message
            val emails = messages.mapNotNull { message ->
                try {
                    val fullMessage = service.users().messages()
                        .get("me", message.id)
                        .setFormat("metadata")
                        .setMetadataHeaders(listOf("From", "Subject", "Date"))
                        .execute()

                    val headers = fullMessage.payload?.headers ?: emptyList()
                    val from = headers.find { it.name.equals("From", ignoreCase = true) }?.value ?: "Unknown"
                    val subject = headers.find { it.name.equals("Subject", ignoreCase = true) }?.value ?: "(No Subject)"

                    Email(
                        id = fullMessage.id,
                        threadId = fullMessage.threadId,
                        subject = subject,
                        from = from,
                        snippet = fullMessage.snippet ?: "",
                        receivedDate = fullMessage.internalDate ?: 0L,
                        isUnread = fullMessage.labelIds?.contains("UNREAD") == true
                    )
                } catch (e: Exception) {
                    null
                }
            }

            Result.success(emails)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getEmailById(emailId: String): Result<Email> = withContext(Dispatchers.IO) {
        try {
            val service = gmailService ?: initializeGmailService()
                ?: return@withContext Result.failure(Exception("Not authenticated"))

            gmailService = service

            val fullMessage = service.users().messages()
                .get("me", emailId)
                .setFormat("metadata")
                .setMetadataHeaders(listOf("From", "Subject", "Date"))
                .execute()

            val headers = fullMessage.payload?.headers ?: emptyList()
            val from = headers.find { it.name.equals("From", ignoreCase = true) }?.value ?: "Unknown"
            val subject = headers.find { it.name.equals("Subject", ignoreCase = true) }?.value ?: "(No Subject)"

            val email = Email(
                id = fullMessage.id,
                threadId = fullMessage.threadId,
                subject = subject,
                from = from,
                snippet = fullMessage.snippet ?: "",
                receivedDate = fullMessage.internalDate ?: 0L,
                isUnread = fullMessage.labelIds?.contains("UNREAD") == true
            )

            Result.success(email)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getEmailsByLabel(labelId: String, maxResults: Int): Result<List<Email>> = withContext(Dispatchers.IO) {
        try {
            val service = gmailService ?: initializeGmailService()
                ?: return@withContext Result.failure(Exception("Not authenticated"))

            gmailService = service

            // List messages with specified label
            val response = service.users().messages()
                .list("me")
                .setLabelIds(listOf(labelId))
                .setMaxResults(maxResults.toLong())
                .execute()

            val messages = response.messages ?: emptyList()

            // Fetch full details for each message
            val emails = messages.mapNotNull { message ->
                try {
                    val fullMessage = service.users().messages()
                        .get("me", message.id)
                        .setFormat("metadata")
                        .setMetadataHeaders(listOf("From", "Subject", "Date"))
                        .execute()

                    val headers = fullMessage.payload?.headers ?: emptyList()
                    val from = headers.find { it.name.equals("From", ignoreCase = true) }?.value ?: "Unknown"
                    val subject = headers.find { it.name.equals("Subject", ignoreCase = true) }?.value ?: "(No Subject)"

                    Email(
                        id = fullMessage.id,
                        threadId = fullMessage.threadId,
                        subject = subject,
                        from = from,
                        snippet = fullMessage.snippet ?: "",
                        receivedDate = fullMessage.internalDate ?: 0L,
                        isUnread = fullMessage.labelIds?.contains("UNREAD") == true
                    )
                } catch (e: Exception) {
                    null
                }
            }

            Result.success(emails)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getLabels(): Result<List<GmailLabel>> = withContext(Dispatchers.IO) {
        try {
            val service = gmailService ?: initializeGmailService()
                ?: return@withContext Result.failure(Exception("Not authenticated"))

            gmailService = service

            val response = service.users().labels().list("me").execute()
            val labels = response.labels?.map { label ->
                val type = when (label.type) {
                    "system" -> LabelType.SYSTEM
                    else -> LabelType.USER
                }
                GmailLabel(
                    id = label.id,
                    name = label.name,
                    type = type
                )
            } ?: emptyList()

            // Filter to show only relevant labels
            val filteredLabels = labels.filter { label ->
                label.type == LabelType.USER || label.id in listOf(
                    "INBOX", "SENT", "DRAFT", "TRASH", "SPAM", "STARRED", "IMPORTANT"
                )
            }

            Result.success(filteredLabels)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
