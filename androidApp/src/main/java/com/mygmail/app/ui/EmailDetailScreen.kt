package com.mygmail.app.ui

import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.mygmail.app.EmailDetailState
import com.mygmail.shared.model.GmailLabel
import com.mygmail.app.LabelsState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.LabelOff
import androidx.compose.material.icons.filled.DriveFileMove
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmailDetailScreen(
    emailDetailState: EmailDetailState,
    labelsState: LabelsState,
    currentLabelId: String,
    showMoveDialog: Boolean,
    recentMoveLabelIds: List<String>,
    onBack: () -> Unit,
    onRemoveLabel: (emailId: String) -> Unit,
    onShowMoveDialog: () -> Unit,
    onDismissMoveDialog: () -> Unit,
    onMoveToLabel: (emailId: String, GmailLabel) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val subject = (emailDetailState as? EmailDetailState.Success)
                        ?.emailDetail?.subject ?: "Email"
                    Text(subject, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, "Back")
                    }
                },
                actions = {
                    // Remove Label button
                    IconButton(onClick = {
                        (emailDetailState as? EmailDetailState.Success)?.emailDetail?.id?.let { emailId ->
                            onRemoveLabel(emailId)
                        }
                    }) {
                        Icon(Icons.Default.LabelOff, contentDescription = "Remove from folder")
                    }

                    // Move to Folder button
                    IconButton(onClick = onShowMoveDialog) {
                        Icon(Icons.Default.DriveFileMove, contentDescription = "Move to folder")
                    }
                }
            )
        }
    ) { paddingValues ->
        when (emailDetailState) {
            is EmailDetailState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            is EmailDetailState.Success -> {
                val emailDetail = emailDetailState.emailDetail
                val allLabels = (labelsState as? LabelsState.Success)?.labels ?: emptyList()

                Column(modifier = Modifier.padding(paddingValues)) {
                    // Labels
                    if (emailDetail.labelIds.isNotEmpty()) {
                        LazyRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(emailDetail.labelIds) { labelId ->
                                val label = allLabels.find { it.id == labelId }
                                if (label != null && label.id != "UNREAD") {
                                    LabelChip(label = label)
                                }
                            }
                        }
                    }

                    // Email header with full subject and metadata
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        // Full subject
                        Text(
                            text = emailDetail.subject,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )

                        // From
                        Text(
                            text = "From: ${emailDetail.from}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // To
                        Text(
                            text = "To: ${emailDetail.to}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // CC if present
                        emailDetail.cc?.let { cc ->
                            Text(
                                text = "Cc: $cc",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Date
                        val dateFormat = SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.getDefault())
                        val formattedDate = dateFormat.format(Date(emailDetail.receivedDate))
                        Text(
                            text = formattedDate,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )

                        Divider(modifier = Modifier.padding(top = 12.dp))
                    }

                    // Wrap HTML content with responsive CSS to fix word-wrapping issues
                    fun wrapWithResponsiveHtml(content: String): String {
                        return """
                            <html>
                            <head>
                                <meta name="viewport" content="width=device-width, shrink-to-fit=yes">
                                <style>
                                    body {
                                        word-wrap: break-word;
                                        overflow-wrap: break-word;
                                        max-width: 100%;
                                        padding: 8px;
                                        margin: 0;
                                    }
                                    img { max-width: 100%; height: auto; }
                                    pre { white-space: pre-wrap; word-wrap: break-word; }
                                    table { max-width: 100%; table-layout: fixed; }
                                    td, th { word-wrap: break-word; overflow-wrap: break-word; }
                                </style>
                            </head>
                            <body>$content</body>
                            </html>
                        """.trimIndent()
                    }

                    val body = emailDetail.htmlBody?.let { html ->
                        // Extract body content if full HTML document, otherwise use as-is
                        val bodyContent = if (html.contains("<body", ignoreCase = true)) {
                            val bodyStart = html.indexOf("<body", ignoreCase = true)
                            val bodyTagEnd = html.indexOf(">", bodyStart) + 1
                            val bodyEnd = html.indexOf("</body>", ignoreCase = true)
                            if (bodyEnd > bodyTagEnd) {
                                html.substring(bodyTagEnd, bodyEnd)
                            } else {
                                html
                            }
                        } else {
                            html
                        }
                        wrapWithResponsiveHtml(bodyContent)
                    } ?: emailDetail.plainTextBody?.let {
                        // Convert plain text to a basic HTML document
                        val escapedText = it
                            .replace("&", "&amp;")
                            .replace("<", "&lt;")
                            .replace(">", "&gt;")
                            .replace("\n", "<br>")
                        wrapWithResponsiveHtml("<pre>$escapedText</pre>")
                    } ?: wrapWithResponsiveHtml("No content available")

                    AndroidView(
                        factory = { context ->
                            WebView(context).apply {
                                settings.apply {
                                    javaScriptEnabled = false
                                    allowFileAccess = false
                                    allowContentAccess = false
                                    setSupportZoom(true)
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                    loadWithOverviewMode = true
                                    useWideViewPort = true
                                }

                                // Apply dark mode settings
                                if (WebViewFeature.isFeatureSupported(WebViewFeature.FORCE_DARK)) {
                                    WebSettingsCompat.setForceDark(settings, WebSettingsCompat.FORCE_DARK_AUTO)
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        url: String?
                                    ): Boolean {
                                        url?.let {
                                            try {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(it))
                                                context.startActivity(intent)
                                            } catch (e: Exception) {
                                                // Handle exception
                                            }
                                        }
                                        return true
                                    }
                                }

                                loadDataWithBaseURL(null, body, "text/html", "UTF-8", null)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            is EmailDetailState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = emailDetailState.message,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            is EmailDetailState.Idle -> {
                // Should not happen
            }
        }
    }

    if (showMoveDialog && labelsState is LabelsState.Success) {
        val emailId = (emailDetailState as? EmailDetailState.Success)?.emailDetail?.id
        if (emailId != null) {
            FolderSelectionDialog(
                labels = labelsState.labels,
                recentLabelIds = recentMoveLabelIds,
                currentLabelId = currentLabelId,
                onLabelSelected = { label -> onMoveToLabel(emailId, label) },
                onDismiss = onDismissMoveDialog
            )
        }
    }
}

@Composable
private fun LabelChip(label: GmailLabel) {
    val backgroundColor = label.backgroundColor?.let {
        androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(it))
    } ?: MaterialTheme.colorScheme.secondaryContainer

    val textColor = label.textColor?.let {
        androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(it))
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
