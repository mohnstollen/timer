package io.github.mohnstollen.timer

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import io.github.mohnstollen.timer.alarm.TimerEngine
import io.github.mohnstollen.timer.data.Preset
import io.github.mohnstollen.timer.data.Store
import io.github.mohnstollen.timer.widget.TimerWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlarmManager
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class WidgetTest {

    private lateinit var app: Application
    private val store get() = Store.get(app)

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("timer_state", 0).edit().clear().commit()
        Store.resetForTest()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        // ein paar zusätzliche Presets
        listOf("Eier" to 7, "Pizza" to 12, "Nudeln" to 9, "Lüften" to 5).forEachIndexed { i, (n, m) ->
            store.savePreset(Preset(store.newPresetId(), n, m, emoji = listOf("🥚", "🍕", "🍝", "🪟")[i]))
        }
    }

    private fun render(widthDp: Int, heightDp: Int, widgetId: Int = 7): View {
        val rv = TimerWidgetProvider.build(app, widgetId, widthDp, heightDp)
        val parent = FrameLayout(app)
        val view = rv.apply(app, parent)
        val d = app.resources.displayMetrics.density
        val w = (widthDp * d).toInt()
        val h = (heightDp * d).toInt()
        parent.addView(view, FrameLayout.LayoutParams(w, h))
        parent.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        parent.layout(0, 0, w, h)
        return view
    }

    private fun tileNames(root: View): List<String> {
        val tiles = root.findViewById<ViewGroup>(R.id.widget_tiles)
        return (0 until tiles.childCount).flatMap { r ->
            val row = tiles.getChildAt(r) as ViewGroup
            (0 until row.childCount).mapNotNull { row.getChildAt(it).findViewById<TextView?>(R.id.widget_tile_name)?.text?.toString() }
        }
    }

    private fun timerRows(root: View) = root.findViewById<ViewGroup>(R.id.widget_timers).childCount

    private fun shot(view: View, name: String) {
        if (System.getProperty("screenshots") != "true") return
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply { drawColor(0xFF5B6F8A.toInt()) } // „Hintergrundbild“
        view.draw(Canvas(bmp))
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun showsOnlySelectedPresetsInAppOrder() {
        val ids = store.presets.value.map { it.id }
        store.setWidgetPresets(7, listOf(ids[4], ids[0], ids[3])) // Auswahl in beliebiger Reihenfolge
        val v = render(300, 200)
        assertEquals(listOf("Tee", "Eier", "Pizza"), tileNames(v))
    }

    @Test
    fun numberOfTilesFollowsSize() {
        store.setWidgetPresets(7, store.presets.value.map { it.id }) // alle 7
        assertEquals(1, tileNames(render(80, 80)).size) // 1×1
        assertEquals(3, tileNames(render(250, 90)).size) // breit, eine Zeile
        assertEquals(6, tileNames(render(250, 160)).size) // 3 Spalten × 2 Zeilen
        assertEquals(7, tileNames(render(330, 260)).size)
    }

    @Test
    fun runningTimersAppearWithCountdown() {
        store.setWidgetPresets(7, store.presets.value.map { it.id })
        TimerEngine.startPreset(app, store.presets.value[0])
        TimerEngine.startPomodoro(app)
        val v = render(300, 220)
        assertEquals(2, timerRows(v))
        val first = v.findViewById<ViewGroup>(R.id.widget_timers).getChildAt(0)
        assertEquals(View.VISIBLE, first.findViewById<Chronometer>(R.id.widget_timer_chrono).visibility)
        assertTrue(first.findViewById<TextView>(R.id.widget_timer_title).text.contains("Tee"))
        assertTrue("Kacheln bleiben sichtbar", tileNames(v).isNotEmpty())
        shot(v, "widget_large")
    }

    @Test
    fun smallWidgetWithManyTimersShowsCounter() {
        store.setWidgetPresets(7, store.presets.value.take(2).map { it.id })
        repeat(3) { TimerEngine.startPreset(app, store.presets.value[it]) }
        val v = render(250, 110)
        assertEquals(1, timerRows(v))
        val title = v.findViewById<ViewGroup>(R.id.widget_timers).getChildAt(0).findViewById<TextView>(R.id.widget_timer_title)
        assertTrue(title.text.endsWith("+2"))
        assertEquals(2, tileNames(v).size)
        shot(v, "widget_small")
    }

    @Test
    fun tappingTileStartsPreset() {
        val p = store.presets.value[1]
        TimerWidgetProvider().onReceive(
            app,
            Intent(app, TimerWidgetProvider::class.java)
                .setAction(TimerWidgetProvider.ACTION_START_PRESET)
                .putExtra(TimerWidgetProvider.EXTRA_PRESET_ID, p.id),
        )
        assertEquals(p.name, store.timers.value.single().label)
    }

    @Test
    fun emptySelectionShowsHint() {
        store.setWidgetPresets(7, emptyList())
        val v = render(250, 110)
        assertEquals(View.VISIBLE, v.findViewById<View>(R.id.widget_empty).visibility)
    }

    @Test
    fun deletingWidgetRemovesConfig() {
        store.setWidgetPresets(7, listOf(1L))
        TimerWidgetProvider().onDeleted(app, intArrayOf(7))
        assertEquals(null, store.widgetPresets(7))
    }

    @Test
    fun widgetsUpdateWhenTimerStarts() {
        val mgr = AppWidgetManager.getInstance(app)
        val id = shadowOf(mgr).createWidget(TimerWidgetProvider::class.java, R.layout.widget_root)
        store.setWidgetPresets(id, listOf(store.presets.value[0].id))
        TimerEngine.startPreset(app, store.presets.value[0])
        val view = shadowOf(mgr).getViewFor(id)
        assertEquals(1, view.findViewById<ViewGroup>(R.id.widget_timers).childCount)
        assertTrue(mgr.getAppWidgetIds(ComponentName(app, TimerWidgetProvider::class.java)).contains(id))
    }
}
