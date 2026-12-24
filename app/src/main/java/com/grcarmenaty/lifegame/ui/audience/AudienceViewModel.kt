package com.grcarmenaty.lifegame.ui.audience

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.grcarmenaty.lifegame.data.entities.Boon
import com.grcarmenaty.lifegame.data.entities.Daemon
import com.grcarmenaty.lifegame.data.entities.MinorQuest
import com.grcarmenaty.lifegame.domain.LifeTheme
import com.grcarmenaty.lifegame.domain.PactClosed
import com.grcarmenaty.lifegame.domain.PactRecap
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook
import com.grcarmenaty.lifegame.domain.dialogue.VoiceBook.Slot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Scene { ARRIVAL, CLOSED, WHAT_NOW, DEEPEN, NEW, FAREWELL }

data class AudienceState(
    val daemon: Daemon? = null,
    val recap: PactRecap? = null,
    val scene: Scene = Scene.ARRIVAL,
    val closed: PactClosed? = null,
    val boons: List<Boon> = emptyList(),
    /** The boon holding the wish this pact earned. */
    val wishBoonId: Long? = null,
    /** Library one-offs finished in this pact; not to be offered again. */
    val finished: Set<String> = emptySet(),
    /** Unfinished acts that go on into the next round. */
    val carried: List<MinorQuest> = emptyList(),
    val farewell: String? = null,
    /** The pact is gone or already closed: there is nothing to show. */
    val over: Boolean = false,
    val busy: Boolean = false,
) {
    val voice: VoicePreset get() = VoicePreset.fromKey(daemon?.voicePreset.orEmpty())
    val theme: LifeTheme? get() = LifeTheme.fromKey(daemon?.theme)
}

/**
 * Drives the closing of one pact. The closing itself is a single
 * transaction that already opens the next round, so every later scene
 * is optional: leaving at any point keeps the user's habits alive.
 */
class AudienceViewModel(
    private val repository: PantheonRepository,
    private val majorId: Long,
) : ViewModel() {

    private val _state = MutableStateFlow(AudienceState())
    val state: StateFlow<AudienceState> = _state

    init {
        viewModelScope.launch {
            val recap = repository.pactRecap(majorId)
            val daemon = recap?.let { repository.getDaemon(it.major.daemonId) }
            _state.update {
                if (recap == null || daemon == null || recap.major.completed) it.copy(over = true)
                else it.copy(daemon = daemon, recap = recap)
            }
        }
    }

    fun close() = once {
        val closed = repository.closePact(majorId) ?: return@once
        _state.update {
            it.copy(
                scene = Scene.CLOSED,
                closed = closed,
                wishBoonId = closed.boonId,
                boons = repository.observeBoons(closed.daemonId).first(),
                carried = repository.observeMinors(closed.nextId).first(),
                finished = repository.observeMinors(majorId).first().mapNotNull { m -> m.templateId }.toSet(),
            )
        }
    }

    fun moveWish(to: Long) = once {
        val from = _state.value.wishBoonId ?: return@once
        if (repository.moveWish(from, to)) _state.update { it.copy(wishBoonId = to) }
    }

    /** [boonName] names the boon made for this wish, if one had to be. */
    fun remember(answer: String, boonName: String) = once {
        val s = _state.value
        val title = s.closed?.title ?: return@once
        if (s.closed.boonIsUnnamed) s.closed.boonId?.let { repository.editBoon(it, boonName) }
        if (answer.isNotBlank()) repository.addEpicChapter(s.daemon!!.id, answer, heading = "Closed “$title”")
        _state.update { it.copy(scene = Scene.WHAT_NOW) }
    }

    fun goTo(scene: Scene) = _state.update { it.copy(scene = scene) }

    fun renew() = farewell(Slot.RENEW)

    fun rest() = once {
        _state.value.closed?.let { repository.restAfter(it.nextId) }
        sayFarewell(Slot.REST)
    }

    fun deepen(days: Int, keep: Set<Long>, added: List<PantheonRepository.NewMinorSpec>) = once {
        _state.value.closed?.let { repository.reshapePact(it.nextId, days, keep, added) }
        sayFarewell(Slot.DEEPEN)
    }

    fun begin(spec: PantheonRepository.NewMajorSpec, keep: Set<Long>) = once {
        _state.value.closed?.let {
            repository.reshapePact(it.nextId, spec.ripenDays, keep, spec.minors, spec.title, spec.templateId)
        }
        sayFarewell(Slot.BEGIN)
    }

    private fun farewell(slot: Slot) = once { sayFarewell(slot) }

    private fun sayFarewell(slot: Slot) = _state.update {
        it.copy(scene = Scene.FAREWELL, farewell = VoiceBook.say(it.voice, slot, majorId))
    }

    /** Ignores taps while the previous one is still being written. */
    private fun once(block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            try { block() } finally { _state.update { it.copy(busy = false) } }
        }
    }

    companion object {
        fun factory(repository: PantheonRepository, majorId: Long) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                AudienceViewModel(repository, majorId) as T
        }
    }
}
