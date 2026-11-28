package com.custom.adhkar

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class AudioPlayerService : Service() {
    private var mediaPlayer: MediaPlayer? = null
    private val channelId = "adhkar_exact_channel"

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val soundIndex = intent?.getIntExtra("SOUND_INDEX", 1) ?: 1
        createNotificationChannel()

        val dhikrName = when (soundIndex) {
            1 -> "الصلاة على النبي 1"
            2 -> "الصلاة على النبي 2"
            3 -> "الصلاة على النبي 3"
            4 -> "التسبيح 1"
            5 -> "التسبيح 2"
            6 -> "أحب الكلام إلى الله"
            7 -> "لا إله إلا الله"
            8 -> "سيد الاستغفار"
            else -> "صل على الحبيب"
        }
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("صل على الحبيب")
            .setContentText(dhikrName)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setLargeIcon(android.graphics.BitmapFactory.decodeResource(resources, R.drawable.app_icon))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        startForeground(101, notification)
        playAudio(soundIndex)
        return START_NOT_STICKY
    }

    private fun playAudio(index: Int) {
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
        mediaPlayer?.release()
        val player = MediaPlayer.create(this, resId) ?: run { stopSelf(); return }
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
