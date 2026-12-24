package com.grcarmenaty.lifegame.domain.dialogue

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.grcarmenaty.lifegame.BareApplication
import com.grcarmenaty.lifegame.TestPantheon
import com.grcarmenaty.lifegame.TestPantheon.Companion.daily
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.notify.NudgePolicy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.util.Calendar
import kotlin.random.Random

/**
 * Lives with each daemon for 90 days through the real repository, engine
 * and corpus. Before v0.0.19 this would have shown the first-meeting
 * line on ~95% of days and gone silent on notifications by day 3; every
 * other test passed.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = BareApplication::class)
class NinetyDaysTest {

    private class Life(
        val greetings: List<String>,
        val nudgesPerDay: Map<Int, Int>,
        val nudges: List<String>,
        val played: Map<String, Int>,
        val falseLapses: List<String>,
    )

    private fun live(voice: VoicePreset, theme: String?, seed: Int): Life = runBlocking {
        TestPantheon().use { p ->
            val rnd = Random(seed)
            val id = p.summon(voice, theme, listOf("Water", "Ten minutes of practice", "Tidy the desk").map { daily(it) })
            val greetings = mutableListOf<String>()
            val nudges = mutableListOf<String>()
            val nudgesPerDay = mutableMapOf<Int, Int>()
            val falseLapses = mutableListOf<String>()
            var fullYesterday = false
            suspend fun lapsesHeard() = p.db.dialogueDao().lineSeenForDaemon(id)
                .filter { "lapse" in it.lineId }.sumOf { it.playCount }

            for (day in 0 until 90) {
                val away = day in 20..22 || day in 48..53
                val lapsesBefore = lapsesHeard()
                var full = false
                for (hour in 8..20 step 2) {
                    p.moveTo(0, hour)
                    p.repo.runDecay()
                    val startOfToday = TestPantheon.at(2026, 1, 12, 0).apply { add(Calendar.DAY_OF_MONTH, day) }.timeInMillis
                    NudgePolicy.candidates(p.repo.allDaemonsForNudge(), hour, 11, 22, 8, startOfToday)
                        .firstOrNull()?.let { row ->
                            p.repo.pickNudgeLine(row.daemonId)?.let {
                                assertTrue("nudged with nothing open", p.repo.hasOpenQuest(id))
                                p.repo.recordNudgeShown(row.daemonId)
                                nudges += it
                                nudgesPerDay.merge(day, 1, Int::plus)
                            }
                        }
                    if (hour == 10 && !away) {
                        greetings += p.repo.dailyGreeting(id)!!
                        val done = p.minors(id).count { rnd.nextDouble() < 0.8 && p.repo.completeMinor(it.id) != null }
                        full = done == 3
                    }
                }
                if (fullYesterday && lapsesHeard() > lapsesBefore) falseLapses += "day $day"
                fullYesterday = full
                p.moveTo(1, 8)
            }
            val played = p.db.dialogueDao().lineSeenForDaemon(id).associate { it.lineId to it.playCount }
            Life(greetings, nudgesPerDay, nudges, played, falseLapses)
        }
    }

    private fun check(voice: VoicePreset, theme: String?) {
        val life = live(voice, theme, seed = 7)
        val who = "${voice.name} x ${theme ?: "no theme"}"
        val top = life.greetings.groupingBy { it }.eachCount().maxBy { it.value }
        println("$who: ${life.greetings.toSet().size} greetings in ${life.greetings.size} days, top ${top.value}x; " +
            "${life.nudges.size} nudges, ${life.nudges.toSet().size} distinct")

        assertEquals("$who introduces itself once", 1,
            life.played.filterKeys { it.endsWith("first_ever") && "apotheosis" !in it }.values.sum())
        assertTrue("$who: only ${life.greetings.toSet().size} greetings", life.greetings.toSet().size >= 20)
        assertTrue("$who repeats itself: $top", top.value <= life.greetings.size * 0.15)
        assertTrue("$who: more than one notification a day", life.nudgesPerDay.values.all { it == 1 })
        assertTrue("$who fell silent", life.nudgesPerDay.keys.any { it > 80 })
        assertEquals("$who scolds after a full day", emptyList<String>(), life.falseLapses)
        assertTrue("$who left a placeholder in",
            (life.greetings + life.nudges).none { "{" in it || it.isBlank() })
    }

    /** Someone who keeps opening the app but can't get started. */
    @Test fun a_hard_stretch_is_not_met_with_one_repeated_line() = runBlocking {
        for (voice in VoicePreset.entries) TestPantheon().use { p ->
            val id = p.summon(voice, null, listOf(daily("Water")))
            p.repo.completeMinor(p.minors(id).single().id)
            val heard = List(28) {
                p.moveTo(1, 9)
                p.repo.runDecay()
                p.repo.dailyGreeting(id)!!
            }
            val top = heard.groupingBy { it }.eachCount().maxBy { it.value }
            assertTrue("$voice says it ${top.value} times in 28 days: ${top.key}", top.value <= 5)
        }
    }

    @Test fun base_voices() = VoicePreset.entries.forEach { check(it, null) }
    @Test fun nutrition_voices() = VoicePreset.entries.forEach { check(it, "NUTRITION") }
    @Test fun family_voices() = VoicePreset.entries.forEach { check(it, "FAMILY") }
    @Test fun exercise_voices() = VoicePreset.entries.forEach { check(it, "EXERCISE") }
}
