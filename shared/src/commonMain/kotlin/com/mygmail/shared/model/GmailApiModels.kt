package com.mygmail.shared.model

import kotlinx.serialization.Serializable

// region Data Classes for Gmail API Responses and Requests
@Serializable
data class GmailMessagesListResponse(
    val messages: List<GmailMessageId>?,
    val nextPageToken: String?
)

@Serializable
data class GmailMessageId(
    val id: String,
    val threadId: String
)

@Serializable
data class GmailMessage(
    val id: String,
    val threadId: String,
    val payload: MessagePayload?,
    val snippet: String?,
    val internalDate: Long?,
    val labelIds: List<String>?
)

@Serializable
data class MessagePayload(
    val headers: List<MessageHeader>?,
    val mimeType: String?,
    val body: MessageBody?,
    val parts: List<MessagePart>?
)

@Serializable
data class MessageHeader(
    val name: String,
    val value: String
)

@Serializable
data class MessageBody(
    val size: Int,
    val data: String? // Base64url encoded string
)

@Serializable
data class MessagePart(
    val partId: String?,
    val mimeType: String?,
    val filename: String?,
    val headers: List<MessageHeader>?,
    val body: MessageBody?,
    val parts: List<MessagePart>?
)

@Serializable
data class GmailLabelsListResponse(
    val labels: List<GmailLabelApi>?
)

@Serializable
data class GmailLabelApi(
    val id: String?,
    val name: String?,
    val type: String?, // "system" or "user"
    val color: LabelColor?
)

@Serializable
data class LabelColor(
    val textColor: String?, // Hex code like #ffffff
    val backgroundColor: String? // Hex code like #000000
)

@Serializable
data class MessageModifyRequest(
    val addLabelIds: List<String>? = null,
    val removeLabelIds: List<String>? = null
)

@Serializable
data class BatchModifyMessagesRequest(
    val ids: List<String>,
    val addLabelIds: List<String>? = null,
    val removeLabelIds: List<String>? = null
)