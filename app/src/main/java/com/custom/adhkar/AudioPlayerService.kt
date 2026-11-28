package com.custom.adhkar

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.io.File

class AudioPlayerService : Service() {
    private var mediaPlayer: MediaPlayer? = null
    private val channelId = "adhkar_exact_channel"
 
    private fun playAudio(index: Int) {
        mediaPlayer?.release()
        val player: MediaPlayer? = if (index >= 100) {
            val prefs = getSharedPreferences("AdhkarPrefs", Context.MODE_PRIVATE)
            val path = prefs.getString("CUSTOM_PATH_$index", null)
            val file = if (path != null) File(path) else null
            if (file != null && file.exists()) {
                MediaPlayer.create(this, Uri.fromFile(file))
            } else {
                null
            }
        } else {
            val resId = when (index) {
                1 -> R.raw.dhikr_1
                2 -> R.raw.dhikr_2
                3 -> R.raw.dhikr_6
                4 -> R.raw.dhikr_3
                5 -> R.raw.dhikr_4
                6 -> R.raw.dhikr_5
                7 -> R.raw.dhikr_7
                8 -> R.raw.dhikr_8
                else -> R.raw.dhikr_1
            }
            MediaPlayer.create(this, resId)
        }

        if (player == null) {
            stopSelf()
            return
        }

        mediaPlayer = player.apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .build()
            )
            setOnCompletionListener { stopSelf() }
            start()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(channelId, "تنبيهات الأذكار", NotificationManager.IMPORTANCE_HIGH).apply { setSound(null, null) }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() { mediaPlayer?.release(); mediaPlayer = null; super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
