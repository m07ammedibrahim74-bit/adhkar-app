package com.custom.adhkar

import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private val adhkarList = listOf(
        "الصلاة على النبي 1",
        "الصلاة على النبي 2",
        "الصلاة على النبي 3",
        "التسبيح 1",
        "التسبيح 2",
        "أحب الكلام إلى الله",
        "لا إله إلا الله",
        "سيد الاستغفار"
    )

    private val freqLabels = arrayOf(
        "كل 15 دقيقة",
        "كل 30 دقيقة",
        "كل ساعة",
        "يومياً - صباحاً فقط",
        "يومياً - مساءً فقط",
        "يومياً - صباحاً ومساءً"
    )

       private var customContainer: android.widget.LinearLayout? = null

    private val pickAudioLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            askNameForAudio(uri)
        }
    }

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = 5894

        val prefs = getSharedPreferences("AdhkarPrefs", MODE_PRIVATE)
        val scroll = android.widget.ScrollView(this).apply {
            isFillViewport = true
            setBackgroundResource(R.drawable.background)
        }
        val root = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(36, 48, 36, 48)
        }
        val title = android.widget.TextView(this).apply {
            text = "نفحات إيمانية"
            textSize = 32f
            gravity = android.view.Gravity.CENTER
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.WHITE)
        }
        val subtitle = android.widget.TextView(this).apply {
            text = "(تصميم محمد الدسوقي)"
            textSize = 21f
            gravity = android.view.Gravity.CENTER
            setTextColor(android.graphics.Color.parseColor("#E0E0E0"))
            setPadding(0, 4, 0, 22)
        }
        root.addView(title); root.addView(subtitle)

        val tabBar = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            layoutParams = android.widget.LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 }
        }
        val tabNames = listOf("الصلاة على النبي", "التسبيح والتهليل", "كنوز الأذكار")
        val tabs = mutableListOf<android.widget.Button>()
        val pages = List(3) {
            android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                visibility = if (it == 0) android.view.View.VISIBLE else android.view.View.GONE
            }
        }
        tabNames.forEachIndexed { tIdx, tName ->
            val tabBtn = android.widget.Button(this).apply {
                text = tName
                textSize = 15f
                setTextColor(android.graphics.Color.WHITE)
                background = roundedBg(if (tIdx == 0) "#D4AF37" else "#6605261D", 18f)
                layoutParams = android.widget.LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = if (tIdx < 2) 8 else 0 }
                setOnClickListener {
                    tabs.forEachIndexed { i, b -> b.background = roundedBg(if (i == tIdx) "#D4AF37" else "#6605261D", 18f) }
                    pages.forEachIndexed { i, p -> p.visibility = if (i == tIdx) android.view.View.VISIBLE else android.view.View.GONE }
                }
            }
            tabs.add(tabBtn); tabBar.addView(tabBtn)
        }
        root.addView(tabBar)

        adhkarList.forEachIndexed { idx, name ->
            val id = idx + 1
            val targetPage = when (id) {
                1, 2, 3 -> 0
                4, 5, 7 -> 1
                else -> 2
            }
            pages[targetPage].addView(createDhikrCard(prefs, id, name, isCustom = false))
        }
        pages.forEach { root.addView(it) }

        val btnMyAdhkar = android.widget.Button(this).apply {
            text = "أذكاري (إضافة أذكار خاصة)"
            textSize = 19f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.WHITE)
            background = roundedBg("#D4AF37", 24f)
            setPadding(0, 18, 0, 18)
            layoutParams = android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 }
            setOnClickListener { showMyAdhkarDialog() }
        }
        root.addView(btnMyAdhkar)

        val btnAbout = android.widget.Button(this).apply {
            text = "عن التطبيق"
            textSize = 19f
            setTextColor(android.graphics.Color.WHITE)
            background = roundedBg("#9905261D", 24f)
            layoutParams = android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 }
            setOnClickListener { showAboutDialog() }
        }
        root.addView(btnAbout)

        scroll.addView(root)
        setContentView(scroll)
        askPermissions()
    }

    private fun showMyAdhkarDialog() {
        val dlg = android.app.Dialog(this)
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)

        val frame = android.widget.FrameLayout(this).apply { setBackgroundResource(R.drawable.background) }
        val overlay = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(32, 36, 32, 32)
            setBackgroundColor(android.graphics.Color.parseColor("#B3000000"))
        }
        val header = android.widget.TextView(this).apply {
            text = "أذكاري الخاصة"
            textSize = 24f
            gravity = android.view.Gravity.CENTER
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.parseColor("#D4AF37"))
            setPadding(0, 0, 0, 20)
        }
        val btnAdd = android.widget.Button(this).apply {
            text = "+ إضافة ذكر جديد (ملف صوتي)"
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.WHITE)
            background = roundedBg("#1B5E20", 20f)
            setPadding(0, 18, 0, 18)
            layoutParams = android.widget.LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 }
            setOnClickListener { promptAddCustomDhikr() }
        }
        val listScroll = android.widget.ScrollView(this).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(-1, (resources.displayMetrics.heightPixels * 0.52).toInt())
        }
        customContainer = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
        }
        refreshCustomList()
        listScroll.addView(customContainer)

        val btnClose = android.widget.Button(this).apply {
            text = "إغلاق"
            textSize = 18f
            setTextColor(android.graphics.Color.WHITE)
            background = roundedBg("#9905261D", 20f)
            layoutParams = android.widget.LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 }
            setOnClickListener { stopAudioPreview(); dlg.dismiss() }
        }

        overlay.addView(header); overlay.addView(btnAdd); overlay.addView(listScroll); overlay.addView(btnClose)
        frame.addView(overlay)
        dlg.setContentView(frame)
        val width = (resources.displayMetrics.widthPixels * 0.94).toInt()
        dlg.window?.setLayout(width, -2)
        dlg.show()
    }

        private var playingId: Int = -1
    private var playingBtn: android.widget.Button? = null

    private fun createDhikrCard(prefs: android.content.SharedPreferences, id: Int, name: String, isCustom: Boolean): android.widget.LinearLayout {
        val card = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(28, 24, 28, 24)
            background = roundedBg("#9905261D", 24f)
            layoutParams = android.widget.LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 }
        }
        val sw = android.widget.Switch(this).apply {
            text = name
            textSize = 22f
            setTextColor(android.graphics.Color.WHITE)
            isChecked = prefs.getBoolean("ACTIVE_$id", false)
            styleSwitchBlue(this, isChecked)
        }
        card.addView(sw)

        val row = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.HORIZONTAL
            setPadding(0, 16, 0, 0)
        }
        val btnTime = android.widget.Button(this).apply {
            text = formatScheduleText(prefs, id)
            textSize = 14f
            setTextColor(android.graphics.Color.WHITE)
            background = roundedBg("#1B5E20", 18f)
            layoutParams = android.widget.LinearLayout.LayoutParams(0, -2, 1.5f).apply { marginEnd = 10 }
        }
        val btnPlay = android.widget.Button(this).apply {
            text = if (playingId == id) "إيقاف الصوت" else "تجربة الصوت"
            textSize = 14f
            setTextColor(android.graphics.Color.WHITE)
            background = roundedBg(if (playingId == id) "#C62828" else "#2E7D32", 18f)
            layoutParams = android.widget.LinearLayout.LayoutParams(0, -2, 1f)
        }
        row.addView(btnTime); row.addView(btnPlay)

        if (isCustom) {
            val btnDel = android.widget.Button(this).apply {
                text = "حذف"
                textSize = 14f
                setTextColor(android.graphics.Color.WHITE)
                background = roundedBg("#B71C1C", 18f)
                layoutParams = android.widget.LinearLayout.LayoutParams(0, -2, 0.7f).apply { marginStart = 10 }
                setOnClickListener {
                    if (playingId == id) stopAudioPreview()
                    deleteCustomDhikr(id)
                }
            }
            row.addView(btnDel)
        }
        card.addView(row)

        sw.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("ACTIVE_$id", isChecked).apply()
            styleSwitchBlue(sw, isChecked)
            if (isChecked) AdhkarReceiver.scheduleForSound(this, id) else AdhkarReceiver.cancelForSound(this, id)
        }
        btnPlay.setOnClickListener {
            if (playingId == id) {
                stopAudioPreview()
            } else {
                playingBtn?.apply {
                    text = "تجربة الصوت"
                    background = roundedBg("#2E7D32", 18f)
                }
                playingId = id
                playingBtn = btnPlay
                btnPlay.text = "إيقاف الصوت"
                btnPlay.background = roundedBg("#C62828", 18f)

                val intent = android.content.Intent(this, AudioPlayerService::class.java).apply { putExtra("SOUND_INDEX", id); putExtra("IS_PREVIEW", true) }
                startService(intent)

            }
        }
        btnTime.setOnClickListener {
            android.app.AlertDialog.Builder(this).setTitle("موعد وتكرار: $name").setItems(freqLabels) { _, which ->
                val h = prefs.getInt("HOUR_$id", 9); val m = prefs.getInt("MIN_$id", 0)
                android.app.TimePickerDialog(this, { _, selH, selM -> saveSchedule(prefs, id, which, selH, selM, btnTime, sw) }, h, m, false).show()
            }.show()
        }
        return card
    }

    private fun stopAudioPreview() {
        val stopIntent = android.content.Intent(this, AudioPlayerService::class.java).apply { action = "STOP_AUDIO" }
        startService(stopIntent)
        playingBtn?.apply {
            text = "تجربة الصوت"
            background = roundedBg("#2E7D32", 18f)
        }
        playingId = -1
        playingBtn = null
    }


       private fun promptAddCustomDhikr() {
        pickAudioLauncher.launch("audio/*")
    }

    private fun askNameForAudio(uri: Uri) {
        val defaultName = getFileNameFromUri(uri).substringBeforeLast(".")
        val input = android.widget.EditText(this).apply {
            setText(defaultName)
            setSelection(text.length)
            hint = "اكتب اسم الذكر هنا"
            textSize = 18f
            setPadding(32, 24, 32, 24)
        }
        android.app.AlertDialog.Builder(this)
            .setTitle("تسمية الذكر")
            .setMessage("اكتب الاسم الذي سيظهر به الذكر في التطبيق:")
            .setView(input)
            .setPositiveButton("حفظ الذكر") { _, _ ->
                val name = input.text.toString().trim().ifEmpty { "ذكر مضاف" }
                saveNewCustomDhikr(name, uri)
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun getFileNameFromUri(uri: Uri): String {
        var name = "ذكر مضاف"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) name = cursor.getString(idx)
        }
        return name
    }

    private fun saveNewCustomDhikr(name: String, uri: Uri) {
        val prefs = getSharedPreferences("AdhkarPrefs", MODE_PRIVATE)
        val nextId = prefs.getInt("NEXT_CUSTOM_ID", 100)
        try {
            val destFile = File(filesDir, "custom_dhikr_$nextId.mp3")
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output -> input.copyTo(output) }
            }
            val customStr = prefs.getString("CUSTOM_IDS", "") ?: ""
            val newIds = (customStr.split(",").filter { it.isNotBlank() } + nextId.toString()).joinToString(",")
            prefs.edit()
                .putInt("NEXT_CUSTOM_ID", nextId + 1)
                .putString("CUSTOM_IDS", newIds)
                .putString("CUSTOM_NAME_$nextId", name)
                .putString("CUSTOM_PATH_$nextId", destFile.absolutePath)
                .apply()
            refreshCustomList()
            android.widget.Toast.makeText(this, "تمت إضافة الذكر بنجاح", android.widget.Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            android.widget.Toast.makeText(this, "حدث خطأ أثناء حفظ الملف الصوتي", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun deleteCustomDhikr(id: Int) {
        val prefs = getSharedPreferences("AdhkarPrefs", MODE_PRIVATE)
        AdhkarReceiver.cancelForSound(this, id)
        val path = prefs.getString("CUSTOM_PATH_$id", null)
        if (path != null) File(path).delete()
        val customStr = prefs.getString("CUSTOM_IDS", "") ?: ""
        val newIds = customStr.split(",").filter { it.isNotBlank() && it.toIntOrNull() != id }.joinToString(",")
        prefs.edit()
            .putString("CUSTOM_IDS", newIds)
            .remove("CUSTOM_NAME_$id")
            .remove("CUSTOM_PATH_$id")
            .remove("ACTIVE_$id")
            .apply()
        refreshCustomList()
    }

    private fun refreshCustomList() {
        val container = customContainer ?: return
        container.removeAllViews()
        val prefs = getSharedPreferences("AdhkarPrefs", MODE_PRIVATE)
        val customStr = prefs.getString("CUSTOM_IDS", "") ?: ""
        val ids = customStr.split(",").mapNotNull { it.toIntOrNull() }
        for (id in ids) {
            val name = prefs.getString("CUSTOM_NAME_$id", "ذكر مضاف") ?: "ذكر مضاف"
            container.addView(createDhikrCard(prefs, id, name, isCustom = true))
        }
    }

    private fun styleSwitchBlue(sw: android.widget.Switch, isChecked: Boolean) {
        val thumbColor = if (isChecked) android.graphics.Color.parseColor("#2196F3") else android.graphics.Color.parseColor("#BDBDBD")
        val trackColor = if (isChecked) android.graphics.Color.parseColor("#90CAF9") else android.graphics.Color.parseColor("#757575")
        sw.thumbDrawable?.setTint(thumbColor)
        sw.trackDrawable?.setTint(trackColor)
    }

    private fun showAboutDialog() {
        val dlg = android.app.Dialog(this)
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val frame = android.widget.FrameLayout(this).apply { setBackgroundResource(R.drawable.background) }
        val overlay = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(44, 52, 44, 44)
            setBackgroundColor(android.graphics.Color.parseColor("#B3000000"))
        }
        val dlgTitle = android.widget.TextView(this).apply {
            text = "عن التطبيق: نفحات إيمانية"
            textSize = 24f
            gravity = android.view.Gravity.CENTER
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.parseColor("#D4AF37"))
            setPadding(0, 0, 0, 24)
        }
        val dlgMsg = android.widget.TextView(this).apply {
            text = "الإصدار: 1.0\nمن تصميم / محمد الدسوقي\n\nاللهم اجعل هذا العمل خالصاً لوجهك الكريم، واغفر لصاحبه ولمن ساهم فيه ولوالديه، وارزقهم شفاعة حبيبك المصطفى ﷺ."
            textSize = 21f
            gravity = android.view.Gravity.CENTER
            setLineSpacing(10f, 1.15f)
            setTextColor(android.graphics.Color.WHITE)
            setPadding(0, 0, 0, 36)
        }
        val btnOk = android.widget.Button(this).apply {
            text = "آمين"
            textSize = 20f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(android.graphics.Color.WHITE)
            background = roundedBg("#D4AF37", 20f)
            setPadding(0, 18, 0, 18)
            layoutParams = android.widget.LinearLayout.LayoutParams(-1, -2)
            setOnClickListener { dlg.dismiss() }
        }
        overlay.addView(dlgTitle); overlay.addView(dlgMsg); overlay.addView(btnOk)
        frame.addView(overlay)
        dlg.setContentView(frame)
        dlg.setCancelable(false)
        val width = (resources.displayMetrics.widthPixels * 0.92).toInt()
        dlg.window?.setLayout(width, -2)
        dlg.show()
    }

    private fun saveSchedule(p: android.content.SharedPreferences, id: Int, freq: Int, h: Int, m: Int, btn: android.widget.Button, sw: android.widget.Switch) {
        p.edit().putInt("FREQ_$id", freq).putInt("HOUR_$id", h).putInt("MIN_$id", m).putBoolean("ACTIVE_$id", true).apply()
        btn.text = formatScheduleText(p, id); sw.isChecked = true
        AdhkarReceiver.scheduleForSound(this, id)
    }

    private fun formatScheduleText(p: android.content.SharedPreferences, id: Int): String {
        val freq = p.getInt("FREQ_$id", AdhkarReceiver.FREQ_1H)
        val h = p.getInt("HOUR_$id", 9); val m = p.getInt("MIN_$id", 0)
        val label = freqLabels.getOrElse(freq) { "كل ساعة" }
        val h12 = if (h % 12 == 0) 12 else h % 12
        return String.format("%s (%02d:%02d)", label, h12, m)
    }

    private fun roundedBg(hex: String, r: Float) = android.graphics.drawable.GradientDrawable().apply {
        setColor(android.graphics.Color.parseColor(hex)); cornerRadius = r
    }

        @android.annotation.SuppressLint("BatteryLife")
    private fun askPermissions() {
        if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 100)
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val am = getSystemService(ALARM_SERVICE) as android.app.AlarmManager
            if (!am.canScheduleExactAlarms()) startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
        }
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            val pm = getSystemService(POWER_SERVICE) as android.os.PowerManager
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                val intent = android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$packageName")
                }
                startActivity(intent)
            }
        }
    }
}
