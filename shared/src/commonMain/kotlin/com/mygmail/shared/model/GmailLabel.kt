package com.mygmail.shared.model

import kotlinx.serialization.Serializable

@Serializable
data class GmailLabel(
    val id: String,
    val name: String,
    val type: LabelType = LabelType.USER
) {
    companion object {
        // Common system labels
        val INBOX = GmailLabel("INBOX", "Inbox", LabelType.SYSTEM)
        val SENT = GmailLabel("SENT", "Sent", LabelType.SYSTEM)
        val DRAFTS = GmailLabel("DRAFT", "Drafts", LabelType.SYSTEM)
        val TRASH = GmailLabel("TRASH", "Trash", LabelType.SYSTEM)
        val SPAM = GmailLabel("SPAM", "Spam", LabelType.SYSTEM)
        val STARRED = GmailLabel("STARRED", "Starred", LabelType.SYSTEM)
        val IMPORTANT = GmailLabel("IMPORTANT", "Important", LabelType.SYSTEM)
        val UNREAD = GmailLabel("UNREAD", "Unread", LabelType.SYSTEM)

        fun getSystemLabels() = listOf(
            INBOX, SENT, DRAFTS, STARRED, IMPORTANT, TRASH, SPAM
        )
    }
}

@Serializable
enum class LabelType {
    SYSTEM,
    USER
}
