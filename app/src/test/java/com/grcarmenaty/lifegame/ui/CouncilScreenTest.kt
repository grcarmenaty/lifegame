package com.grcarmenaty.lifegame.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.grcarmenaty.lifegame.BareApplication
import com.grcarmenaty.lifegame.TestPantheon
import com.grcarmenaty.lifegame.domain.Council
import com.grcarmenaty.lifegame.domain.LocalDay
import com.grcarmenaty.lifegame.domain.VoicePreset
import com.grcarmenaty.lifegame.ui.council.CouncilScreen
import com.grcarmenaty.lifegame.ui.theme.LifegameTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(application = BareApplication::class, qualifiers = "w411dp-h800dp-xhdpi")
class CouncilScreenTest {

    @get:Rule val compose = createComposeRule()
    private val p = TestPantheon()
    @After fun close() = p.close()

    private val sunday = LocalDay.of(p.now).let { day -> (day - 6..day).first { Council.openOn(it) == it } }

    /** The table laid, and the conversation about to be had. */
    private fun gather(): Council.Meeting {
        val meeting = runBlocking {
            p.summon(VoicePreset.DRILL_SERGEANT, name = "Brick")
            p.summon(VoicePreset.HERMIT, name = "Moss")
            p.repo.openCouncil(sunday).meeting!!
        }
        compose.mainClock.autoAdvance = false
        compose.setContent { LifegameTheme { CouncilScreen(p.repo, sunday) {} } }
        compose.waitUntil(10_000) {
            compose.mainClock.advanceTimeByFrame()
            compose.onAllNodesWithText("Show it all").fetchSemanticsNodes().isNotEmpty()
        }
        return meeting
    }

    /** How many turns are on screen. Each is read out as "name: words". */
    private fun turns(meeting: Council.Meeting): Int = meeting.talk.count { said ->
        val name = if (said.daemonId == meeting.left.daemonId) meeting.left.name else meeting.right.name
        compose.onAllNodes(hasContentDescription("$name: ${said.text}")).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun the_talk_unfolds_and_ends_with_the_users_turn_in_view() {
        val meeting = gather()
        compose.mainClock.advanceTimeBy(600)
        assertEquals("one at a time", 1, turns(meeting))
        repeat(meeting.talk.size * 5) { compose.mainClock.advanceTimeBy(1_000) }
        assertEquals(meeting.talk.size, turns(meeting))
        compose.onNodeWithText("“${meeting.asides.last().say}”").assertIsDisplayed()
    }

    @Test fun it_can_be_shown_at_once_answered_and_is_not_repeated() {
        val meeting = gather()
        compose.onNodeWithText("Show it all").performScrollTo().performClick()
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("“${meeting.asides.first().say}”").performScrollTo().performClick()
        compose.onNode(hasContentDescription(meeting.asides.first().reply.text, substring = true)).assertExists()
        compose.onAllNodes(hasText("Moss") and hasClickAction()).onLast().performScrollTo().performClick()
        compose.waitUntil(10_000) { compose.onAllNodesWithText("Back to Today").fetchSemanticsNodes().isNotEmpty() }
        val next = runBlocking { p.repo.openCouncil(sunday + 7).meeting!! }
        assertNotEquals("a new conversation", meeting.sceneId, next.sceneId)
    }
}
