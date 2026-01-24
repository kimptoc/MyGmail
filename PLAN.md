# Plan: Add Build Date/Time Display (Android Only)

## Priority: HIGH
## Status: COMPLETED ✅

## Overview
Add a build date/time indicator displayed in smaller font next to the app name "MyGmail" in the left sidebar/drawer on Android.

---

## Files to Modify

1. **`androidApp/build.gradle.kts`** - Add build date/time to BuildConfig
2. **`androidApp/src/main/java/com/mygmail/app/ui/InboxScreen.kt`** - Display build date in NavigationDrawerContent

---

## Implementation Steps

### Step 1: Add BUILD_DATE to BuildConfig
In `androidApp/build.gradle.kts`, add to `defaultConfig` block after the existing `buildConfigField` for GOOGLE_CLIENT_ID:
```kotlin
buildConfigField("String", "BUILD_DATE", "\"${java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))}\"")
```

### Step 2: Update Drawer UI
In `InboxScreen.kt` `NavigationDrawerContent` (around line 232), change the app name display from:
```kotlin
Text(
    text = stringResource(R.string.app_name),
    style = MaterialTheme.typography.headlineSmall,
    modifier = Modifier.padding(vertical = 16.dp)
)
```
To:
```kotlin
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
```

Add import at top of file:
```kotlin
import com.mygmail.app.BuildConfig
```

---

## Verification

1. Run `./gradlew installDebug`
2. Open the app and tap the hamburger menu to open the drawer
3. Confirm build date appears in small gray font next to "MyGmail"
4. Rebuild and verify the date/time updates with each new build

---
---

# Plan: Add Label Actions to Email Detail Screen (Android)

## Priority: HIGH
## Status: COMPLETED ✅

## Overview
Add "Remove Label" and "Move to Other Label" actions to the email detail screen. When either action is performed, return to the list view and trigger a reload there (instead of staying on the email detail).

---

## Files to Modify

1. **`androidApp/src/main/java/com/mygmail/app/ui/EmailDetailScreen.kt`** - Add action buttons to TopAppBar
2. **`androidApp/src/main/java/com/mygmail/app/EmailViewModel.kt`** - Add single-email label methods and move dialog state
3. **`androidApp/src/main/java/com/mygmail/app/MainActivity.kt`** - Wire up new callbacks

---

## Implementation Steps

### Step 1: Add ViewModel Methods for Single-Email Label Operations

In `EmailViewModel.kt`, add new state and methods:

```kotlin
// State for showing move dialog in detail view
private val _showDetailMoveDialog = MutableStateFlow(false)
val showDetailMoveDialog: StateFlow<Boolean> = _showDetailMoveDialog.asStateFlow()

// Show/dismiss the move dialog for detail view
fun showDetailMoveDialog() {
    _showDetailMoveDialog.value = true
}

fun dismissDetailMoveDialog() {
    _showDetailMoveDialog.value = false
}

// Remove current label from single email (returns to list)
fun removeLabelFromEmail(emailId: String, labelId: String) {
    viewModelScope.launch {
        val result = gmailRepository.removeLabelFromEmails(listOf(emailId), labelId)
        result.fold(
            onSuccess = {
                // Clear detail and reload list
                clearEmailDetail()
                loadEmails()
            },
            onFailure = { /* optionally handle error */ }
        )
    }
}

// Move single email to another label (returns to list)
fun moveEmailToLabel(emailId: String, currentLabelId: String, targetLabel: GmailLabel) {
    viewModelScope.launch {
        if (targetLabel.id == currentLabelId) {
            dismissDetailMoveDialog()
            return@launch
        }

        val result = gmailRepository.moveEmailsToLabel(
            emailIds = listOf(emailId),
            targetLabelId = targetLabel.id,
            currentLabelId = currentLabelId
        )

        result.fold(
            onSuccess = {
                recentLabelsManager.addRecentMoveLabel(targetLabel.id)
                // Clear detail and reload list
                clearEmailDetail()
                loadEmails()
                dismissDetailMoveDialog()
            },
            onFailure = {
                dismissDetailMoveDialog()
            }
        )
    }
}
```

### Step 2: Update EmailDetailScreen with Action Buttons

In `EmailDetailScreen.kt`, modify the TopAppBar to add action buttons:

```kotlin
@Composable
fun EmailDetailScreen(
    emailDetailState: EmailDetailState,
    labelsState: LabelsState,
    currentLabelId: String,                    // NEW: Current folder being viewed
    showMoveDialog: Boolean,                   // NEW: Move dialog state
    recentMoveLabelIds: List<String>,          // NEW: Recent labels for move dialog
    onBack: () -> Unit,
    onRemoveLabel: (emailId: String) -> Unit,  // NEW: Remove current label
    onShowMoveDialog: () -> Unit,              // NEW: Show move dialog
    onDismissMoveDialog: () -> Unit,           // NEW: Dismiss move dialog
    onMoveToLabel: (emailId: String, GmailLabel) -> Unit  // NEW: Perform move
) {
    // ... existing code ...

    TopAppBar(
        title = { /* existing title */ },
        navigationIcon = { /* existing back button */ },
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

    // Add FolderSelectionDialog at end of composable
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
```

### Step 3: Wire Up in MainActivity with Navigation

In `MainActivity.kt`, update the callbacks to navigate back after the action completes:

```kotlin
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
            navController.popBackStack()  // Navigate back to list
        },
        onShowMoveDialog = { viewModel.showDetailMoveDialog() },
        onDismissMoveDialog = { viewModel.dismissDetailMoveDialog() },
        onMoveToLabel = { emailId, label ->
            viewModel.moveEmailToLabel(emailId, currentLabel.id, label)
            navController.popBackStack()  // Navigate back to list
        }
    )
}
```

### Step 4: Add Import for FolderSelectionDialog

In `EmailDetailScreen.kt`, add import:
```kotlin
import com.mygmail.app.ui.FolderSelectionDialog
```

---

## Verification

1. Run `./gradlew installDebug`
2. Open an email from a label/folder
3. Tap the "Remove from folder" button (LabelOff icon) in the top bar
   - Verify you return to the list view
   - Verify the list reloads
   - Verify the email is no longer in the list (label was removed)
4. Open another email, tap the "Move to folder" button (DriveFileMove icon)
   - Verify the folder selection dialog appears
   - Select a different folder
   - Verify you return to the list view
   - Verify the list reloads
   - Verify the email is no longer in the current folder's list

---
---

# Plan: Add Move to Folder Action for Selected Emails

## Overview
Add a new action that allows users to move selected emails to a different folder/label. When triggered, display a dialog showing available folders with the last 5 recently used folders at the top, sorted alphabetically within each section.

---

## Step 1: Create Folder Selection Dialog UI Component

**File to create:** `androidApp/src/main/java/com/mygmail/app/ui/FolderSelectionDialog.kt`

**Requirements:**
- Create a `@Composable` function `FolderSelectionDialog`
- Display as a bottom sheet or dialog with:
  - Title: "Move to folder"
  - Search bar for filtering folders (optional for MVP)
  - Two sections:
    - "Recently Used" - Last 5 folders (if available)
    - "All Folders" - All available folders
  - Each folder item shows:
    - Folder icon with color (if available)
    - Folder name
    - Click handler for selection
  - Bottom action buttons:
    - "Cancel" button (dismiss without action)
    - Optional: "Create new folder" button (future enhancement)

**Parameters:**
```kotlin
@Composable
fun FolderSelectionDialog(
    labels: List<GmailLabel>,
    recentLabelIds: List<String>,
    currentLabelId: String?,
    onLabelSelected: (GmailLabel) -> Unit,
    onDismiss: () -> Unit
)
```

**Sorting Logic:**
- Recently Used section: Sort by most recently accessed (already ordered by RecentLabelsManager)
- All Folders section: Sort alphabetically by name
- Exclude current label from the list (can't move to same folder)
- Consider filtering out system labels that don't make sense (e.g., STARRED, IMPORTANT)

---

## Step 2: Update RecentLabelsManager for Move Actions

**File to modify:** `shared/src/androidMain/kotlin/com/mygmail/shared/manager/RecentLabelsManager.kt`

**Requirements:**
- Add new method: `addRecentMoveLabel(labelId: String)`
- This is separate from view tracking to distinguish between viewing a label and moving emails to it
- Consider storing last 10 move operations to ensure 5 unique labels (in case of duplicates)
- Persist using DataStore with key: `RECENT_MOVE_LABELS_KEY`
- Return flow: `val recentMoveLabelIds: Flow<List<String>>`

**Implementation details:**
```kotlin
suspend fun addRecentMoveLabel(labelId: String) {
    dataStore.edit { preferences ->
        val current = preferences[RECENT_MOVE_LABELS_KEY]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?: emptyList()

        // Remove if exists, add to front
        val updated = listOf(labelId) + current.filter { it != labelId }

        // Keep last 10 to ensure 5 unique after filtering
        preferences[RECENT_MOVE_LABELS_KEY] = updated.take(10).joinToString(",")
    }
}

val recentMoveLabelIds: Flow<List<String>> = dataStore.data
    .map { preferences ->
        preferences[RECENT_MOVE_LABELS_KEY]
            ?.split(",")
            ?.filter { it.isNotBlank() }
            ?.take(5)
            ?: emptyList()
    }
```

---

## Step 3: Add Repository Method for Moving Emails

**File to modify:** `shared/src/commonMain/kotlin/com/mygmail/shared/repository/GmailRepository.kt`

**Add interface method:**
```kotlin
suspend fun moveEmailsToLabel(emailIds: List<String>, targetLabelId: String, currentLabelId: String): Result<Unit>
```

**File to modify:** `shared/src/androidMain/kotlin/com/mygmail/shared/repository/AndroidGmailRepository.kt`

**Implementation:**
```kotlin
override suspend fun moveEmailsToLabel(
    emailIds: List<String>,
    targetLabelId: String,
    currentLabelId: String
): Result<Unit> = withContext(Dispatchers.IO) {
    try {
        val service = getGmailService()

        val batchModifyRequest = BatchModifyMessagesRequest()
            .setIds(emailIds)
            .setAddLabelIds(listOf(targetLabelId))
            .setRemoveLabelIds(listOf(currentLabelId))

        service.users().messages()
            .batchModify("me", batchModifyRequest)
            .execute()

        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }
}
```

**Note:** This performs a batch modify that:
1. Adds the target label to all selected emails
2. Removes the current label from all selected emails
3. Effectively "moves" emails in Gmail's label-based system

---

## Step 4: Add ViewModel State and Methods

**File to modify:** `androidApp/src/main/java/com/mygmail/app/EmailViewModel.kt`

**Add state for dialog:**
```kotlin
private val _showMoveDialog = MutableStateFlow(false)
val showMoveDialog: StateFlow<Boolean> = _showMoveDialog.asStateFlow()

private val _recentMoveLabelIds = MutableStateFlow<List<String>>(emptyList())
val recentMoveLabelIds: StateFlow<List<String>> = _recentMoveLabelIds.asStateFlow()
```

**Add methods:**
```kotlin
// Show the move dialog
fun showMoveToFolderDialog() {
    _showMoveDialog.value = true
}

// Dismiss the move dialog
fun dismissMoveToFolderDialog() {
    _showMoveDialog.value = false
}

// Perform the move operation
fun moveSelectedEmailsToLabel(targetLabel: GmailLabel) {
    viewModelScope.launch {
        val selectedIds = _selectedEmailIds.value.toList()
        val currentLabelId = _currentLabel.value.id

        if (selectedIds.isEmpty() || targetLabel.id == currentLabelId) {
            dismissMoveToFolderDialog()
            return@launch
        }

        // Show loading state (optional)
        _emailListState.value = EmailListState.Success(
            emails = (_emailListState.value as? EmailListState.Success)?.emails ?: emptyList(),
            nextPageToken = (_emailListState.value as? EmailListState.Success)?.nextPageToken,
            isLoadingMore = true
        )

        // Perform the move
        val result = gmailRepository.moveEmailsToLabel(
            emailIds = selectedIds,
            targetLabelId = targetLabel.id,
            currentLabelId = currentLabelId
        )

        when (result) {
            is Result.Success -> {
                // Track this label as recently used for moves
                recentLabelsManager.addRecentMoveLabel(targetLabel.id)

                // Clear selections
                clearEmailSelections()

                // Refresh email list
                loadEmails()

                // Dismiss dialog
                dismissMoveToFolderDialog()
            }
            is Result.Error -> {
                // Handle error (show snackbar, etc.)
                _emailListState.value = EmailListState.Error(
                    result.exception.message ?: "Failed to move emails"
                )
                dismissMoveToFolderDialog()
            }
        }
    }
}
```

**Initialize recent move labels in init block:**
```kotlin
init {
    // Existing initialization...

    // Load recent move labels
    viewModelScope.launch {
        recentLabelsManager.recentMoveLabelIds.collect { labelIds ->
            _recentMoveLabelIds.value = labelIds
        }
    }
}
```

---

## Step 5: Add Move Button to Selection Top App Bar

**File to modify:** `androidApp/src/main/java/com/mygmail/app/ui/InboxScreen.kt`

**In `SelectionTopAppBar` composable (around line 166):**

Add a new IconButton for the move action:

```kotlin
@Composable
private fun SelectionTopAppBar(
    selectedCount: Int,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onRemoveLabel: () -> Unit,
    onMoveToFolder: () -> Unit,  // NEW PARAMETER
    modifier: Modifier = Modifier
) {
    TopAppBar(
        title = { Text("$selectedCount selected") },
        navigationIcon = {
            IconButton(onClick = onClearSelection) {
                Icon(Icons.Default.Close, contentDescription = "Clear selection")
            }
        },
        actions = {
            // Select All button
            IconButton(onClick = onSelectAll) {
                Icon(Icons.Default.SelectAll, contentDescription = "Select all")
            }

            // NEW: Move to folder button
            IconButton(onClick = onMoveToFolder) {
                Icon(Icons.Default.DriveFileMove, contentDescription = "Move to folder")
            }

            // Existing: Remove label button
            IconButton(onClick = onRemoveLabel) {
                Icon(Icons.Default.LabelOff, contentDescription = "Remove label")
            }
        },
        modifier = modifier
    )
}
```

**Update the calling code (around line 110):**
```kotlin
if (selectedEmailIds.isNotEmpty()) {
    SelectionTopAppBar(
        selectedCount = selectedEmailIds.size,
        onClearSelection = onClearEmailSelection,
        onSelectAll = onSelectAll,
        onRemoveLabel = onRemoveLabelFromSelected,
        onMoveToFolder = onShowMoveDialog  // NEW CALLBACK
    )
}
```

---

## Step 6: Integrate Dialog into InboxScreen

**File to modify:** `androidApp/src/main/java/com/mygmail/app/ui/InboxScreen.kt`

**Add to InboxScreen composable parameters:**
```kotlin
@Composable
fun InboxScreen(
    // ... existing parameters
    showMoveDialog: Boolean,
    recentMoveLabelIds: List<String>,
    onShowMoveDialog: () -> Unit,
    onDismissMoveDialog: () -> Unit,
    onMoveToFolder: (GmailLabel) -> Unit,
    // ... rest of parameters
)
```

**Add dialog at end of InboxScreen:**
```kotlin
// Add before closing bracket of InboxScreen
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
```

---

## Step 7: Wire Everything in MainActivity

**File to modify:** `androidApp/src/main/java/com/mygmail/app/MainActivity.kt`

**Update InboxScreen call (around line 80):**
```kotlin
InboxScreen(
    emailListState = emailListState,
    labelsState = labelsState,
    currentLabel = currentLabel,
    selectedEmailIds = selectedEmailIds,
    emailDetailState = emailDetailState,
    showMoveDialog = showMoveDialog,  // NEW
    recentMoveLabelIds = recentMoveLabelIds,  // NEW
    onEmailClick = { emailId -> emailViewModel.loadEmailDetail(emailId) },
    onBackFromDetail = { emailViewModel.clearEmailDetail() },
    onRefresh = { emailViewModel.loadEmails() },
    onLoadMore = { emailViewModel.loadMoreEmails() },
    onLabelClick = { label -> emailViewModel.selectLabel(label) },
    onToggleEmailSelection = { emailId -> emailViewModel.toggleEmailSelection(emailId) },
    onSelectAll = { emailViewModel.selectAllEmails() },
    onClearEmailSelection = { emailViewModel.clearEmailSelections() },
    onRemoveLabelFromSelected = { emailViewModel.removeLabelFromSelectedEmails() },
    onShowMoveDialog = { emailViewModel.showMoveToFolderDialog() },  // NEW
    onDismissMoveDialog = { emailViewModel.dismissMoveToFolderDialog() },  // NEW
    onMoveToFolder = { label -> emailViewModel.moveSelectedEmailsToLabel(label) }  // NEW
)
```

**Collect new state flows (around line 50):**
```kotlin
val showMoveDialog by emailViewModel.showMoveDialog.collectAsState()
val recentMoveLabelIds by emailViewModel.recentMoveLabelIds.collectAsState()
```

---

## Step 8: Testing Plan

### Unit Tests to Add:

1. **RecentLabelsManagerTest:**
   - Test `addRecentMoveLabel()` adds label to front
   - Test duplicate labels are moved to front, not duplicated
   - Test list is limited to 5 items
   - Test empty state returns empty list

2. **EmailViewModelTest:**
   - Test `showMoveToFolderDialog()` sets state to true
   - Test `dismissMoveToFolderDialog()` sets state to false
   - Test `moveSelectedEmailsToLabel()`:
     - Successfully moves emails and refreshes list
     - Clears selection after move
     - Updates recent move labels
     - Handles errors gracefully
     - Does nothing if target is same as current label

3. **AndroidGmailRepositoryTest:**
   - Test `moveEmailsToLabel()` calls Gmail API with correct parameters
   - Test batch modify includes both add and remove label operations
   - Test error handling

### Manual Testing Checklist:

- [ ] Select multiple emails
- [ ] Tap "Move to folder" button
- [ ] Dialog appears with title "Move to folder"
- [ ] Dialog shows "Recently Used" section if recent moves exist
- [ ] Dialog shows "All Folders" section sorted alphabetically
- [ ] Current label is excluded from the list
- [ ] Tap a folder → emails move and disappear from current view
- [ ] Selection is cleared after successful move
- [ ] Recent folders list updates to include moved-to folder
- [ ] Tap "Cancel" → dialog dismisses without moving
- [ ] Tap outside dialog → dialog dismisses without moving
- [ ] Error state shows appropriate message if move fails
- [ ] Works with 1 selected email
- [ ] Works with multiple selected emails
- [ ] Recent folders section shows max 5 items
- [ ] Recent folders appear in correct order (most recent first)

---
---

# Plan: Implement iOS Gmail Functionality [ON HOLD]

**Status: ON HOLD**
*The following work is currently paused. Please focus on Android features.*

## Overview
The iOS app currently only supports Google authentication (sign in/out). This plan outlines the steps to add Gmail functionality to match the Android app's features: listing emails, viewing email details, and managing labels.

---

## Current State

### ✅ Already Implemented:
- Google Sign-In authentication (IosAuthRepository.kt)
- AuthViewModel and ContentView for authentication flow
- CocoaPods integration with GoogleSignIn framework
- Shared KMP models: Email, EmailDetail, GmailLabel, AuthState
- Common repository interfaces: GmailRepository, AuthRepository

### ❌ Missing for iOS:
- iOS implementation of GmailRepository
- Email list SwiftUI view
- Email detail SwiftUI view
- Label/folder management UI
- Integration of shared models with iOS UI

---

## Step 1: Create iOS Gmail Repository

**File to create:** `shared/src/iosMain/kotlin/com/mygmail/shared/repository/IosGmailRepository.kt`

**Requirements:**
- Implement the `GmailRepository` interface for iOS
- Use iOS Gmail REST API (similar approach to Android but with iOS HTTP client)
- Options for implementation:
  - **Option A:** Use Ktor HTTP client (already in dependencies) to call Gmail REST API
  - **Option B:** Use iOS native Gmail SDK if available via CocoaPods
  - **Recommended:** Option A (Ktor) for consistency with KMP architecture

**Implementation structure:**
```kotlin
package com.mygmail.shared.repository.ios

import com.mygmail.shared.model.Email
import com.mygmail.shared.model.EmailDetail
import com.mygmail.shared.model.GmailLabel
import com.mygmail.shared.repository.EmailsResult
import com.mygmail.shared.repository.GmailRepository
import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class IosGmailRepository(
    private val accessTokenProvider: suspend () -> String?
) : GmailRepository {

    private val httpClient = HttpClient {
        // Configure Ktor client
    }

    private val json = Json {
        ignoreUnknownKeys = true
    }

    private suspend fun getAuthHeader(): String {
        val token = accessTokenProvider() ?: throw Exception("No access token")
        return "Bearer $token"
    }

    override suspend fun getInboxEmails(maxResults: Int): Result<List<Email>> {
        // Implementation similar to AndroidGmailRepository
    }

    override suspend fun getEmailsByLabel(
        labelId: String,
        maxResults: Int,
        pageToken: String?
    ): Result<EmailsResult> {
        // Implementation
    }

    override suspend fun getEmailById(emailId: String): Result<Email> {
        // Implementation
    }

    override suspend fun getLabels(): Result<List<GmailLabel>> {
        // Implementation
    }

    override suspend fun getEmailDetail(emailId: String): Result<EmailDetail> {
        // Implementation
    }

    override suspend fun markAsRead(emailId: String): Result<Unit> {
        // Implementation
    }

    override suspend fun removeLabelFromEmails(
        emailIds: List<String>,
        labelIdToRemove: String
    ): Result<Unit> {
        // Implementation
    }
}
```

**Key considerations:**
- Gmail REST API endpoints: https://gmail.googleapis.com/gmail/v1/users/me/...
- Need to parse JSON responses into shared models
- Handle OAuth token refresh if needed
- Error handling for network failures

---

## Step 2: Update IosDependencies

**File to modify:** `shared/src/iosMain/kotlin/com/mygmail/shared/IosDependencies.kt`

**Requirements:**
- Add factory method for IosGmailRepository
- Wire up dependencies between auth and gmail repositories

**Implementation:**
```kotlin
package com.mygmail.shared

import com.mygmail.shared.repository.IosAuthRepository
import com.mygmail.shared.repository.ios.IosGmailRepository
import platform.UIKit.UIViewController

object IosDependencies {
    private var authRepository: IosAuthRepository? = null
    private var gmailRepository: IosGmailRepository? = null

    fun getAuthRepository(rootViewController: UIViewController): IosAuthRepository {
        if (authRepository == null) {
            authRepository = IosAuthRepository(rootViewController)
        }
        return authRepository!!
    }

    fun getGmailRepository(): IosGmailRepository {
        if (gmailRepository == null) {
            gmailRepository = IosGmailRepository(
                accessTokenProvider = { 
                    authRepository?.getAccessToken()
                }
            )
        }
        return gmailRepository!!
    }
}
```

---

## Step 3: Create Email List ViewModel

**File to create:** `iosApp/iosApp/iosApp/EmailListViewModel.swift`

**Requirements:**
- ObservableObject to manage email list state
- Load emails from repository
- Handle loading, success, error states
- Support pagination
- Label selection

**Implementation:**
```swift
import Foundation
import shared

@MainActor
class EmailListViewModel: ObservableObject {
    @Published var emails: [Email] = []
    @Published var labels: [GmailLabel] = []
    @Published var selectedLabel: GmailLabel?
    @Published var isLoading = false
    @Published var errorMessage: String?

    private var gmailRepository: IosGmailRepository?

    func configure() {
        self.gmailRepository = IosDependencies.shared.getGmailRepository()
    }

    func loadEmails() {
        guard let repository = gmailRepository else { return }

        isLoading = true
        errorMessage = nil

        Task {
            let result = try await repository.getInboxEmails(maxResults: 20)

            // Handle result
            switch result {
            case let successResult as ResultSuccess<[Email]>:
                self.emails = successResult.value
                self.isLoading = false
            case let errorResult as ResultError:
                self.errorMessage = errorResult.exception.message
                self.isLoading = false
            default:
                break
            }
        }
    }

    func loadLabels() {
        guard let repository = gmailRepository else { return }

        Task {
            let result = try await repository.getLabels()

            // Handle result similar to loadEmails
        }
    }

    func selectLabel(_ label: GmailLabel) {
        selectedLabel = label
        // Load emails for this label
    }
}
```

---

## Step 4: Create Email List View

**File to create:** `iosApp/iosApp/iosApp/EmailListView.swift`

**Requirements:**
- SwiftUI List displaying emails
- Pull to refresh
- Navigation to email detail
- Label selector
- Error and loading states

**Implementation:**
```swift
import SwiftUI
import shared

struct EmailListView: View {
    @StateObject private var viewModel = EmailListViewModel()

    var body: some View {
        NavigationView {
            Group {
                if viewModel.isLoading && viewModel.emails.isEmpty {
                    ProgressView("Loading emails...")
                } else if let error = viewModel.errorMessage {
                    VStack {
                        Text("Error: \(error)")
                        Button("Retry") { viewModel.loadEmails() }
                    }
                } else {
                    List(viewModel.emails, id: \.id) { email in
                        NavigationLink(destination: EmailDetailView(emailId: email.id)) {
                            EmailRowView(email: email)
                        }
                    }
                    .refreshable {
                        viewModel.loadEmails()
                    }
                }
            }
            .navigationTitle(viewModel.selectedLabel?.name ?? "Inbox")
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Menu {
                        ForEach(viewModel.labels, id: \.id) {
                            label in
                            Button(label.name) { viewModel.selectLabel(label) }
                        }
                    } label: {
                        Image(systemName: "line.3.horizontal.decrease.circle")
                    }
                }
            }
        }
        .onAppear {
            viewModel.configure()
            viewModel.loadEmails()
            viewModel.loadLabels()
        }
    }
}

struct EmailRowView: View {
    let email: Email

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text(email.from)
                    .font(.subheadline)
                    .fontWeight(email.isRead ? .regular : .bold)
                Spacer()
                Text(formatDate(email.date))
                    .font(.caption)
                    .foregroundColor(.gray)
            }

            Text(email.subject)
                .font(.body)
                .fontWeight(email.isRead ? .regular : .semibold)
                .lineLimit(1)

            Text(email.snippet)
                .font(.caption)
                .foregroundColor(.gray)
                .lineLimit(2)
        }
        .padding(.vertical, 4)
    }

    private func formatDate(_ timestamp: Int64) -> String {
        let date = Date(timeIntervalSince1970: TimeInterval(timestamp / 1000))
        let formatter = RelativeDateTimeFormatter()
        formatter.unitsStyle = .abbreviated
        return formatter.localizedString(for: date, relativeTo: Date())
    }
}
```

---

## Step 5: Create Email Detail View Model

**File to create:** `iosApp/iosApp/iosApp/EmailDetailViewModel.swift`

**Requirements:**
- Load email detail by ID
- Handle loading, success, error states
- Mark as read functionality

**Implementation:**
```swift
import Foundation
import shared

@MainActor
class EmailDetailViewModel: ObservableObject {
    @Published var emailDetail: EmailDetail?
    @Published var isLoading = false
    @Published var errorMessage: String?

    private var gmailRepository: IosGmailRepository?
    private let emailId: String

    init(emailId: String) {
        self.emailId = emailId
    }

    func configure() {
        self.gmailRepository = IosDependencies.shared.getGmailRepository()
    }

    func loadEmailDetail() {
        guard let repository = gmailRepository else { return }

        isLoading = true
        errorMessage = nil

        Task {
            let result = try await repository.getEmailDetail(emailId: emailId)

            switch result {
            case let successResult as ResultSuccess<EmailDetail>:
                self.emailDetail = successResult.value
                self.isLoading = false
            case let errorResult as ResultError:
                self.errorMessage = errorResult.exception.message
                self.isLoading = false
            default:
                break
            }
        }
    }

    func markAsRead() {
        guard let repository = gmailRepository else { return }

        Task {
            _ = try await repository.markAsRead(emailId: emailId)
        }
    }
}
```

---

## Step 6: Create Email Detail View

**File to create:** `iosApp/iosApp/iosApp/EmailDetailView.swift`

**Requirements:**
- Display full email content
- Show sender, subject, date, body
- Handle HTML body (if needed)
- Mark as read when opened

**Implementation:**
```swift
import SwiftUI
import shared

struct EmailDetailView: View {
    @StateObject private var viewModel: EmailDetailViewModel

    init(emailId: String) {
        _viewModel = StateObject(wrappedValue: EmailDetailViewModel(emailId: emailId))
    }

    var body: some View {
        ScrollView {
            if viewModel.isLoading {
                ProgressView("Loading email...")
            } else if let error = viewModel.errorMessage {
                VStack {
                    Text("Error: \(error)")
                    Button("Retry") { viewModel.loadEmailDetail() }
                }
            } else if let detail = viewModel.emailDetail {
                VStack(alignment: .leading, spacing: 16) {
                    // Header
                    VStack(alignment: .leading, spacing: 8) {
                        Text(detail.subject)
                            .font(.title2)
                            .fontWeight(.bold)

                        HStack {
                            Text(detail.from)
                                .font(.subheadline)
                            Spacer()
                            Text(formatDate(detail.date))
                                .font(.caption)
                                .foregroundColor(.gray)
                        }

                        if !detail.to.isEmpty {
                            Text("To: \(detail.to.joined(separator: ", "))")
                                .font(.caption)
                                .foregroundColor(.gray)
                        }
                    }
                    .padding()

                    Divider()

                    // Body
                    Text(detail.body)
                        .font(.body)
                        .padding()
                }
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .onAppear {
            viewModel.configure()
            viewModel.loadEmailDetail()
            viewModel.markAsRead()
        }
    }

    private func formatDate(_ timestamp: Int64) -> String {
        let date = Date(timeIntervalSince1970: TimeInterval(timestamp / 1000))
        let formatter = DateFormatter()
        formatter.dateStyle = .medium
        formatter.timeStyle = .short
        return formatter.string(from: date)
    }
}
```

---

## Step 7: Update Main ContentView

**File to modify:** `iosApp/iosApp/iosApp/ContentView.swift`

**Requirements:**
- Show EmailListView after authentication
- Keep authentication flow for unauthenticated users

**Implementation:**
```swift
import SwiftUI
import shared

struct ContentView: View {
    @StateObject private var authViewModel = AuthViewModel()

    var body: some View {
        VStack {
            switch authViewModel.authState {
            case is AuthState.Authenticated:
                // User is authenticated, show email list
                EmailListView()
                    .toolbar {
                        ToolbarItem(placement: .navigationBarTrailing) {
                            Button("Sign Out", action: authViewModel.signOut)
                        }
                    }
            case is AuthState.Loading:
                ProgressView()
            default:
                // User is not authenticated, show the sign-in button
                SignInButton(action: authViewModel.signIn)
            }
        }
        .onAppear {
            // Get the root view controller to present the sign-in sheet
            if let windowScene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
               let rootViewController = windowScene.windows.first?.rootViewController {
                authViewModel.configure(rootViewController: rootViewController)
            }
        }
    }
}

// Keep existing SignInButton
struct SignInButton: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text("Sign in with Google")
                .padding()
                .background(Color.blue)
                .foregroundColor(.white)
                .cornerRadius(8)
        }
    }
}
```

---

## Step 8: Update Info.plist for Gmail API Access

**File to modify:** `iosApp/iosApp/iosApp/Info.plist`

**Requirements:**
- Add required permissions for Gmail API access
- Configure OAuth scopes if needed

**Implementation:**
```xml
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0">
<dict>
    <!-- Existing CFBundleURLTypes -->
    <key>CFBundleURLTypes</key>
    <array>
        <dict>
            <key>CFBundleTypeRole</key>
            <string>Editor</string>
            <key>CFBundleURLSchemes</key>
            <array>
                <string>com.googleusercontent.apps.767000337742-blmrmfls4ckp19j9mkfepe3vuhlp9qf1</string>
            </array>
        </dict>
    </array>

    <!-- Add network access if needed -->
    <key>NSAppTransportSecurity</key>
    <dict>
        <key>NSAllowsArbitraryLoads</key>
        <false/>
    </dict>
</dict>
</plist>
```

---

## Step 9: Update Google OAuth Scopes for iOS

**File to modify:** `shared/src/iosMain/kotlin/com/mygmail/shared/repository/IosAuthRepository.kt`

**Requirements:**
- Add Gmail API scopes to Google Sign-In configuration
- Currently only has basic profile scope

**Implementation:**
```kotlin
override suspend fun signIn(): Result<Unit> = suspendCancellableCoroutine { continuation ->
    _authState.value = AuthState.Loading

    val config = GIDConfiguration(clientID = Secrets.IOS_GOOGLE_CLIENT_ID)
    GIDSignIn.sharedInstance.configuration = config

    // Add Gmail scopes
    val additionalScopes = listOf(
        "https://www.googleapis.com/auth/gmail.readonly",
        "https://www.googleapis.com/auth/gmail.modify"
    )

    GIDSignIn.sharedInstance.signInWithPresentingViewController(
        rootViewController,
        hint = null,
        additionalScopes = additionalScopes
    ) { result, error ->
        // ... rest of implementation
    }
}
```

---

## Step 10: Testing Plan

### Unit Tests (Kotlin):
1. **IosGmailRepositoryTest:**
   - Test each repository method returns correct data
   - Test error handling for network failures
   - Test authentication token usage
   - Test JSON parsing

### Integration Tests (Swift):
1. **EmailListViewModelTest:**
   - Test loading emails updates state
   - Test error handling
   - Test label selection

2. **EmailDetailViewModelTest:**
   - Test loading email detail
   - Test mark as read

### Manual Testing Checklist:
- [ ] Sign in with Google
- [ ] See inbox email list
- [ ] Tap email to view detail
- [ ] Email marked as read when opened
- [ ] Pull to refresh updates email list
- [ ] Switch between labels/folders
- [ ] Sign out clears state
- [ ] Handle network errors gracefully
- [ ] Handle empty inbox state
- [ ] Test with real Gmail account

---

## File Summary

### Files to Create (iOS - Swift):
1. `iosApp/iosApp/iosApp/EmailListViewModel.swift`
2. `iosApp/iosApp/iosApp/EmailListView.swift`
3. `iosApp/iosApp/iosApp/EmailDetailViewModel.swift`
4. `iosApp/iosApp/iosApp/EmailDetailView.swift`

### Files to Create (Shared - Kotlin):
1. `shared/src/iosMain/kotlin/com/mygmail/shared/repository/IosGmailRepository.kt`

### Files to Modify (iOS - Swift):
1. `iosApp/iosApp/iosApp/ContentView.swift`
2. `iosApp/iosApp/iosApp/Info.plist`

### Files to Modify (Shared - Kotlin):
1. `shared/src/iosMain/kotlin/com/mygmail/shared/IosDependencies.kt`
2. `shared/src/iosMain/kotlin/com/mygmail/shared/repository/IosAuthRepository.kt`

### Dependencies to Add:
None - Ktor HTTP client already in dependencies

---

## Implementation Order

Recommended order for implementing iOS Gmail functionality:

1. **Update OAuth scopes** (Step 9) - Enable Gmail API access
2. **Create IosGmailRepository** (Step 1) - Core data layer
3. **Update IosDependencies** (Step 2) - Dependency injection
4. **Create EmailListViewModel** (Step 3) - State management for list
5. **Create EmailListView** (Step 4) - UI for email list
6. **Create EmailDetailViewModel** (Step 5) - State management for detail
7. **Create EmailDetailView** (Step 6) - UI for email detail
8. **Update ContentView** (Step 7) - Wire everything together
9. **Update Info.plist** (Step 8) - Required permissions
10. **Test** (Step 10) - Verify functionality end-to-end

---

## Estimated Effort

- **IosGmailRepository implementation:** 3-4 hours (includes Gmail REST API integration)
- **EmailListViewModel + EmailListView:** 2-3 hours
- **EmailDetailViewModel + EmailDetailView:** 1-2 hours
- **OAuth scope updates:** 30 minutes
- **IosDependencies updates:** 30 minutes
- **ContentView integration:** 30 minutes
- **Testing and debugging:** 2-3 hours

**Total:** 10-14 hours

---

## Additional Features (Future Enhancements)

After basic functionality is working, consider adding:

1. **Batch operations:**
   - Select multiple emails
   - Mark as read/unread
   - Move to label/folder
   - Delete

2. **Search:**
   - Search emails by subject, sender, content

3. **Compose/Reply:**
   - Write new emails
   - Reply to emails
   - Forward emails

4. **Offline support:**
   - Cache emails locally
   - Sync when online

5. **Push notifications:**
   - Notify on new emails

6. **Attachments:**
   - View attachments
   - Download attachments

---

## Notes

- The iOS implementation should mirror the Android functionality for consistency
- Use Ktor HTTP client for network calls to maintain KMP architecture
- Gmail REST API documentation: https://developers.google.com/gmail/api
- Consider using Swift Concurrency (async/await) for cleaner async code
- SwiftUI's `@Published` and `ObservableObject` work well with Kotlin's Flow/StateFlow patterns
- Test with real Gmail data, not just mock data
- Handle rate limiting from Gmail API
- Consider pagination for large inboxes