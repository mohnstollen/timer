package io.github.mohnstollen.timer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import io.github.mohnstollen.timer.ui.DurationWheels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WheelPickerTest {

    @get:Rule
    val compose = createComposeRule()

    private var hours = 0
    private var minutes = 5

    private fun setUp() {
        compose.setContent {
            var h by remember { mutableIntStateOf(hours) }
            var m by remember { mutableIntStateOf(minutes) }
            DurationWheels(h, m, { nh, nm ->
                h = nh; m = nm
                hours = nh; minutes = nm
            })
        }
        compose.waitForIdle()
    }

    @Test
    fun startsWithInitialValues() {
        setUp()
        assertEquals(0, hours)
        assertEquals(5, minutes)
    }

    @Test
    fun swipingUpIncreasesMinutes() {
        setUp()
        compose.onNodeWithTag("wheel_minutes").performTouchInput { swipeUp(durationMillis = 400) }
        compose.waitForIdle()
        assertTrue("Minuten sollten steigen, sind $minutes", minutes > 5)
        assertEquals(0, hours)
    }

    @Test
    fun minutesWrapAroundBelowZero() {
        minutes = 0
        setUp()
        compose.onNodeWithTag("wheel_minutes").performTouchInput { swipeDown(durationMillis = 400) }
        compose.waitForIdle()
        assertTrue("Endlos-Rad: von 0 rückwärts landet man bei hohen Minuten, ist $minutes", minutes > 30)
    }

    @Test
    fun hoursWheelChangesHoursOnly() {
        setUp()
        compose.onNodeWithTag("wheel_hours").performTouchInput { swipeUp(durationMillis = 400) }
        compose.waitForIdle()
        assertNotEquals(0, hours)
        assertEquals(5, minutes)
    }
}
