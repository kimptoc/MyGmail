package com.mygmail.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mygmail.app.BuildConfig
import com.mygmail.app.EmailListState
import com.mygmail.app.LabelsState
import com.mygmail.app.R
import com.mygmail.shared.model.Email
import com.mygmail.shared.model.GmailLabel
import kotlinx.coroutines.launch
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.filled.LabelOff

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InboxScreen(
    emailListState: EmailListState,
    labelsState: LabelsState,
    currentLabel: GmailLabel,
    recentLabelIds: List<String>,
    userEmail: String,
    selectedEmailIds: Set<String>,
    showMoveDialog: Boolean,
    recentMoveLabelIds: List<String>,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit,
    onLabelSelected: (GmailLabel) -> Unit,
    onEmailClick: (String) -> Unit,
    onLoadMore: () -> Unit,
    onToggleEmailSelection: (String) -> Unit,
    onSelectAllEmails: () -> Unit,
    onClearEmailSelections: () -> Unit,
    onRemoveLabelFromSelectedEmails: () -> Unit,
    onShowMoveDialog: () -> Unit,
    onDismissMoveDialog: () -> Unit,
    onMoveToFolder: (GmailLabel) -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val isSelectionMode = selectedEmailIds.isNotEmpty()

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                NavigationDrawerContent(
                    labelsState = labelsState,
                    currentLabel = currentLabel,
                    recentLabelIds = recentLabelIds,
                    userEmail = userEmail,
                    onLabelSelected = { label ->
                        onLabelSelected(label)
                        scope.launch {
                            drawerState.close()
                        }
                    },
                    onSignOut = {
                        onSignOut()
                        scope.launch {
                            drawerState.close()
                        }
                    }
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                if (isSelectionMode) {
                    SelectionTopAppBar(
                        selectedCount = selectedEmailIds.size,
                        onClearSelections = onClearEmailSelections,
                        onSelectAll = onSelectAllEmails,
                        onRemoveLabel = onRemoveLabelFromSelectedEmails,
                        onMoveToFolder = onShowMoveDialog
                    )
                } else {
                    TopAppBar(
                        title = { Text(currentLabel.name) },
                        navigationIcon = {
                            IconButton(onClick = {
                                scope.launch {
                                    drawerState.open()
                                }
                            }) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "Menu"
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = onRefresh) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Refresh"
                                )
                            }
                        }
                    )
                }
            }
        ) { paddingValues ->
            when (emailListState) {
                is EmailListState.Loading -> {
                    LoadingView(modifier = Modifier.padding(paddingValues))
                }
                is EmailListState.Success -> {
                    if (emailListState.emails.isEmpty()) {
                        EmptyView(modifier = Modifier.padding(paddingValues))
                    } else {
                        val allLabels = (labelsState as? LabelsState.Success)?.labels ?: emptyList()
                        EmailList(
                            emails = emailListState.emails,
                            nextPageToken = emailListState.nextPageToken,
                            isLoadingMore = emailListState.isLoadingMore,
                            onLoadMore = onLoadMore,
                            onEmailClick = onEmailClick,
                            allLabels = allLabels,
                            modifier = Modifier.padding(paddingValues),
                            currentLabel = currentLabel,
                            selectedEmailIds = selectedEmailIds,
                            onToggleEmailSelection = onToggleEmailSelection
                        )
                    }
                }
                is EmailListState.Error -> {
                    ErrorView(
                        message = emailListState.message,
                        onRetry = onRefresh,
                        modifier = Modifier.padding(paddingValues)
                    )
                }
            }
        }
    }

    if (showMoveDialog && labelsState is LabelsState.Success) {
        FolderSelectionDialog(
            labels = labelsState.labels,
            recentLabelIds = recentMoveLabelIds,
            currentLabelId = currentLabel.id,
            onLabelSelected = { selectedLabel ->
                onMoveToFolder(selectedLabel)
            },
            onDismiss = onDismissMoveDialog
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopAppBar(
    selectedCount: Int,
    onClearSelections: () -> Unit,
    onSelectAll: () -> Unit,
    onRemoveLabel: () -> Unit,
    onMoveToFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    TopAppBar(
        title = { Text("$selectedCount selected") },
        navigationIcon = {
            IconButton(onClick = onClearSelections) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Clear selection"
                )
            }
        },
        actions = {
            // Select All button
            IconButton(onClick = onSelectAll) {
                Icon(
                    imageVector = Icons.Default.SelectAll,
                    contentDescription = "Select all"
                )
            }

            // Move to folder button
            IconButton(onClick = onMoveToFolder) {
                Icon(
                    imageVector = Icons.Default.DriveFileMove,
                    contentDescription = "Move to folder"
                )
            }

            // Existing: Remove label button
            IconButton(onClick = onRemoveLabel) {
                Icon(
                    imageVector = Icons.Default.LabelOff,
                    contentDescription = "Remove label"
                )
            }
        },
        modifier = modifier
    )
}


@Composable
private fun NavigationDrawerContent(
    labelsState: LabelsState,
    currentLabel: GmailLabel,
    recentLabelIds: List<String>,
    userEmail: String,
    onLabelSelected: (GmailLabel) -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .padding(16.dp)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.padding(vertical = 16.dp)
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = BuildConfig.BUILD_DATE,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Text(
            text = userEmail,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        Divider()

        Spacer(modifier = Modifier.height(16.dp))

        // Labels
        when (labelsState) {
            is LabelsState.Loading -> {
                CircularProgressIndicator(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(16.dp)
                )
            }
            is LabelsState.Success -> {
                // Sort all labels alphabetically
                val sortedLabels = labelsState.labels.sortedBy { it.name }

                // Separate recent labels
                val recentLabels = recentLabelIds.mapNotNull { recentId ->
                    sortedLabels.find { it.id == recentId }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f)
                ) {
                    // Show recent labels section if there are any
                    if (recentLabels.isNotEmpty()) {
                        item {
                            Text(
                                text = "Recent",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                        }
                        items(recentLabels) { label ->
                            LabelItem(
                                label = label,
                                isSelected = label.id == currentLabel.id,
                                onClick = { onLabelSelected(label) }
                            )
                        }

                        item {
                            Divider(modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }

                    // Show all labels sorted alphabetically
                    item {
                        Text(
                            text = "All Labels",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                    items(sortedLabels) { label ->
                        LabelItem(
                            label = label,
                            isSelected = label.id == currentLabel.id,
                            onClick = { onLabelSelected(label) }
                        )
                    }
                }
            }
            is LabelsState.Error -> {
                Text(
                    text = labelsState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }

        Divider()

        // Sign out
        NavigationDrawerItem(
            label = { Text(stringResource(R.string.sign_out)) },
            selected = false,
            onClick = onSignOut,
            icon = {
                Icon(
                    imageVector = Icons.Default.Logout,
                    contentDescription = null
                )
            },
            modifier = Modifier.padding(vertical = 8.dp)
        )
    }
}

@Composable
private fun LabelItem(
    label: GmailLabel,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val icon = when (label.id) {
        "INBOX" -> Icons.Default.Inbox
        "SENT" -> Icons.Default.Send
        "DRAFT" -> Icons.Default.Drafts
        "STARRED" -> Icons.Default.Star
        "TRASH" -> Icons.Default.Delete
        "SPAM" -> Icons.Default.Report
        "IMPORTANT" -> Icons.Default.Label
        else -> Icons.Default.Folder
    }

    NavigationDrawerItem(
        label = { Text(label.name) },
        selected = isSelected,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null
            )
        },
        modifier = Modifier.padding(vertical = 4.dp)
    )
}

@Composable
private fun LoadingView(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.loading),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun EmptyView(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.no_emails),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ErrorView(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onRetry) {
                Text("Retry")
            }
        }
    }
}

@Composable
private fun EmailList(
    emails: List<Email>,
    nextPageToken: String?,
    isLoadingMore: Boolean,
    onLoadMore: () -> Unit,
    onEmailClick: (String) -> Unit,
    allLabels: List<GmailLabel>,
    modifier: Modifier = Modifier,
    currentLabel: GmailLabel,
    selectedEmailIds: Set<String>,
    onToggleEmailSelection: (String) -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        items(emails) { email ->
            val isSelected = selectedEmailIds.contains(email.id)
            EmailItem(
                email = email,
                allLabels = allLabels,
                onClick = {
                    if (selectedEmailIds.isNotEmpty()) {
                        onToggleEmailSelection(email.id)
                    } else {
                        onEmailClick(email.id)
                    }
                },
                onLongClick = { onToggleEmailSelection(email.id) },
                isSelected = isSelected,
                currentLabel = currentLabel
            )
            Divider()
        }

        if (nextPageToken != null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoadingMore) {
                        CircularProgressIndicator()
                    } else {
                        Button(onClick = onLoadMore) {
                            Text("Load More")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun EmailItem(
    email: Email,
    allLabels: List<GmailLabel>,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    isSelected: Boolean,
    currentLabel: GmailLabel
) {
    val backgroundColor = if (isSelected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(backgroundColor)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
            )
        } else {
            // Avatar with first letter of sender
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = email.getFromName().firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            // Sender name
            Text(
                text = email.getFromName(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (email.isUnread) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Subject
            Text(
                text = email.subject,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (email.isUnread) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Snippet
            Text(
                text = email.snippet,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (email.labelIds.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val filteredLabelIds = email.labelIds.filter { it != currentLabel.id }
                    filteredLabelIds.take(3).forEach { labelId ->
                        val label = allLabels.find { it.id == labelId }
                        if (label != null && label.id !in listOf("UNREAD", "INBOX", "SENT")) {
                            LabelChip(label = label)
                        }
                    }

                    if (filteredLabelIds.size > 3) {
                        Text(
                            text = "+${filteredLabelIds.size - 3}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Date
        Text(
            text = email.getSmartFormattedDate(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LabelChip(label: GmailLabel) {
    val backgroundColor = label.backgroundColor?.let {
        Color(android.graphics.Color.parseColor(it))
    } ?: MaterialTheme.colorScheme.secondaryContainer

    val textColor = label.textColor?.let {
        Color(android.graphics.Color.parseColor(it))
    } ?: MaterialTheme.colorScheme.onSecondaryContainer

    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
        color = backgroundColor,
        modifier = Modifier.padding(0.dp)
    ) {
        Text(
            text = label.name,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
