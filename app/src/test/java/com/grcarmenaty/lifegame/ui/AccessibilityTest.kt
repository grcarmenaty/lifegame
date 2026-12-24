package com.grcarmenaty.lifegame.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.grcarmenaty.lifegame.BareApplication
import com.grcarmenaty.lifegame.TestPantheon
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.ui.audience.AudienceScreen
import com.grcarmenaty.lifegame.ui.daemon.DaemonEditScreen
import com.grcarmenaty.lifegame.ui.daemon.DaemonScreen
import com.grcarmenaty.lifegame.ui.daemon.NewPactScreen
import com.grcarmenaty.lifegame.domain.LocalDay
import com.grcarmenaty.lifegame.ui.council.CouncilScreen
import com.grcarmenaty.lifegame.ui.daily.DailyScreen
import com.grcarmenaty.lifegame.ui.daily.DailyViewModel
import com.grcarmenaty.lifegame.ui.summoning.SummoningScreen
import com.grcarmenaty.lifegame.ui.theme.LifegameTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * What a screen reader needs from every screen: each thing that can be
 * tapped says what it is and is large enough to hit, and each screen has
 * a heading to land on.
 */
@RunWith(AndroidJUnit4::class)
@Config(application = BareApplication::class, qualifiers = "w411dp-h2400dp-xhdpi")
class AccessibilityTest {

    @get:Rule val compose = createComposeRule()
    private val p = TestPantheon()
    @After fun close() = p.close()

    private fun check(waitFor: String, screen: @Composable () -> Unit) {
        compose.setContent { LifegameTheme(content = screen) }
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasText(waitFor, substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        val problems = mutableListOf<String>()
        var headings = 0
        val density = compose.density.density
        fun walk(node: SemanticsNode) {
            val c = node.config
            if (c.contains(SemanticsProperties.Heading)) headings++
            val tappable = c.contains(SemanticsActions.OnClick) && !c.contains(SemanticsProperties.Disabled)
            if (tappable) {
                val label = c.getOrNull(SemanticsProperties.ContentDescription).orEmpty() +
                    c.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
                    listOfNotNull(c.getOrNull(SemanticsProperties.EditableText)?.let { "field" })
                val box = node.touchBoundsInRoot
                if (label.all { it.isBlank() }) problems += "no label: $c"
                if (box.height / density < 47.5f || box.width / density < 47.5f) {
                    problems += "too small (${box.width / density}x${box.height / density}): $label"
                }
            }
            node.children.forEach(::walk)
        }
        compose.onAllNodes(isRoot()).fetchSemanticsNodes().forEach(::walk)
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
        assertTrue("no heading", headings > 0)
    }

    private fun summon(voice: VoicePreset = VoicePreset.ORACLE) = runBlocking {
        p.summon(voice, "EXERCISE", List(5) { TestPantheon.daily("Act $it") })
    }

    @Test fun today() {
        summon(); summon(VoicePreset.HERMIT)
        check("Not today") { DailyScreen(p.repo, {}, {}, {}, {}, {}, {}) }
    }

    @Test fun daemon_page() {
        val id = summon()
        check("Scripture") { DaemonScreen(p.repo, id, {}, {}, {}, {}) }
    }

    @Test fun edit_screen() {
        val id = summon()
        check("Who they are") { DaemonEditScreen(p.repo, id, {}, {}, {}, {}) }
    }

    @Test fun new_pact() {
        val id = summon()
        check("want for you") { NewPactScreen(p.repo, id) {} }
    }

    @Test fun audience() {
        val pact = runBlocking { p.majors(summon()).single().id }
        check("Hold to close") { AudienceScreen(p.repo, pact) {} }
    }

    @Test fun homecoming() {
        summon()
        runBlocking { p.repo.noteVisit(); p.moveTo(9, 9) }
        val vm = DailyViewModel(p.repo) { p.now }
        check("Something small today") { DailyScreen(p.repo, {}, {}, {}, {}, {}, {}, viewModel = vm) }
    }

    @Test fun council() {
        summon(); summon(VoicePreset.HERMIT)
        check("Who leads") { CouncilScreen(p.repo, LocalDay.of(p.now) + 6) {} }
    }

    @Test fun at_rest() {
        val id = summon()
        runBlocking { p.repo.layToRest(id) }
        check("At rest since") { DaemonScreen(p.repo, id, {}, {}, {}, {}) }
    }

    @Test fun summoning() = check("Step 1 of 6") { SummoningScreen(p.repo, {}, null) }
}
