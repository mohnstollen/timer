package io.github.mohnstollen.timer

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.mohnstollen.timer.alarm.TimerEngine
import io.github.mohnstollen.timer.ui.screens.HomeScreen
import io.github.mohnstollen.timer.ui.screens.PomodoroScreen
import io.github.mohnstollen.timer.ui.screens.PresetEditorScreen
import io.github.mohnstollen.timer.ui.screens.PresetsReorderScreen
import io.github.mohnstollen.timer.ui.screens.SettingsScreen
import io.github.mohnstollen.timer.ui.screens.TimerDetailScreen
import io.github.mohnstollen.timer.ui.screens.UntilTimeScreen
import io.github.mohnstollen.timer.ui.theme.TimerTheme

class MainActivity : ComponentActivity() {

    /** Wird bei onResume erhöht, damit die Berechtigungs-Hinweise neu geprüft werden. */
    private val resumeTick = mutableIntStateOf(0)

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { resumeTick.intValue++ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null && Build.VERSION.SDK_INT >= 33) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            TimerTheme {
                var stack by rememberSaveable { mutableStateOf(arrayListOf("home")) }
                fun go(route: String) {
                    stack = ArrayList(stack + route)
                }
                fun back() {
                    if (stack.size > 1) stack = ArrayList(stack.dropLast(1)) else finish()
                }
                BackHandler(enabled = stack.size > 1) { back() }

                val route = stack.last()
                val arg = route.substringAfter(':', "")
                when (route.substringBefore(':')) {
                    "home" -> HomeScreen(
                        resumeTick = resumeTick.intValue,
                        onRequestNotifications = {
                            if (Build.VERSION.SDK_INT >= 33) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        navigate = ::go,
                    )
                    "timer" -> TimerDetailScreen(arg.toInt(), onBack = ::back)
                    "until" -> UntilTimeScreen(onBack = ::back)
                    "pomodoro" -> PomodoroScreen(onBack = ::back, navigate = ::go)
                    "presets" -> PresetsReorderScreen(onBack = ::back, navigate = ::go)
                    "edit" -> PresetEditorScreen(arg.toLongOrNull(), onBack = ::back)
                    "settings" -> SettingsScreen(resumeTick = resumeTick.intValue, onBack = ::back)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick.intValue++
        // Verpasste Abläufe nachholen, Alarme & Benachrichtigungen auffrischen.
        TimerEngine.restore(this)
    }
}
