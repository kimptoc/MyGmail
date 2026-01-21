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

class RecentLabelsManager(private val context: Context) {

    companion object {
        private val RECENT_LABELS_KEY = stringPreferencesKey("recent_labels")
        private const val MAX_RECENT_LABELS = 5
        private const val SEPARATOR = ","
    }

    /**
     * Get the list of recent label IDs as a Flow
     */
    val recentLabelIds: Flow<List<String>> = context.dataStore.data
        .map { preferences ->
            val recentLabelsString = preferences[RECENT_LABELS_KEY] ?: ""
            if (recentLabelsString.isEmpty()) {
                emptyList()
            } else {
                recentLabelsString.split(SEPARATOR)
            }
        }

    /**
     * Add a label to the recent list. If it already exists, move it to the front.
     * Keep only the last MAX_RECENT_LABELS items.
     */
    suspend fun addRecentLabel(labelId: String) {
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
     * Clear all recent labels
     */
    suspend fun clearRecentLabels() {
        context.dataStore.edit { preferences ->
            preferences.remove(RECENT_LABELS_KEY)
        }
    }
}
