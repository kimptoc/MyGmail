package com.mygmail.shared.repository

import com.mygmail.shared.model.Email
import com.mygmail.shared.model.EmailDetail
import com.mygmail.shared.model.GmailLabel
import com.mygmail.shared.model.LabelType
import com.mygmail.shared.repository.GmailRepository
import com.mygmail.shared.repository.EmailsResult
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.Json
import kotlinx.serialization.Serializable
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpMethod
import io.ktor.http.URLBuilder
import io.ktor.http.path
import io.ktor.http.takeFrom
import io.ktor.http.isSuccess

import com.mygmail.shared.model.GmailMessagesListResponse
import com.mygmail.shared.model.GmailMessage
import com.mygmail.shared.model.GmailLabelsListResponse
import com.mygmail.shared.model.MessageModifyRequest
import com.mygmail.shared.model.BatchModifyMessagesRequest
import com.mygmail.shared.model.GmailLabelApi
import com.mygmail.shared.model.MessagePart

// This will likely need to be initialized in IosDependencies and passed in
class IosGmailRepository(
    private val authRepository: AuthRepository,
    private val httpClient: HttpClient // Ktor HttpClient for making network requests
) : GmailRepository {

    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun authenticatedRequest(
        method: HttpMethod,
        pathSegments: List<String>,
        builder: HttpRequestBuilder.() -> Unit
    ): HttpResponse = withContext(Dispatchers.Default) {
        val accessToken = authRepository.getAccessToken()
            ?: throw Exception("User not authenticated")

        val url = URLBuilder("https://www.googleapis.com/gmail/v1/users/me").apply {
            path(*pathSegments.toTypedArray())
        }.build()

        httpClient.request(url) {
            this.method = method
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            builder()
        }
    }

    override suspend fun getInboxEmails(maxResults: Int): Result<List<Email>> {
        return getEmailsByLabel("INBOX", maxResults).map { it.emails }
    }

    override suspend fun getEmailsByLabel(
        labelId: String,
        maxResults: Int,
        pageToken: String?
    ): Result<EmailsResult> = withContext(Dispatchers.Default) {
        try {
            val response = authenticatedRequest(
                method = HttpMethod.Get,
                pathSegments = listOf("messages")
            ) {
                url {
                    parameters.append("maxResults", maxResults.toString())
                    parameters.append("q", "label:$labelId")
                    if (pageToken != null) {
                        parameters.append("pageToken", pageToken)
                    }
                }
            }

            if (!response.status.isSuccess()) {
                return@withContext Result.failure(Exception("Failed to fetch emails: ${response.status.description}"))
            }

            val gmailListResponse = json.decodeFromString<GmailMessagesListResponse>(response.bodyAsText())
            val messages = gmailListResponse.messages ?: emptyList()

            // Fetch full details for each message
            val emails = messages.mapNotNull { message ->
                try {
                    val messageDetailResponse = authenticatedRequest(
                        method = HttpMethod.Get,
                        pathSegments = listOf("messages", message.id)
                    ) {
                        url {
                            parameters.append("format", "metadata")
                            parameters.append("metadataHeaders", "From")
                            parameters.append("metadataHeaders", "Subject")
                            parameters.append("metadataHeaders", "Date")
                        }
                    }

                    if (!messageDetailResponse.status.isSuccess()) {
                        println("Failed to fetch message detail for ${message.id}: ${messageDetailResponse.status.description}")
                        null
                    } else {
                        val fullMessage = json.decodeFromString<GmailMessage>(messageDetailResponse.bodyAsText())
                        fullMessage.toEmail()
                    }
                } catch (e: Exception) {
                    println("Error fetching email detail for ${message.id}: ${e.message}")
                    null
                }
            }

            Result.success(EmailsResult(emails, gmailListResponse.nextPageToken))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getEmailById(emailId: String): Result<Email> {
        return getEmailDetail(emailId).map { it.toEmail() } // Assuming toEmail() will be an extension for EmailDetail
    }

    override suspend fun getEmailDetail(emailId: String): Result<EmailDetail> = withContext(Dispatchers.Default) {
        try {
            val response = authenticatedRequest(
                method = HttpMethod.Get,
                pathSegments = listOf("messages", emailId)
            ) {
                url {
                    parameters.append("format", "full")
                }
            }

            if (!response.status.isSuccess()) {
                return@withContext Result.failure(Exception("Failed to fetch email detail: ${response.status.description}"))
            }

            val gmailMessage = json.decodeFromString<GmailMessage>(response.bodyAsText())
            Result.success(gmailMessage.toEmailDetail())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getLabels(): Result<List<GmailLabel>> = withContext(Dispatchers.Default) {
        try {
            val response = authenticatedRequest(
                method = HttpMethod.Get,
                pathSegments = listOf("labels")
            ) {
                // No specific parameters for listing all labels
            }

            if (!response.status.isSuccess()) {
                return@withContext Result.failure(Exception("Failed to fetch labels: ${response.status.description}"))
            }

            val labelsListResponse = json.decodeFromString<GmailLabelsListResponse>(response.bodyAsText())
            val labels = labelsListResponse.labels?.mapNotNull { label ->
                label.toGmailLabel()
            } ?: emptyList()

            // Filter to show only relevant labels (system and user)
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

    override suspend fun markAsRead(emailId: String): Result<Unit> = withContext(Dispatchers.Default) {
        try {
            val modifyRequest = MessageModifyRequest(removeLabelIds = listOf("UNREAD"))
            val response = authenticatedRequest(
                method = HttpMethod.Post,
                pathSegments = listOf("messages", emailId, "modify")
            ) {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(MessageModifyRequest.serializer(), modifyRequest))
            }

            if (!response.status.isSuccess()) {
                return@withContext Result.failure(Exception("Failed to mark email as read: ${response.status.description}"))
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeLabelFromEmails(
        emailIds: List<String>,
        labelIdToRemove: String
    ): Result<Unit> = withContext(Dispatchers.Default) {
        try {
            val batchModifyRequest = BatchModifyMessagesRequest(
                ids = emailIds,
                removeLabelIds = listOf(labelIdToRemove)
            )
            val response = authenticatedRequest(
                method = HttpMethod.Post,
                pathSegments = listOf("messages", "batchModify")
            ) {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(BatchModifyMessagesRequest.serializer(), batchModifyRequest))
            }

            if (!response.status.isSuccess()) {
                return@withContext Result.failure(Exception("Failed to remove label from emails: ${response.status.description}"))
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun moveEmailsToLabel(
        emailIds: List<String>,
        targetLabelId: String,
        currentLabelId: String
    ): Result<Unit> = withContext(Dispatchers.Default) {
        try {
            val batchModifyRequest = BatchModifyMessagesRequest(
                ids = emailIds,
                addLabelIds = listOf(targetLabelId),
                removeLabelIds = listOf(currentLabelId)
            )
            val response = authenticatedRequest(
                method = HttpMethod.Post,
                pathSegments = listOf("messages", "batchModify")
            ) {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(BatchModifyMessagesRequest.serializer(), batchModifyRequest))
            }

            if (!response.status.isSuccess()) {
                return@withContext Result.failure(Exception("Failed to move emails: ${response.status.description}"))
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

fun GmailMessage.toEmail(): Email {
    val headers = payload?.headers ?: emptyList()
    val from = headers.find { it.name.equals("From", ignoreCase = true) }?.value ?: "Unknown"
    val subject = headers.find { it.name.equals("Subject", ignoreCase = true) }?.value ?: "(No Subject)"

    return Email(
        id = id,
        threadId = threadId,
        subject = subject,
        from = from,
        snippet = snippet ?: "",
        receivedDate = internalDate ?: 0L,
        isUnread = labelIds?.contains("UNREAD") == true,
        labelIds = labelIds ?: emptyList()
    )
}

fun GmailMessage.toEmailDetail(): EmailDetail {
    val headers = payload?.headers ?: emptyList()
    val from = headers.find { it.name.equals("From", ignoreCase = true) }?.value ?: "Unknown"
    val to = headers.find { it.name.equals("To", ignoreCase = true) }?.value ?: ""
    val cc = headers.find { it.name.equals("Cc", ignoreCase = true) }?.value
    val bcc = headers.find { it.name.equals("Bcc", ignoreCase = true) }?.value
    val subject = headers.find { it.name.equals("Subject", ignoreCase = true) }?.value ?: "(No Subject)"

    var htmlBody: String? = null
    var plainTextBody: String? = null

    fun parseParts(parts: List<MessagePart>?) {
        parts?.forEach { part ->
            when (part.mimeType) {
                "text/html" -> {
                    part.body?.data?.let { data ->
                        htmlBody = ""
                    }
                }
                "text/plain" -> {
                    part.body?.data?.let { data ->
                        plainTextBody = ""
                    }
                }
                "multipart/alternative", "multipart/mixed" -> {
                    parseParts(part.parts)
                }
            }
        }
    }

    if (payload?.body?.data != null) {
        plainTextBody = ""
    } else {
        parseParts(payload?.parts)
    }

    return EmailDetail(
        id = id,
        threadId = threadId,
        subject = subject,
        from = from,
        to = to,
        cc = cc,
        bcc = bcc,
        receivedDate = internalDate ?: 0L,
        htmlBody = htmlBody,
        plainTextBody = plainTextBody,
        labelIds = labelIds ?: emptyList(),
        isUnread = labelIds?.contains("UNREAD") == true
    )
}

fun GmailLabelApi.toGmailLabel(): GmailLabel? {
    if (id == null || name == null || type == null) return null
    return GmailLabel(
        id = id,
        name = name,
        type = when (type) {
            "system" -> LabelType.SYSTEM
            "user" -> LabelType.USER
            else -> LabelType.SYSTEM // Default for unknown types
        },
        backgroundColor = color?.backgroundColor,
        textColor = color?.textColor
    )
}

fun EmailDetail.toEmail(): Email {
    return Email(
        id = id,
        threadId = threadId,
        subject = subject,
        from = from,
        snippet = "",
        receivedDate = receivedDate,
        isUnread = isUnread,
        labelIds = labelIds
    )
}
