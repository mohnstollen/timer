package io.github.mohnstollen.timer.alarm

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.app.ServiceCompat
import io.github.mohnstollen.timer.data.ActiveTimer
import io.github.mohnstollen.timer.data.Store

/**
 * Spielt den Alarmton über den Alarm-Audiokanal (A4) und vibriert, solange mindestens ein
 * Timer klingelt. Läuft als Foreground-Service, damit das Klingeln nicht abgewürgt wird.
 */
class AlarmService : Service() {

    private var player: MediaPlayer? = null
    private var playingUri: Uri? = null
    private var vibrating = false
    private val handler = Handler(Looper.getMainLooper())
    private val autoStop = Runnable { TimerEngine.autoStop(this) }
    private var ringingIds: Set<Int> = emptySet()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val store = Store.get(this)
        val ringing = store.timers.value.filter { it.ringing }
        val notification = Notifier.buildRinging(this, ringing.ifEmpty { store.timers.value.take(1) })
        try {
            ServiceCompat.startForeground(
                this, Notifier.ID_RINGING, notification,
                if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
            )
        } catch (e: Exception) {
            Log.e("AlarmService", "startForeground fehlgeschlagen", e)
            Notifier.showRingingFallback(this, ringing)
        }
        if (ringing.isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }

        // Der zuletzt abgelaufene Timer bestimmt den Ton.
        val latest = ringing.maxBy { it.endAt }
        play(resolveSound(latest))
        if (ringing.any { it.vibrate }) startVibration() else stopVibration()

        val ids = ringing.map { it.id }.toSet()
        if (ids != ringingIds) {
            ringingIds = ids
            handler.removeCallbacks(autoStop)
            val minutes = store.settings.value.autoStopMinutes
            if (minutes > 0) handler.postDelayed(autoStop, minutes * 60_000L)
        }
        return START_STICKY
    }

    private fun resolveSound(t: ActiveTimer): Uri {
        val custom = t.soundUri ?: Store.get(this).settings.value.defaultSoundUri
        return custom?.let(Uri::parse)
            ?: RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
    }

    private fun play(uri: Uri) {
        if (player != null && uri == playingUri) return
        stopPlayer()
        val candidates = listOfNotNull(
            uri,
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
        ).distinct()
        for (c in candidates) {
            try {
                player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    setWakeMode(this@AlarmService, PowerManager.PARTIAL_WAKE_LOCK)
                    setDataSource(this@AlarmService, c)
                    isLooping = true
                    prepare()
                    start()
                }
                playingUri = uri
                return
            } catch (e: Exception) {
                Log.w("AlarmService", "Ton $c nicht abspielbar", e)
                player?.release()
                player = null
            }
        }
    }

    private fun stopPlayer() {
        player?.let {
            try {
                it.stop()
            } catch (_: Exception) {
            }
            it.release()
        }
        player = null
        playingUri = null
    }

    private fun vibrator(): Vibrator =
        if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") getSystemService(Vibrator::class.java)

    private fun startVibration() {
        if (vibrating) return
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 800, 600), 0)
        val v = vibrator()
        if (Build.VERSION.SDK_INT >= 33) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(
                effect,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        }
        vibrating = true
    }

    private fun stopVibration() {
        if (!vibrating) return
        vibrator().cancel()
        vibrating = false
    }

    override fun onDestroy() {
        handler.removeCallbacks(autoStop)
        stopPlayer()
        stopVibration()
        super.onDestroy()
    }
}
