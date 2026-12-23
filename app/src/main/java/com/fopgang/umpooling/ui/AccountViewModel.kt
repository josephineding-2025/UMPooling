package com.fopgang.umpooling.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fopgang.umpooling.coordination.AccountStorage
import com.fopgang.umpooling.notifications.NotificationPreferences
import com.fopgang.umpooling.notifications.PushPreferencesRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

data class AccountUiState(
    val preferences: NotificationPreferences,
    val pushReady: Boolean = false,
    val pushBusy: Boolean = false,
    val pushFailed: Boolean = false,
)

/** Account-scoped notification settings; never outlive logout's graph. Saved routes live in the database (B-46). */
class AccountViewModel(private val storage: AccountStorage, owner: String? = null) : ViewModel() {
    private val pushRepository = owner?.let(::PushPreferencesRepository)
    private val mutable = MutableStateFlow(AccountUiState(storage.preferences(), pushReady = owner == null))
    val state = mutable.asStateFlow()

    init {
        refreshPushPreferences()
    }

    fun refreshPushPreferences() {
        if (pushRepository != null) syncPushPreferences(mutable.value.preferences, save = false)
    }

    fun savePreferences(preferences: NotificationPreferences) {
        if (mutable.value.pushReady) syncPushPreferences(preferences, save = true)
    }

    private fun syncPushPreferences(preferences: NotificationPreferences, save: Boolean) {
        if (mutable.value.pushBusy) return
        mutable.update { it.copy(pushBusy = true, pushFailed = false) }
        viewModelScope.launch {
            try {
                val synced = pushRepository?.sync(preferences, save) ?: preferences
                mutable.update { it.copy(preferences = synced, pushReady = true) }
                storage.savePreferences(synced)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                mutable.update { it.copy(pushFailed = true) }
            } finally {
                mutable.update { it.copy(pushBusy = false) }
            }
        }
    }
}
