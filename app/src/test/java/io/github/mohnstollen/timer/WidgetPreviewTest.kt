package io.github.mohnstollen.timer

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Prüft, dass die Vorschau für die Widget-Auswahl als RemoteViews aufgebaut werden kann.
 * Mit -DwidgetPreviewOut=<Pfad> wird sie außerdem als PNG gerendert (Vorlage für previewImage
 * auf Android 8–11).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "xxhdpi")
class WidgetPreviewTest {

    @Test
    fun previewLayoutInflatesAsRemoteViews() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val parent = FrameLayout(app)
        val view = RemoteViews(app.packageName, R.layout.widget_preview).apply(app, parent)
        val d = app.resources.displayMetrics.density
        val w = (270 * d).toInt()
        val h = (186 * d).toInt()
        parent.addView(view, FrameLayout.LayoutParams(w, h))
        parent.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        parent.layout(0, 0, w, h)
        assertTrue(view.width > 0 && view.height > 0)

        System.getProperty("widgetPreviewOut")?.let { out ->
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            File(out).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
