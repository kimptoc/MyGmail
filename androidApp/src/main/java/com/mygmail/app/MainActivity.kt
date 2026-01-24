package com.mygmail.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mygmail.app.ui.EmailDetailScreen
import com.mygmail.app.ui.InboxScreen
import com.mygmail.app.ui.LoginScreen
import com.mygmail.shared.model.AuthState
import com.mygmail.shared.repository.AndroidAuthRepository
import com.mygmail.shared.repository.AndroidGmailRepository

class MainActivity : ComponentActivity() {

    private lateinit var authRepository: AndroidAuthRepository
    private lateinit var gmailRepository: AndroidGmailRepository
    private lateinit var recentLabelsManager: com.mygmail.shared.manager.RecentLabelsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize repositories
        val clientId = BuildConfig.GOOGLE_CLIENT_ID
        if (clientId.isEmpty()) {
            Toast.makeText(
                this,
                "Please configure GOOGLE_CLIENT_ID in local.properties",
                Toast.LENGTH_LONG
            ).show()
        }

        authRepository = AndroidAuthRepository(this, clientId)
        gmailRepository = AndroidGmailRepository(this)
        recentLabelsManager = com.mygmail.shared.manager.RecentLabelsManagerFactory(this).create()

        setContent {
            MaterialTheme {
                MyGmailApp(
                    authRepository = authRepository,
                    gmailRepository = gmailRepository,
                    recentLabelsManager = recentLabelsManager
                )
            }
        }
    }
}

@Composable
fun MyGmailApp(
    authRepository: AndroidAuthRepository,
    gmailRepository: AndroidGmailRepository,
    recentLabelsManager: com.mygmail.shared.manager.RecentLabelsManager
) {
    val viewModel: EmailViewModel = viewModel(
        factory = EmailViewModelFactory(authRepository, gmailRepository, recentLabelsManager)
    )

    val authState by viewModel.authState.collectAsState()
    val navController = rememberNavController()

    when (authState) {
        is AuthState.Unauthenticated -> {
            LoginScreen(
                googleSignInClient = authRepository.getSignInClient(),
                onSignInSuccess = {
                    authRepository.checkAndUpdateAuthState()
                },
                onSignInError = { error ->
                    // Handle error (could show a snackbar)
                }
            )
        }

        is AuthState.Loading -> {
            // Show loading screen
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        is AuthState.Authenticated -> {
            val userEmail = (authState as AuthState.Authenticated).userEmail

            LaunchedEffect(authState) {
                viewModel.loadLabels()
                viewModel.loadEmails()
            }

            NavHost(
                navController = navController,
                startDestination = "inbox"
            ) {
                composable("inbox") {
                    val emailListState by viewModel.emailListState.collectAsState()
                    val labelsState by viewModel.labelsState.collectAsState()
                    val currentLabel by viewModel.currentLabel.collectAsState()
                    val recentLabelIds by viewModel.recentLabelIds.collectAsState()
                    val selectedEmailIds by viewModel.selectedEmailIds.collectAsState()
                    val showMoveDialog by viewModel.showMoveDialog.collectAsState()
                    val recentMoveLabelIds by viewModel.recentMoveLabelIds.collectAsState()

                    InboxScreen(
                        emailListState = emailListState,
                        labelsState = labelsState,
                        currentLabel = currentLabel,
                        recentLabelIds = recentLabelIds,
                        userEmail = userEmail,
                        selectedEmailIds = selectedEmailIds,
                        showMoveDialog = showMoveDialog,
                        recentMoveLabelIds = recentMoveLabelIds,
                        onRefresh = { viewModel.loadEmails() },
                        onSignOut = { viewModel.signOut() },
                        onLabelSelected = { label -> viewModel.selectLabel(label) },
                        onEmailClick = { emailId ->
                            if (selectedEmailIds.isNotEmpty()) {
                                viewModel.toggleEmailSelection(emailId)
                            } else {
                                viewModel.loadEmailDetail(emailId)
                                navController.navigate("detail/$emailId")
                            }
                        },
                        onLoadMore = { viewModel.loadMoreEmails() },
                        onToggleEmailSelection = { emailId -> viewModel.toggleEmailSelection(emailId) },
                        onSelectAllEmails = { viewModel.selectAllEmails() },
                        onClearEmailSelections = { viewModel.clearEmailSelections() },
                        onRemoveLabelFromSelectedEmails = { viewModel.removeLabelFromSelectedEmails() },
                        onShowMoveDialog = { viewModel.showMoveToFolderDialog() },
                        onDismissMoveDialog = { viewModel.dismissMoveToFolderDialog() },
                        onMoveToFolder = { label -> viewModel.moveSelectedEmailsToLabel(label) }
                    )
                }

                composable("detail/{emailId}") { backStackEntry ->
                    val emailDetailState by viewModel.emailDetailState.collectAsState()
                    val labelsState by viewModel.labelsState.collectAsState()
                    val currentLabel by viewModel.currentLabel.collectAsState()
                    val showDetailMoveDialog by viewModel.showDetailMoveDialog.collectAsState()
                    val recentMoveLabelIds by viewModel.recentMoveLabelIds.collectAsState()

                    EmailDetailScreen(
                        emailDetailState = emailDetailState,
                        labelsState = labelsState,
                        currentLabelId = currentLabel.id,
                        showMoveDialog = showDetailMoveDialog,
                        recentMoveLabelIds = recentMoveLabelIds,
                        onBack = {
                            viewModel.clearEmailDetail()
                            navController.popBackStack()
                        },
                        onRemoveLabel = { emailId ->
                            viewModel.removeLabelFromEmail(emailId, currentLabel.id)
                            navController.popBackStack()
                        },
                        onShowMoveDialog = { viewModel.showDetailMoveDialog() },
                        onDismissMoveDialog = { viewModel.dismissDetailMoveDialog() },
                        onMoveToLabel = { emailId, label ->
                            viewModel.moveEmailToLabel(emailId, currentLabel.id, label)
                            navController.popBackStack()
                        }
                    )
                }
            }
        }

        is AuthState.Error -> {
            // Show error screen
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(text = (authState as AuthState.Error).message)
            }
        }
    }
}
