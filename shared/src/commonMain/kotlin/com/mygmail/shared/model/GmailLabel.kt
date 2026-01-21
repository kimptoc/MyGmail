package com.mygmail.shared.model

import kotlinx.serialization.Serializable

@Serializable
data class GmailLabel(
    val id: String,
    val name: String,
    val type: LabelType = LabelType.USER,
    val backgroundColor: String? = null,  // Hex format: #RRGGBB
    val textColor: String? = null          // Hex format: #RRGGBB
) {
    companion object {
        // Add default colors for system labels.
        // Note: This is a fallback. The API should be the source of truth for colors.
        val INBOX = GmailLabel("INBOX", "Inbox", LabelType.SYSTEM, "#E8F0FE", "#1A73E8")
        val SENT = GmailLabel("SENT", "Sent", LabelType.SYSTEM, "#E8F5E9", "#1E8E3E")
        val DRAFT = GmailLabel("DRAFT", "Drafts", LabelType.SYSTEM, "#FFF4E5", "#E37400")
        val TRASH = GmailLabel("TRASH", "Trash", LabelType.SYSTEM, "#FBE8E6", "#C5221F")
        val SPAM = GmailLabel("SPAM", "Spam", LabelType.SYSTEM, "#FCE8F6", "#DB1C7A")
        val STARRED = GmailLabel("STARRED", "Starred", LabelType.SYSTEM, "#FEEFC3", "#F9AB00")
        val IMPORTANT = GmailLabel("IMPORTANT", "Important", LabelType.SYSTEM, "#FAD2CF", "#A50E0E")
        val UNREAD = GmailLabel("UNREAD", "Unread", LabelType.SYSTEM, null, null) // No specific colors for UNREAD

        fun getSystemLabels() = listOf(
            INBOX, SENT, DRAFT, STARRED, IMPORTANT, TRASH, SPAM
        )
    }
}

@Serializable
enum class LabelType {
    SYSTEM,
    USER
}
