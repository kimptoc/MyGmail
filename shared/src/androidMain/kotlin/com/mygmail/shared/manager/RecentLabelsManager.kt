package com.mygmail.shared.manager

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// Extension property to create DataStore instance
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "recent_labels")

actual class RecentLabelsManagerFactory(private val context: Context) {
    actual fun create(): RecentLabelsManager {
        return RecentLabelsManagerImpl(context)
    }
}

class RecentLabelsManagerImpl(private val context: Context) : RecentLabelsManager {

    companion object {
        private val RECENT_LABELS_KEY = stringPreferencesKey("recent_labels")
        private val RECENT_MOVE_LABELS_KEY = stringPreferencesKey("recent_move_labels")
        private const val MAX_RECENT_LABELS = 5
        private const val MAX_RECENT_MOVE_LABELS_STORAGE = 10
        private const val SEPARATOR = ","
    }

    /**
     * Get the list of recent label IDs as a Flow
     */
    override val recentLabelIds: Flow<List<String>> = context.dataStore.data
        .map { preferences ->
            val recentLabelsString = preferences[RECENT_LABELS_KEY] ?: ""
            if (recentLabelsString.isEmpty()) {
                emptyList()
            } else {
                recentLabelsString.split(SEPARATOR)
            }
        }

    /**
     * Get the list of recent move label IDs as a Flow
     */
    override val recentMoveLabelIds: Flow<List<String>> = context.dataStore.data
        .map { preferences ->
            preferences[RECENT_MOVE_LABELS_KEY]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?.take(MAX_RECENT_LABELS)
                ?: emptyList()
        }

    /**
     * Add a label to the recent list. If it already exists, move it to the front.
     * Keep only the last MAX_RECENT_LABELS items.
     */
    override suspend fun addRecentLabel(labelId: String) {
        context.dataStore.edit { preferences ->
            val currentLabelsString = preferences[RECENT_LABELS_KEY] ?: ""
            val currentLabels = if (currentLabelsString.isEmpty()) {
                emptyList()
            } else {
                currentLabelsString.split(SEPARATOR)
            }

            // Remove the label if it already exists, then add it to the front
            val updatedLabels = listOf(labelId) + currentLabels.filter { it != labelId }

            // Keep only the last MAX_RECENT_LABELS items
            val finalLabels = updatedLabels.take(MAX_RECENT_LABELS)

            preferences[RECENT_LABELS_KEY] = finalLabels.joinToString(SEPARATOR)
        }
    }

    /**
     * Add a label to the recent move list. If it already exists, move it to the front.
     * Keep only the last MAX_RECENT_MOVE_LABELS_STORAGE items to ensure 5 unique labels.
     */
    override suspend fun addRecentMoveLabel(labelId: String) {
        context.dataStore.edit { preferences ->
            val current = preferences[RECENT_MOVE_LABELS_KEY]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?: emptyList()

            // Remove if exists, add to front
            val updated = listOf(labelId) + current.filter { it != labelId }

            // Keep last 10 to ensure 5 unique after filtering
            preferences[RECENT_MOVE_LABELS_KEY] = updated.take(MAX_RECENT_MOVE_LABELS_STORAGE).joinToString(",")
        }
    }

    /**
     * Clear all recent labels
     */
    override suspend fun clearRecentLabels() {
        context.dataStore.edit { preferences ->
            preferences.remove(RECENT_LABELS_KEY)
        }
    }

    /**
     * Clear all recent move labels
     */
    override suspend fun clearRecentMoveLabels() {
        context.dataStore.edit { preferences ->
            preferences.remove(RECENT_MOVE_LABELS_KEY)
        }
    }
}