package io.github.mohnstollen.timer

import android.app.AlarmManager
import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import io.github.mohnstollen.timer.alarm.TimerEngine
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.ui.screens.HomeScreen
import io.github.mohnstollen.timer.ui.screens.PomodoroScreen
import io.github.mohnstollen.timer.ui.screens.PresetEditorScreen
import io.github.mohnstollen.timer.ui.screens.QuickTimerContent
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import io.github.mohnstollen.timer.ui.screens.TimerDetailScreen
import io.github.mohnstollen.timer.ui.screens.UntilTimeScreen
import io.github.mohnstollen.timer.ui.theme.TimerTheme
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlarmManager
import java.io.File

/**
 * Rendert die wichtigsten Bildschirme als PNG nach app/build/screenshots (nur zur Sichtprüfung).
 * Läuft nur mit -Dscreenshots=true, damit der normale Build schnell bleibt.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()
    private lateinit var app: Application

    @Before
    fun setUp() {
        assumeTrue(System.getProperty("screenshots") == "true")
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("timer_state", 0).edit().clear().commit()
        Store.resetForTest()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        app.getSystemService(AlarmManager::class.java)
    }

    private fun shot(name: String) {
        compose.mainClock.advanceTimeBy(500)
        val view = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun home() {
        val store = Store.get(app)
        TimerEngine.startPreset(app, store.presets.value[0])
        TimerEngine.startPomodoro(app)
        compose.setContent { TimerTheme { HomeScreen(0, {}, {}) } }
        shot("home")
    }

    @Test
    fun homeRinging() {
        val store = Store.get(app)
        TimerEngine.startPreset(app, store.presets.value[0])
        val id = store.timers.value.single().id
        store.updateTimers { l -> l.map { it.copy(endAt = System.currentTimeMillis() - 1) } }
        TimerEngine.onExpired(app, id)
        compose.setContent { TimerTheme { HomeScreen(0, {}, {}) } }
        shot("home_ringing")
    }

    @Test
    fun detail() {
        val store = Store.get(app)
        TimerEngine.startDuration(app, "Pizza", 12, emoji = "🍕")
        compose.setContent { TimerTheme { TimerDetailScreen(store.timers.value.single().id, {}) } }
        shot("detail")
    }

    @Test
    fun until() {
        compose.setContent { TimerTheme { UntilTimeScreen {} } }
        shot("until")
    }

    @Test
    fun pomodoro() {
        Store.get(app).addPomodoro(io.github.mohnstollen.timer.logic.TimeCalc.dayKey(System.currentTimeMillis()), 25)
        compose.setContent { TimerTheme { PomodoroScreen({}, {}) } }
        shot("pomodoro")
    }

    @Test
    fun quickTimer() {
        compose.setContent {
            TimerTheme {
                androidx.compose.material3.Surface {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.padding(24.dp)) {
                        QuickTimerContent(0, 25, "", { _, _ -> }, {})
                    }
                }
            }
        }
        shot("quick_timer")
    }

    @Test
    fun widgetConfig() {
        val store = Store.get(app)
        compose.setContent {
            TimerTheme {
                io.github.mohnstollen.timer.widget.WidgetConfigContent(
                    store.presets.value, store.presets.value.take(2).map { it.id }, {}, {},
                )
            }
        }
        shot("widget_config")
    }

    @Test
    fun editor() {
        compose.setContent { TimerTheme { PresetEditorScreen(1, {}) } }
        shot("editor")
    }
}
