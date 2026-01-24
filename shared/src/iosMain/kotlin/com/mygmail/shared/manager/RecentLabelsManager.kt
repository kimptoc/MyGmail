package com.mygmail.shared.manager

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import platform.Foundation.NSUserDefaults
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

actual class RecentLabelsManagerFactory {
    actual fun create(): RecentLabelsManager {
        return IosRecentLabelsManager()
    }
}

class IosRecentLabelsManager : RecentLabelsManager {
    private val userDefaults = NSUserDefaults.standardUserDefaults

    companion object {
        private const val RECENT_LABELS_KEY = "recent_labels"
        private const val RECENT_MOVE_LABELS_KEY = "recent_move_labels"
        private const val MAX_RECENT_LABELS = 5
        private const val MAX_RECENT_MOVE_LABELS_STORAGE = 10
    }

    private val _recentLabelIds = MutableStateFlow<List<String>>(emptyList())
    override val recentLabelIds: Flow<List<String>> = _recentLabelIds

    private val _recentMoveLabelIds = MutableStateFlow<List<String>>(emptyList())
    override val recentMoveLabelIds: Flow<List<String>> = _recentMoveLabelIds

    init {
        _recentLabelIds.value = userDefaults.stringArrayForKey(RECENT_LABELS_KEY) as? List<String> ?: emptyList()
        _recentMoveLabelIds.value = userDefaults.stringArrayForKey(RECENT_MOVE_LABELS_KEY) as? List<String> ?: emptyList()
    }

    override suspend fun addRecentLabel(labelId: String) {
        updateUserDefaults(RECENT_LABELS_KEY, labelId, MAX_RECENT_LABELS)
        _recentLabelIds.value = userDefaults.stringArrayForKey(RECENT_LABELS_KEY) as? List<String> ?: emptyList()
    }

    override suspend fun addRecentMoveLabel(labelId: String) {
        updateUserDefaults(RECENT_MOVE_LABELS_KEY, labelId, MAX_RECENT_MOVE_LABELS_STORAGE)
        _recentMoveLabelIds.value = userDefaults.stringArrayForKey(RECENT_MOVE_LABELS_KEY) as? List<String> ?: emptyList()
    }

    override suspend fun clearRecentLabels() {
        userDefaults.removeObjectForKey(RECENT_LABELS_KEY)
        _recentLabelIds.value = emptyList()
    }

    override suspend fun clearRecentMoveLabels() {
        userDefaults.removeObjectForKey(RECENT_MOVE_LABELS_KEY)
        _recentMoveLabelIds.value = emptyList()
    }

    private fun updateUserDefaults(key: String, labelId: String, maxSize: Int) {
        val currentLabels = userDefaults.stringArrayForKey(key) as? List<String> ?: emptyList()
        val updatedLabels = mutableListOf(labelId)
        updatedLabels.addAll(currentLabels.filter { it != labelId })
        val finalLabels = updatedLabels.take(maxSize)
        userDefaults.setObject(finalLabels, key)
    }
}
