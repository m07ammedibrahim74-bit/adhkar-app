package com.custom.adhkar

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import java.io.File

class AudioPlayerService : Service() {
    private var mediaPlayer: MediaPlayer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private val channelId = "adhkar_exact_channel"

    private fun notifyPreviewFinished() {
        val intent = Intent("com.custom.adhkar.AUDIO_FINISHED").apply {
            setPackage(packageName)
        }
        sendBroadcast(intent)
    }

    private fun releasePlayer() {
        try {
            loudnessEnhancer?.release()
        } catch (_: Exception) {
        }
        loudnessEnhancer = null

        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP_AUDIO") {
            releasePlayer()
            notifyPreviewFinished()
            stopForeground(true)
            stopSelf()
            return START_NOT_STICKY
        }

        val soundIndex = intent?.getIntExtra("SOUND_INDEX", 1) ?: 1
        val isPreview = intent?.getBooleanExtra("IS_PREVIEW", false) ?: false

        if (isPreview) {
            playAudio(soundIndex, true, "")
            return START_NOT_STICKY
        }

        createNotificationChannel()
        val prefs = getSharedPreferences("AdhkarPrefs", Context.MODE_PRIVATE)
        val dhikrName = when (soundIndex) {
            1 -> "الصلاة على النبي 1"
            2 -> "الصلاة على النبي 2"
            3 -> "الصلاة على النبي 3"
            4 -> "التسبيح 1"
            5 -> "التسبيح 2"
            6 -> "أحب الكلام إلى الله"
            7 -> "لا إله إلا الله"
            8 -> "سيد الاستغفار"
            else -> prefs.getString("CUSTOM_NAME_$soundIndex", "ذكر مضاف") ?: "نفحـــات"
        }

        val notification = buildNotification(dhikrName)
        startForeground(101, notification)

        if (shouldSilenceAudio()) {
            finishAndLeaveTimedNotification(dhikrName)
            return START_NOT_STICKY
        }

        playAudio(soundIndex, false, dhikrName)
        return START_NOT_STICKY
    }

    private fun buildNotification(dhikrName: String): Notification {
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("نفحـــات")
            .setContentText(dhikrName)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(android.graphics.Color.parseColor("#115E3B"))
            .setLargeIcon(android.graphics.BitmapFactory.decodeResource(resources, R.drawable.app_icon))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setTimeoutAfter(60000L)
            .build()
    }

    private fun finishAndLeaveTimedNotification(dhikrName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_DETACH)
        } else {
            stopForeground(false)
        }
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(101, buildNotification(dhikrName))
        stopSelf()
    }

    private fun shouldSilenceAudio(): Boolean {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val filter = notificationManager.currentInterruptionFilter
            if (filter != NotificationManager.INTERRUPTION_FILTER_ALL) {
                return true
            }
        }

        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (audioManager.mode == AudioManager.MODE_IN_CALL ||
            audioManager.mode == AudioManager.MODE_IN_COMMUNICATION ||
            audioManager.mode == AudioManager.MODE_RINGTONE ||
            audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL
        ) {
            return true
        }

        return false
    }

    private fun playAudio(index: Int, isPreview: Boolean, dhikrName: String) {
        releasePlayer()

        val uri: Uri? = if (index >= 100) {
            val prefs = getSharedPreferences("AdhkarPrefs", Context.MODE_PRIVATE)
            val path = prefs.getString("CUSTOM_PATH_$index", null)
            val file = if (path != null) File(path) else null
            if (file != null && file.exists()) {
                Uri.fromFile(file)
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
            Uri.parse("android.resource://$packageName/$resId")
        }

        if (uri == null) {
            if (isPreview) {
                notifyPreviewFinished()
                stopSelf()
            } else {
                finishAndLeaveTimedNotification(dhikrName)
            }
            return
        }

        try {
            val attributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                // استخدام USAGE_ALARM للإشعارات يضمن صوتاً قوياً وواضحاً مع احترام وضع الصامت عبر shouldSilenceAudio
                .setUsage(if (isPreview) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_ALARM)
                .build()

            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(attributes)
                setDataSource(applicationContext, uri)
                setVolume(1.0f, 1.0f)
                prepare()

                // مضخم صوتي لرفع وضوح وقوة الصوت (+600 mB = +6dB) دون تشويش
                try {
                    loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                        setTargetGain(600)
                        enabled = true
                    }
                } catch (_: Exception) {
                }

                setOnCompletionListener {
                    releasePlayer()
                    if (isPreview) {
                        notifyPreviewFinished()
                        stopSelf()
                    } else {
                        finishAndLeaveTimedNotification(dhikrName)
                    }
                }
                start()
            }
        } catch (e: Exception) {
            releasePlayer()
            if (isPreview) {
                notifyPreviewFinished()
                stopSelf()
            } else {
                finishAndLeaveTimedNotification(dhikrName)
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "تنبيهات الأذكار",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                setSound(null, null)
            }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        releasePlayer()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
