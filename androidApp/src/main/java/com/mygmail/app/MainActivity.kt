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
        recentLabelsManager = com.mygmail.shared.manager.RecentLabelsManager(this)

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
    val emailListState by viewModel.emailListState.collectAsState()
    val labelsState by viewModel.labelsState.collectAsState()
    val currentLabel by viewModel.currentLabel.collectAsState()
    val recentLabelIds by viewModel.recentLabelIds.collectAsState()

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
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) {
                androidx.compose.material3.CircularProgressIndicator()
            }
        }

        is AuthState.Authenticated -> {
            val userEmail = (authState as AuthState.Authenticated).userEmail

            LaunchedEffect(authState) {
                viewModel.loadLabels()
                viewModel.loadEmails()
            }

            InboxScreen(
                emailListState = emailListState,
                labelsState = labelsState,
                currentLabel = currentLabel,
                recentLabelIds = recentLabelIds,
                userEmail = userEmail,
                onRefresh = { viewModel.loadEmails() },
                onSignOut = { viewModel.signOut() },
                onLabelSelected = { label -> viewModel.selectLabel(label) }
            )
        }

        is AuthState.Error -> {
            // Show error screen
            androidx.compose.foundation.layout.Box(
                modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) {
                androidx.compose.material3.Text(
                    text = (authState as AuthState.Error).message
                )
            }
        }
    }
}
