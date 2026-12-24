package com.grcarmenaty.lifegame.domain.dialogue

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.grcarmenaty.lifegame.BareApplication
import com.grcarmenaty.lifegame.TestPantheon
import com.grcarmenaty.lifegame.TestPantheon.Companion.daily
import com.grcarmenaty.lifegame.domain.LocalDay
import com.grcarmenaty.lifegame.domain.PantheonRepository
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.domain.bond.BondStage
import com.grcarmenaty.lifegame.domain.notify.NudgePolicy
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import kotlin.random.Random

/**
 * Lives with each daemon for 90 days through the real repository, engine,
 * corpus and voices, opening the app as it would be opened. Before
 * v0.0.19 this would have shown the first-meeting line on ~95% of days
 * and gone silent on notifications by day 3; every other test passed.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = BareApplication::class)
class NinetyDaysTest {

    private class Life(
        val greetings: List<String>,
        val nudgesPerDay: Map<Int, Int>,
        val nudges: List<String>,
        val letters: List<Int>,
        val returns: List<Int>,
        val played: Map<String, Int>,
        val stage: BondStage,
    )

    private fun live(voice: VoicePreset, theme: String?, seed: Int): Life = runBlocking {
        TestPantheon().use { p ->
            val rnd = Random(seed)
            val id = p.summon(voice, theme, listOf("Water", "Ten minutes of practice", "Tidy the desk").map { daily(it) })
            val greetings = mutableListOf<String>()
            val nudges = mutableListOf<String>()
            val letters = mutableListOf<Int>()
            val returns = mutableListOf<Int>()
            val nudgesPerDay = mutableMapOf<Int, Int>()
            var letterFor: Long? = null
            p.repo.noteVisit()

            for (day in 0 until 90) {
                val away = day in 20..22 || day in 48..58
                for (hour in 8..20 step 2) {
                    p.moveTo(0, hour)
                    val today = LocalDay.of(p.now)
                    val lastVisit = p.repo.lastVisitDay()!!
                    when (val d = NudgePolicy.decide(
                        p.repo.allDaemonsForNudge(), hour, 11, 22, 8, LocalDay.startMillis(today),
                        daysAway = today - lastVisit, letterSent = letterFor == lastVisit,
                    )) {
                        NudgePolicy.Decision.Silence -> Unit
                        is NudgePolicy.Decision.Nudge -> {
                            assertTrue("nudged with nothing open", d.from.first().hasOpenQuest)
                            nudges += p.repo.pickNudgeLine(id)!!
                            p.repo.recordNudgeShown(id)
                            nudgesPerDay.merge(day, 1, Int::plus)
                        }
                        is NudgePolicy.Decision.Letter -> {
                            assertTrue(p.repo.letterFrom(id)!!.isNotBlank())
                            p.repo.recordNudgeShown(id)
                            letters += day
                            letterFor = lastVisit
                        }
                    }
                    if (hour == 10 && !away) {
                        p.repo.noteVisit()
                        if (p.state(id).awaySince != null) {
                            returns += day
                            p.repo.answerReturn(id, PantheonRepository.Return.PICK_UP)
                        }
                        greetings += p.repo.dailyGreeting(id)!!
                        p.repo.celebrateStage(id)
                        p.minors(id).forEach { if (rnd.nextDouble() < 0.8) p.repo.completeMinor(it.id) }
                        val pact = p.majors(id).first { !it.completed }
                        if (p.repo.pactRecap(pact.id)!!.isRipe) p.repo.closePact(pact.id)
                    }
                }
                p.moveTo(1, 8)
            }
            val played = p.db.dialogueDao().lineSeenForDaemon(id).associate { it.lineId to it.playCount }
            Life(greetings, nudgesPerDay, nudges, letters, returns, played, BondStage.of(p.state(id).stageSeen))
        }
    }

    private fun check(voice: VoicePreset, theme: String?) {
        val life = live(voice, theme, seed = 7)
        val who = "${voice.name} x ${theme ?: "no theme"}"
        val top = life.greetings.groupingBy { it }.eachCount().maxBy { it.value }
        val memories = life.played.filterKeys { it.startsWith("memory:") }
        println("$who: ${life.greetings.toSet().size} greetings in ${life.greetings.size} days, top ${top.value}x; " +
            "${memories.values.sum()} memories, ${memories.size} distinct; " +
            "${life.nudges.size} nudges, ${life.nudges.toSet().size} distinct; ${life.stage}")

        assertEquals("$who introduces itself once", 1,
            life.played.filterKeys { it.endsWith("first_ever") && "apotheosis" !in it }.values.sum())
        assertTrue("$who: only ${life.greetings.toSet().size} greetings", life.greetings.toSet().size >= 20)
        assertTrue("$who repeats itself: $top", top.value <= life.greetings.size * 0.15)
        assertTrue("$who: more than one notification a day", life.nudgesPerDay.values.all { it == 1 })
        assertTrue("$who fell silent", life.nudgesPerDay.keys.any { it > 80 })
        assertTrue("$who kept writing to someone away", life.nudgesPerDay.keys.none { it in 51..58 })
        assertEquals("$who: one letter, on the seventh day", listOf(54), life.letters)
        assertEquals("$who notices both returns", listOf(23, 59), life.returns)
        assertTrue("$who remembers nothing", memories.size >= 8)
        assertEquals("$who and the user are kin by now", BondStage.KIN, life.stage)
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
                p.repo.noteVisit()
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
