package com.mygmail.shared.model

import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable

@Serializable
data class Email(
    val id: String,
    val threadId: String,
    val subject: String,
    val from: String,
    val snippet: String,
    val receivedDate: Long,
    val isUnread: Boolean = false,
    val labelIds: List<String> = emptyList()  // New field
) {
    fun getFormattedDate(): String {
        val instant = Instant.fromEpochMilliseconds(receivedDate)
        return instant.toString().substringBefore('T')
    }

    fun getSmartFormattedDate(): String {
        val instant = Instant.fromEpochMilliseconds(receivedDate)
        val messageDateTime = instant.toLocalDateTime(TimeZone.currentSystemDefault())
        val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())

        val isToday = messageDateTime.date == now.date

        return if (isToday) {
            // Show time for today's messages.
            // Note: For a production app, this should respect the user's device settings (12/24 hour format).
            val hour = messageDateTime.hour.toString().padStart(2, '0')
            val minute = messageDateTime.minute.toString().padStart(2, '0')
            "$hour:$minute"
        } else {
            // Show date for older messages: "Jan 20"
            val month = messageDateTime.month.name.take(3).lowercase()
                .replaceFirstChar { it.uppercase() }
            val day = messageDateTime.dayOfMonth
            "$month $day"
        }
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
