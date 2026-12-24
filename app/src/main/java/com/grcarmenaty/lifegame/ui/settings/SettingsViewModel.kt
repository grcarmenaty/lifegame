package com.grcarmenaty.lifegame.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.grcarmenaty.lifegame.domain.BackupCheck
import com.grcarmenaty.lifegame.domain.ImportResult
import com.grcarmenaty.lifegame.domain.PantheonBackup
import com.grcarmenaty.lifegame.domain.PantheonRepository
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * Orchestrates export / import / reset. The actual file I/O lives in the
 * UI layer because it needs `ContentResolver` (Context) — the VM stays
 * Context-free by taking suspend lambdas for reading and writing.
 */
class SettingsViewModel(
    private val repository: PantheonRepository,
    private val appVersion: String,
) : ViewModel() {

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    fun export(write: suspend (String) -> Unit) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val json = repository.exportToJson(appVersion)
                write(json)
                _status.value = "Pantheon exported."
            } catch (e: Exception) {
                _status.value = "Export failed: ${e.localizedMessage ?: e.javaClass.simpleName}"
            } finally {
                _busy.value = false
            }
        }
    }

    /** A backup that has been read and is waiting for a yes. */
    data class PendingImport(val json: String, val summary: String)

    private val _pendingImport = MutableStateFlow<PendingImport?>(null)
    val pendingImport: StateFlow<PendingImport?> = _pendingImport

    /** Read the chosen file and describe it. Changes nothing yet. */
    fun prepareImport(read: suspend () -> String) {
        viewModelScope.launch {
            _busy.value = true
            try {
                val json = read()
                when (val check = repository.inspectBackup(json)) {
                    is BackupCheck.Unreadable -> _status.value = check.message
                    is BackupCheck.Readable ->
                        _pendingImport.value = PendingImport(json, describe(check.backup))
                }
            } catch (e: Exception) {
                _status.value = "Couldn't read that file: ${e.localizedMessage ?: e.javaClass.simpleName}"
            } finally {
                _busy.value = false
            }
        }
    }

    fun cancelImport() { _pendingImport.value = null }

    /**
     * Load the pending backup. The current pantheon is written aside
     * first ([stageCopy]); if that fails nothing happens. It replaces the
     * previous copy ([keepCopy]) only once the import has worked, so a
     * failed import can't cost the user their last good one.
     */
    fun confirmImport(stageCopy: suspend (String) -> Unit, keepCopy: suspend () -> Unit) {
        val pending = _pendingImport.value ?: return
        _pendingImport.value = null
        viewModelScope.launch {
            _busy.value = true
            try {
                stageCopy(repository.exportToJson(appVersion))
                _status.value = when (val result = repository.importFromJson(pending.json)) {
                    is ImportResult.Error -> result.message
                    is ImportResult.Success -> {
                        val kept = runCatching { keepCopy() }.isSuccess
                        "Imported ${count(result.daemonCount, "daemon")}. " +
                            if (kept) "Your previous pantheon was kept as a copy."
                            else "Your previous pantheon could not be kept as a copy."
                    }
                }
            } catch (e: Exception) {
                _status.value = "Nothing was imported: ${e.localizedMessage ?: e.javaClass.simpleName}"
            } finally {
                _busy.value = false
            }
        }
    }

    private fun describe(backup: PantheonBackup): String {
        val date = SimpleDateFormat("d MMMM yyyy", Locale.ENGLISH).format(Date(backup.exportedAt))
        val names = backup.daemons.map { it.daemon.name }
        val shown = names.take(4).joinToString(", ") + if (names.size > 4) " and ${names.size - 4} more" else ""
        return if (names.isEmpty()) "Saved on $date. It holds no daemons."
        else "Saved on $date. It holds ${count(names.size, "daemon")}: $shown."
    }

    private fun count(n: Int, noun: String) = if (n == 1) "1 $noun" else "$n ${noun}s"

    fun reset() {
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.reset()
                _status.value = "Pantheon reset."
            } catch (e: Exception) {
                _status.value = "Reset failed: ${e.localizedMessage ?: e.javaClass.simpleName}"
            } finally {
                _busy.value = false
            }
        }
    }

    fun acknowledgeStatus() { _status.value = null }

    companion object {
        fun factory(repository: PantheonRepository, appVersion: String) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    SettingsViewModel(repository, appVersion) as T
            }
    }
}
