package com.mygmail.shared.model

import kotlinx.serialization.Serializable

@Serializable
data class EmailDetail(
    val id: String,
    val threadId: String,
    val subject: String,
    val from: String,
    val to: String,
    val cc: String? = null,
    val bcc: String? = null,
    val receivedDate: Long,
    val htmlBody: String?,
    val plainTextBody: String?,
    val labelIds: List<String> = emptyList(),
    val isUnread: Boolean = false
)
