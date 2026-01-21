package com.mygmail.shared.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

@Serializable
data class Email(
    val id: String,
    val threadId: String,
    val subject: String,
    val from: String,
    val snippet: String,
    val receivedDate: Long,
    val isUnread: Boolean = false
) {
    fun getFormattedDate(): String {
        val instant = Instant.fromEpochMilliseconds(receivedDate)
        return instant.toString().substringBefore('T')
    }

    fun getFromName(): String {
        // Extract name from "Name <email@example.com>" format
        return from.substringBefore('<').trim().ifEmpty {
            from
        }
    }

    fun getFromEmail(): String {
        // Extract email from "Name <email@example.com>" format
        return if (from.contains('<')) {
            from.substringAfter('<').substringBefore('>')
        } else {
            from
        }
    }
}
