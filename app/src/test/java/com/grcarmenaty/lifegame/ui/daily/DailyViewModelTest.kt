package com.grcarmenaty.lifegame.ui.daily

import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.grcarmenaty.lifegame.BareApplication
import com.grcarmenaty.lifegame.TestPantheon
import com.grcarmenaty.lifegame.ui.common.Mood
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
@Config(application = BareApplication::class)
class DailyViewModelTest {

    private val p = TestPantheon()

    @Before fun main() = Dispatchers.setMain(Dispatchers.Default)
    @After fun close() { Dispatchers.resetMain(); p.close() }

    private fun screen(block: suspend (DailyViewModel, suspend (suspend (DaemonDailyBlock) -> Boolean) -> DaemonDailyBlock) -> Unit) =
        runBlocking {
            val vm = DailyViewModel(p.repo) { p.now }
            val watcher = CoroutineScope(Dispatchers.Default)
            watcher.launch { vm.state.collect { } } // the screen, left open
            try {
                block(vm) { what ->
                    withTimeout(5_000) {
                        vm.state.first { s -> s.daemons.singleOrNull()?.let { what(it) } == true }.daemons.single()
                    }
                }
            } finally {
                watcher.cancel()
                // Nothing may still run when the next test swaps the dispatcher.
                vm.viewModelScope.coroutineContext.job.cancelAndJoin()
            }
        }

    private val DaemonDailyBlock.asks get() = pacts.flatMap { it.asks }
    private val DaemonDailyBlock.more get() = pacts.flatMap { it.more }

    @Test fun finished_acts_stay_until_the_day_turns_then_come_back() = screen { vm, until ->
        p.summon()
        val open = until { it.status == DayStatus.OPEN }
        val act = open.asks.single()
        vm.complete(act.minor.id)
        val done = until { it.status == DayStatus.DONE }
        assertEquals(1, done.asks.single().doneToday)

        vm.undo(act.minor.id, open.daemon.id)
        until { it.status == DayStatus.OPEN }
        vm.complete(act.minor.id)
        until { it.status == DayStatus.DONE }

        // Overnight with the app still open, then back to the foreground.
        p.moveTo(1, 8)
        vm.onResume()
        // Last night's reply must not hide the new greeting.
        until { it.status == DayStatus.OPEN && it.speech == p.state(open.daemon.id).greetingText }
    }

    @Test fun the_day_asks_for_three_and_keeps_the_rest_within_reach() = screen { vm, until ->
        p.summon(minors = List(6) { TestPantheon.daily("Act $it") })
        val start = until { it.status == DayStatus.OPEN }
        assertEquals(3, start.asks.size)
        assertEquals(3, start.more.size)
        start.asks.forEach { vm.complete(it.minor.id) }
        val done = until { it.status == DayStatus.DONE }
        assertEquals("nothing new slides in", start.asks.map { it.minor.id }.toSet(), done.asks.map { it.minor.id }.toSet())
        vm.complete(done.more.first().minor.id)
        until { it.asks.size == 4 }
    }

    @Test fun putting_everything_off_still_closes_the_day() = screen { vm, until ->
        p.summon()
        val open = until { it.status == DayStatus.OPEN }
        vm.decline(open.asks.single(), open)
        val off = until { it.status == DayStatus.LET_GO }
        assertEquals(true, off.asks.single().isDeclined)
        vm.undoDecline(off.asks.single(), off)
        until { it.status == DayStatus.OPEN }
    }

    @Test fun smaller_asks_for_words_only_once() = screen { vm, until ->
        p.summon()
        val open = until { it.status == DayStatus.OPEN }
        vm.smaller(open.asks.single(), open)
        assertEquals("Walk", vm.shrinking.value?.title)
        vm.shrink(open.asks.single(), "Shoes on", open)
        val small = until { it.asks.single().isSmall }
        assertEquals("Shoes on", small.asks.single().title)
        vm.backToFull(small.asks.single(), small)
        val full = until { !it.asks.single().isSmall }
        vm.smaller(full.asks.single(), full)
        until { it.asks.single().isSmall }
    }

    @Test fun a_mixed_day_does_not_claim_the_whole_list() = screen { vm, until ->
        p.summon(minors = List(2) { TestPantheon.daily("Act $it") })
        val open = until { it.asks.size == 2 }
        vm.decline(open.asks[0], open)
        vm.complete(open.asks[1].minor.id)
        val end = until { it.status == DayStatus.DONE }
        assertEquals(false, com.grcarmenaty.lifegame.domain.dialogue.VoiceMoments.DAY_CLOSED
            .getValue(end.voice).any { it in end.speech })
    }

    @Test fun a_return_is_one_question_and_the_rest_waits() = screen { vm, until ->
        val id = p.summon()
        until { it.status == DayStatus.OPEN }
        p.moveTo(8, 9)
        vm.onResume()
        val state = withTimeout(5_000) { vm.state.first { it.homecoming != null } }
        assertEquals(8L, state.homecoming!!.daysAway)
        assertEquals(null, state.council)
        vm.comeBack(state.homecoming!!, com.grcarmenaty.lifegame.domain.PantheonRepository.Return.PICK_UP)
        withTimeout(5_000) { vm.state.first { it.homecoming == null } }
        assertEquals(null, p.state(id).awaySince)
    }

    @Test fun something_small_settles_the_return_and_leaves_one_ask() = screen { vm, until ->
        p.summon(minors = List(3) { TestPantheon.daily("Act $it") })
        until { it.asks.size == 3 }
        p.moveTo(8, 9)
        vm.onResume()
        val home = withTimeout(5_000) { vm.state.first { it.homecoming != null } }.homecoming!!
        vm.comeBack(home, com.grcarmenaty.lifegame.domain.PantheonRepository.Return.SMALLER)
        withTimeout(5_000) { vm.state.first { it.homecoming == null && it.daemons.single().asks.size == 1 } }
        assertEquals("asks what small means", true, withTimeout(5_000) { vm.shrinking.first { it != null } } != null)
    }

    @Test fun growing_closer_is_celebrated_once() = screen { vm, until ->
        p.summon()
        val act = until { it.status == DayStatus.OPEN }.asks.single().minor.id
        repeat(3) { p.repo.completeMinor(act); p.moveTo(1, 9); p.repo.noteVisit() }
        vm.onResume()
        val closer = until { it.newStage != null }
        vm.celebrate(closer)
        until { it.newStage == null && it.wishes == 1 }
    }

    @Test fun silence_only_shows_when_something_was_asked() = screen { vm, until ->
        val id = p.summon(minors = listOf(com.grcarmenaty.lifegame.domain.PantheonRepository.NewMinorSpec("Pay it", cadence = "MONTHLY")))
        p.repo.completeMinor(p.minors(id).single().id)
        repeat(8) { p.moveTo(1, 9); p.repo.noteVisit() }
        vm.onResume()
        assertEquals(Mood.NEAR, until { it.status == DayStatus.RESTING }.mood)
        p.repo.setPactResting(p.majors(id).single().id, resting = true)
        repeat(30) { p.moveTo(1, 9); p.repo.noteVisit() }
        p.repo.setPactResting(p.majors(id).single().id, resting = false)
        vm.onResume()
        assertEquals(Mood.NEAR, until { it.status == DayStatus.OPEN }.mood)
    }
}
