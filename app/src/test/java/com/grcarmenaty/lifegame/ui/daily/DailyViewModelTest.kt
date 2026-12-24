package com.grcarmenaty.lifegame.ui.daily

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.grcarmenaty.lifegame.BareApplication
import com.grcarmenaty.lifegame.TestPantheon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

    @Test fun finished_acts_stay_until_the_day_turns_then_come_back() = runBlocking {
        p.summon()
        val vm = DailyViewModel(p.repo) { p.now }
        val watcher = CoroutineScope(Dispatchers.Default)
        watcher.launch { vm.state.collect { } } // the screen, left open
        suspend fun until(what: (DaemonDailyBlock) -> Boolean) = withTimeout(5_000) {
            vm.state.first { s -> s.daemons.singleOrNull()?.let(what) == true }.daemons.single()
        }

        val open = until { it.status == DayStatus.OPEN && it.speech != null }
        val act = open.majorGroups.single().acts.single()
        assertEquals(0, act.doneToday)

        vm.completeMinor(act.minor.id)
        val done = until { it.status == DayStatus.DONE }
        assertEquals(1, done.majorGroups.single().acts.single().doneToday)
        assertNotNull(done.speech)

        vm.undo(act.minor.id, open.daemon.id)
        until { it.status == DayStatus.OPEN }
        vm.completeMinor(act.minor.id)
        until { it.status == DayStatus.DONE }

        // Overnight with the app still open, then back to the foreground.
        p.moveTo(1, 8)
        vm.onResume()
        val stored = suspend { p.state(open.daemon.id).greetingText }
        val morning = until { it.status == DayStatus.OPEN && it.speech != null }
        assertEquals("last night's reply must not hide the new greeting", stored(), morning.speech)
        assertEquals(0, morning.majorGroups.single().acts.single().doneToday)
        watcher.cancel()
    }
}
