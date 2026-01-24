package com.mygmail.shared.manager

import kotlinx.coroutines.flow.Flow

interface RecentLabelsManager {
    val recentLabelIds: Flow<List<String>>
    val recentMoveLabelIds: Flow<List<String>>

    suspend fun addRecentLabel(labelId: String)
    suspend fun addRecentMoveLabel(labelId: String)
    suspend fun clearRecentLabels()
    suspend fun clearRecentMoveLabels()
}

expect class RecentLabelsManagerFactory {
    fun create(): RecentLabelsManager
}
