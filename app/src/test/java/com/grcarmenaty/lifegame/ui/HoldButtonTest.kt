package com.grcarmenaty.lifegame.ui

import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.runComposeUiTest
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.grcarmenaty.lifegame.BareApplication
import com.grcarmenaty.lifegame.ui.common.HoldButton
import com.grcarmenaty.lifegame.ui.theme.DaemonAccent
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(application = BareApplication::class)
class HoldButtonTest {

    private fun holds(scale: Float) {
        val motion = object : MotionDurationScale { override val scaleFactor = scale }
        runComposeUiTest(effectContext = motion) {
            var held = 0
            setContent { HoldButton("Hold", DaemonAccent(Color.Black, Color.White), onHeld = { held++ }) }
            onNode(hasText("Hold")).performTouchInput { click() }
            waitForIdle()
            assertEquals("a tap at animation scale $scale", 0, held)
            onNode(hasText("Hold")).performTouchInput { longClick(durationMillis = 1500) }
            waitForIdle()
            assertEquals("a hold at animation scale $scale", 1, held)
        }
    }

    @Test fun a_tap_does_nothing_and_a_hold_fires_once() = holds(1f)
    @Test fun also_with_animations_turned_off() = holds(0f)
}
