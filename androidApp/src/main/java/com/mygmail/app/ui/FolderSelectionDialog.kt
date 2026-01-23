package com.mygmail.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mygmail.app.R
import com.mygmail.shared.model.GmailLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderSelectionDialog(
    labels: List<GmailLabel>,
    recentLabelIds: List<String>,
    currentLabelId: String?,
    onLabelSelected: (GmailLabel) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.move_to_folder),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            FolderSelectionContent(
                labels = labels,
                recentLabelIds = recentLabelIds,
                currentLabelId = currentLabelId,
                onLabelSelected = {
                    onLabelSelected(it)
                    onDismiss()
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}

@Composable
private fun FolderSelectionContent(
    labels: List<GmailLabel>,
    recentLabelIds: List<String>,
    currentLabelId: String?,
    onLabelSelected: (GmailLabel) -> Unit
) {
    val filteredLabels = labels.filter { it.id != currentLabelId && it.id !in listOf("STARRED", "IMPORTANT", "UNREAD") }
    val recentLabels = recentLabelIds.mapNotNull { recentId ->
        filteredLabels.find { it.id == recentId }
    }
    val allOtherLabels = filteredLabels.filter { it !in recentLabels }.sortedBy { it.name }

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        if (recentLabels.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.recently_used),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
            items(recentLabels) { label ->
                LabelItem(label = label, onClick = onLabelSelected)
            }
            item {
                Divider(modifier = Modifier.padding(vertical = 8.dp))
            }
        }

        item {
            Text(
                text = stringResource(R.string.all_folders),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        items(allOtherLabels) { label ->
            LabelItem(label = label, onClick = onLabelSelected)
        }
    }
}

@Composable
private fun LabelItem(
    label: GmailLabel,
    onClick: (GmailLabel) -> Unit
) {
    val icon = when (label.id) {
        "INBOX" -> Icons.Default.Inbox
        "SENT" -> Icons.Default.Send
        "DRAFT" -> Icons.Default.Drafts
        "TRASH" -> Icons.Default.Delete
        "SPAM" -> Icons.Default.Report
        else -> Icons.Default.Folder
    }

    val labelColor = label.backgroundColor
        ?.let { color ->
            val normalized = if (color.startsWith("#")) color else "#$color"
            runCatching { Color(android.graphics.Color.parseColor(normalized)) }.getOrNull()
        }
        ?: MaterialTheme.colorScheme.primary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = { onClick(label) })
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = labelColor,
            modifier = Modifier
                .size(24.dp)
                .padding(end = 16.dp)
        )
        Text(
            text = label.name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
    }
}
