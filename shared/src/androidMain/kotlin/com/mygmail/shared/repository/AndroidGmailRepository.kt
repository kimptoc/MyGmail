package com.mygmail.shared.repository

import android.content.Context
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.api.client.googleapis.extensions.android.gms.auth.GoogleAccountCredential
import com.google.api.client.http.javanet.NetHttpTransport
import com.google.api.client.json.gson.GsonFactory
import com.google.api.services.gmail.Gmail
import com.google.api.services.gmail.GmailScopes
import com.mygmail.shared.model.Email
import com.mygmail.shared.model.EmailDetail
import com.mygmail.shared.model.GmailLabel
import com.mygmail.shared.model.LabelType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
            listOf(GmailScopes.GMAIL_READONLY, GmailScopes.GMAIL_MODIFY)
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
                        isUnread = fullMessage.labelIds?.contains("UNREAD") == true,
                        labelIds = fullMessage.labelIds ?: emptyList()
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
                isUnread = fullMessage.labelIds?.contains("UNREAD") == true,
                labelIds = fullMessage.labelIds ?: emptyList()
            )

            Result.success(email)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getEmailsByLabel(
        labelId: String,
        maxResults: Int,
        pageToken: String?
    ): Result<EmailsResult> = withContext(Dispatchers.IO) {
        try {
            val service = gmailService ?: initializeGmailService()
                ?: return@withContext Result.failure(Exception("Not authenticated"))

            gmailService = service

            // List messages with specified label and optional page token
            val request = service.users().messages()
                .list("me")
                .setLabelIds(listOf(labelId))
                .setMaxResults(maxResults.toLong())

            // Add page token if provided (for pagination)
            if (pageToken != null) {
                request.setPageToken(pageToken)
            }

            val response = request.execute()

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
                        isUnread = fullMessage.labelIds?.contains("UNREAD") == true,
                        labelIds = fullMessage.labelIds ?: emptyList()
                    )
                } catch (e: Exception) {
                    null
                }
            }

            val result = EmailsResult(
                emails = emails,
                nextPageToken = response.nextPageToken
            )

            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getEmailDetail(emailId: String): Result<EmailDetail> = withContext(Dispatchers.IO) {
        try {
            val service = gmailService ?: initializeGmailService()
                ?: return@withContext Result.failure(Exception("Not authenticated"))

            gmailService = service

            // Get full message with body content
            val fullMessage = service.users().messages()
                .get("me", emailId)
                .setFormat("full") // Changed from "metadata"
                .execute()

            val headers = fullMessage.payload?.headers ?: emptyList()
            val from = headers.find { it.name.equals("From", ignoreCase = true) }?.value ?: "Unknown"
            val to = headers.find { it.name.equals("To", ignoreCase = true) }?.value ?: ""
            val cc = headers.find { it.name.equals("Cc", ignoreCase = true) }?.value
            val bcc = headers.find { it.name.equals("Bcc", ignoreCase = true) }?.value
            val subject = headers.find { it.name.equals("Subject", ignoreCase = true) }?.value ?: "(No Subject)"

            // Parse message body to find HTML and plain text parts
            var htmlBody: String? = null
            var plainTextBody: String? = null

            fun parseParts(parts: List<com.google.api.services.gmail.model.MessagePart>?) {
                parts?.forEach { part ->
                    when (part.mimeType) {
                        "text/html" -> {
                            part.body?.data?.let { data ->
                                htmlBody = String(android.util.Base64.decode(data, android.util.Base64.URL_SAFE))
                            }
                        }
                        "text/plain" -> {
                            part.body?.data?.let { data ->
                                plainTextBody = String(android.util.Base64.decode(data, android.util.Base64.URL_SAFE))
                            }
                        }
                        "multipart/alternative", "multipart/mixed" -> {
                            parseParts(part.parts)
                        }
                    }
                }
            }

            if (fullMessage.payload?.body?.data != null) {
                val data = fullMessage.payload.body.data
                val decodedContent = String(android.util.Base64.decode(data, android.util.Base64.URL_SAFE))
                // Check MIME type to determine if it's HTML or plain text
                when (fullMessage.payload.mimeType) {
                    "text/html" -> htmlBody = decodedContent
                    "text/plain" -> plainTextBody = decodedContent
                    else -> plainTextBody = decodedContent // Default to plain text
                }
            } else {
                parseParts(fullMessage.payload?.parts)
            }

            // If we only have plain text but it looks like HTML, treat it as HTML
            if (htmlBody == null && plainTextBody != null) {
                val trimmed = plainTextBody!!.trim()
                if (trimmed.startsWith("<!DOCTYPE", ignoreCase = true) ||
                    trimmed.startsWith("<html", ignoreCase = true) ||
                    (trimmed.contains("<head", ignoreCase = true) && trimmed.contains("<body", ignoreCase = true))) {
                    htmlBody = plainTextBody
                    plainTextBody = null
                }
            }

            val emailDetail = EmailDetail(
                id = fullMessage.id,
                threadId = fullMessage.threadId,
                subject = subject,
                from = from,
                to = to,
                cc = cc,
                bcc = bcc,
                receivedDate = fullMessage.internalDate ?: 0L,
                htmlBody = htmlBody,
                plainTextBody = plainTextBody,
                labelIds = fullMessage.labelIds ?: emptyList(),
                isUnread = fullMessage.labelIds?.contains("UNREAD") == true
            )

            Result.success(emailDetail)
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
                    type = type,
                    backgroundColor = label.color?.backgroundColor,  // Extract color
                    textColor = label.color?.textColor                // Extract color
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

    override suspend fun markAsRead(emailId: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val service = gmailService ?: initializeGmailService()
                ?: return@withContext Result.failure(Exception("Not authenticated"))
            gmailService = service

            val modifyRequest = com.google.api.services.gmail.model.ModifyMessageRequest()
                .setRemoveLabelIds(listOf("UNREAD"))

            service.users().messages().modify("me", emailId, modifyRequest).execute()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeLabelFromEmails(
        emailIds: List<String>,
        labelIdToRemove: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val service = gmailService ?: initializeGmailService()
                ?: return@withContext Result.failure(Exception("Not authenticated"))
            gmailService = service

            val batchModifyRequest = com.google.api.services.gmail.model.BatchModifyMessagesRequest()
                .setIds(emailIds)
                .setRemoveLabelIds(listOf(labelIdToRemove))

            service.users().messages().batchModify("me", batchModifyRequest).execute()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun moveEmailsToLabel(
        emailIds: List<String>,
        targetLabelId: String,
        currentLabelId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val service = gmailService ?: initializeGmailService()
                ?: return@withContext Result.failure(Exception("Not authenticated"))

            val batchModifyRequest = com.google.api.services.gmail.model.BatchModifyMessagesRequest()
                .setIds(emailIds)
                .setAddLabelIds(listOf(targetLabelId))
                .setRemoveLabelIds(listOf(currentLabelId))

            service.users().messages()
                .batchModify("me", batchModifyRequest)
                .execute()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
