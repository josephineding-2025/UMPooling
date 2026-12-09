package com.fopgang.umpooling.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fopgang.umpooling.coordination.AccountStorage
import com.fopgang.umpooling.notifications.NotificationPreferences
import com.fopgang.umpooling.notifications.PushPreferencesRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class AccountUiState(
    val preferences: NotificationPreferences,
    val routes: List<String>,
    val saveFailed: Boolean = false,
    val pushReady: Boolean = false,
    val pushBusy: Boolean = false,
    val pushFailed: Boolean = false,
)

/** Serialized account-scoped writes survive screen navigation and never outlive logout's graph. */
class AccountViewModel(private val storage: AccountStorage, owner: String? = null) : ViewModel() {
    private val pushRepository = owner?.let(::PushPreferencesRepository)
    private val mutable = MutableStateFlow(AccountUiState(storage.preferences(), storage.routes(), pushReady = owner == null))
    val state = mutable.asStateFlow()
    private val writes = Mutex()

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
    fun saveRoutes(routes: List<String>) = save {
        storage.saveRoutes(routes)
        mutable.update { it.copy(routes = routes) }
    }
    fun dismissError() { mutable.update { it.copy(saveFailed = false) } }
    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch {
            writes.withLock {
                try { block() }
                catch (e: CancellationException) { throw e }
                catch (_: Exception) { mutable.update { it.copy(saveFailed = true) } }
            }
        }
    }
}
