# Plan for Gmail Client Modifications

This document outlines the tasks required to implement several new features and UI improvements in the Gmail client application.

## Task Breakdown

1.  **Refine Email List Label Display:**
    -   Modify the email list view (e.g., `InboxScreen.kt`) to hide the label that corresponds to the current folder being viewed. For instance, if the user is in the "Promotions" folder, the "Promotions" label should not be displayed on the email summaries in that list.

2.  **Enhance Email Detail View:**
    -   Update the email detail screen (`EmailDetailScreen.kt`) to display the email's subject as the screen title, replacing the static "EMAIL" title.
    -   In the same view, display all labels associated with the email, including the label of the folder the user came from.

3.  **Implement Multi-Select and Label Removal in Email List:**
    -   Introduce a selection mode in the email list screen, allowing users to select one or more emails (e.g., via checkboxes).
    -   Add a "Select All" button to select all emails currently loaded in the list.
    -   Create a new UI action (e.g., a button) to "Remove Label".
    -   Implement the logic so that when the "Remove Label" action is triggered, the application removes the current folder's label from all selected emails.
    -   After the label removal operation is complete, the email list must be automatically refreshed to reflect the changes.

## File Dependencies

The following files are expected to be modified:

-   `androidApp/src/main/java/com/mygmail/app/ui/InboxScreen.kt`: For multi-select UI and label display logic.
-   `androidApp/src/main/java/com/mygmail/app/ui/EmailDetailScreen.kt`: For updating the title and displaying labels.
-   `androidApp/src/main/java/com/mygmail/app/EmailViewModel.kt`: To manage selection state, handle label removal, and refresh data.
-   `shared/src/commonMain/kotlin/com/mygmail/shared/repository/GmailRepository.kt`: May require modifications or new functions to support label removal from messages.
