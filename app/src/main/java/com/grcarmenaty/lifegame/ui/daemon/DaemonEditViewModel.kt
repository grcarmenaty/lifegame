package com.grcarmenaty.lifegame.ui.daemon

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.grcarmenaty.lifegame.data.entities.Boon
import com.grcarmenaty.lifegame.data.entities.Daemon
import com.grcarmenaty.lifegame.data.entities.DaemonState
import com.grcarmenaty.lifegame.data.entities.MajorQuest
import com.grcarmenaty.lifegame.data.entities.MinorQuest
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.ui.daily.Notice
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PactEdit(val major: MajorQuest, val acts: List<MinorQuest>, val company: Int)

data class EditState(
    val daemon: Daemon? = null,
    val pacts: List<PactEdit> = emptyList(),
    val boons: List<Boon> = emptyList(),
    val daemonState: DaemonState? = null,
)

/** Everything here saves as it changes; destructive steps can be undone. */
@OptIn(ExperimentalCoroutinesApi::class)
class DaemonEditViewModel(
    private val repository: PantheonRepository,
    private val daemonId: Long,
) : ViewModel() {

    private val pacts: Flow<List<PactEdit>> = repository.observeMajors(daemonId).flatMapLatest { all ->
        val open = all.filter { !it.completed }
        if (open.isEmpty()) flowOf(emptyList())
        else combine(
            combine(open.map { m -> repository.observeMinors(m.id).map { m to it } }) { it.toList() },
            repository.observeCompanyByMajor(daemonId),
        ) { rows, company ->
            rows.map { (m, acts) -> PactEdit(m, acts, repository.companyOf(m, company[m.id] ?: 0)) }
        }
    }

    val state: StateFlow<EditState> = combine(
        repository.observeDaemon(daemonId), pacts,
        repository.observeBoons(daemonId), repository.observeDaemonState(daemonId),
        ::EditState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EditState())

    private val _notices = MutableSharedFlow<Notice>(extraBufferCapacity = 4, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val notices: SharedFlow<Notice> = _notices

    // One writer, so quick typing can't land out of order.
    private val edits = Channel<suspend () -> Unit>(Channel.UNLIMITED)
    init {
        viewModelScope.launch { for (edit in edits) withContext(NonCancellable) { edit() } }
    }

    /** [change] is applied to the stored daemon, so edits don't overwrite each other. */
    fun edit(change: (Daemon) -> Daemon) { edits.trySend { repository.editDaemon(daemonId, change) } }

    fun saveAct(act: MinorQuest) { edits.trySend { repository.saveAct(act) } }

    fun savePact(major: MajorQuest) { edits.trySend { repository.savePact(major) } }

    fun addAct(majorId: Long, title: String, cadence: String, count: Int, days: Set<Int>) {
        edits.trySend { repository.addMinor(majorId, title.trim(), cadence, cadenceCount = count, cadenceDays = days) }
    }

    fun deleteAct(id: Long) {
        edits.trySend {
            repository.deleteMinor(id)?.let { gone ->
                _notices.emit(Notice("“${gone.title}” removed") { repository.restoreMinor(gone) })
            }
        }
    }

    fun deletePact(id: Long) {
        edits.trySend {
            repository.deleteMajor(id)?.let { gone ->
                _notices.emit(Notice("“${gone.major.title}” removed") { repository.restoreMajor(gone) })
            }
        }
    }

    fun setResting(majorId: Long, resting: Boolean) { edits.trySend { repository.setPactResting(majorId, resting) } }

    fun addBoon(text: String) { edits.trySend { repository.addBoon(daemonId, text.trim(), 0) } }

    fun editBoon(id: Long, text: String) { edits.trySend { repository.editBoon(id, text) } }

    fun deleteBoon(id: Long) {
        edits.trySend {
            repository.deleteBoon(id)?.let { gone ->
                _notices.emit(Notice("“${gone.boon.text}” removed") { repository.restoreBoon(gone) })
            }
        }
    }

    fun undo(notice: Notice) { edits.trySend { notice.undo?.invoke() } }

    fun setMessages(on: Boolean) { edits.trySend { repository.setNotificationsEnabled(daemonId, on) } }

    fun layToRest(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.layToRest(daemonId)
            onDone()
        }
    }

    fun vanish(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.vanishDaemon(daemonId)
            onDone()
        }
    }

    companion object {
        fun factory(repository: PantheonRepository, daemonId: Long) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                DaemonEditViewModel(repository, daemonId) as T
        }
    }
}
