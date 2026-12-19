package com.custom.adhkar

import android.content.Context
import android.content.SharedPreferences
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.widget.*

object TasbeehHelper {

    private const val colorCard = "#EFE8D5"
    private const val colorCardBorder = "#D5CBB3"
    private const val colorPrimary = "#115E3B"
    private const val colorPrimaryDark = "#093B24"
    private const val colorPrimaryLight = "#E1EFE7"
    private const val colorGold = "#B8860B"
    private const val colorTextDark = "#1E2421"
    private const val colorTextMuted = "#5A635E"

    private val phrases = listOf(
        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ",
        "أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ وَأَتُوبُ إِلَيْهِ",
        "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ",
        "سُبْحَانَ اللَّهِ",
        "الْحَمْدُ لِلَّهِ",
        "لَا إِلَهَ إِلَّا اللَّهُ",
        "اللَّهُ أَكْبَرُ",
        "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ"
    )

    private val targets = listOf(33, 100, 1000, 0)
    private val targetLabels = listOf("٣٣", "١٠٠", "١٠٠٠", "مفتوح ∞")

    fun buildTasbeehTab(
        context: Context,
        container: LinearLayout,
        prefs: SharedPreferences
    ) {
        var currentPhraseIdx = prefs.getInt("TASBEEH_PHRASE_IDX", 0).coerceIn(0, phrases.lastIndex)
        var targetIdx = prefs.getInt("TASBEEH_TARGET_IDX", 0).coerceIn(0, targets.lastIndex)
        var count = prefs.getInt("QUICK_TASBEEH_$currentPhraseIdx", 0)
        var totalAllTime = prefs.getInt("TASBEEH_TOTAL_ALL", count)
        var vibrationEnabled = prefs.getBoolean("TASBEEH_VIBRATION", true)

        val phraseCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = cardBg("#FFFDF6", colorGold, 36f)
            setPadding(24, 24, 24, 24)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 18 }
        }

        val phraseTv = TextView(context).apply {
            text = phrases[currentPhraseIdx]
            textSize = 23f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setLineSpacing(10f, 1.3f)
            setTextColor(Color.parseColor(colorPrimary))
            setPadding(8, 8, 8, 18)
        }

        val btnChangePhrase = Button(context).apply {
            text = "تغيير الذكر ⇄"
            textSize = 14f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            background = pillBg(colorPrimaryLight, colorPrimary)
            setPadding(28, 10, 28, 10)
        }

        phraseCard.addView(phraseTv)
        phraseCard.addView(btnChangePhrase)
        container.addView(phraseCard)

        val toolsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 }
        }

        val btnTarget = Button(context).apply {
            text = "الهدف: ${targetLabels[targetIdx]}"
            textSize = 14f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorTextDark))
            background = pillBg(colorCard, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(0, 84, 1.2f).apply { marginEnd = 10 }
        }

        val btnVibrate = Button(context).apply {
            text = if (vibrationEnabled) "📳 اهتزاز" else "📴 صامت"
            textSize = 13f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            background = pillBg(colorCard, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(0, 84, 1f).apply { marginEnd = 10 }
        }

        val btnReset = Button(context).apply {
            text = "🔄 تصفير"
            textSize = 13f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#B71C1C"))
            background = pillBg("#FDECEC", "#E5A9A9")
            layoutParams = LinearLayout.LayoutParams(0, 84, 1f)
        }

        toolsRow.addView(btnTarget)
        toolsRow.addView(btnVibrate)
        toolsRow.addView(btnReset)
        container.addView(toolsRow)
        val circleSize = (context.resources.displayMetrics.widthPixels * 0.68).toInt().coerceAtMost(620)

        val bigButtonContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = bigCircleDrawable()
            elevation = 14f
            layoutParams = LinearLayout.LayoutParams(circleSize, circleSize).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = 10
                bottomMargin = 24
            }
        }

        val countTv = TextView(context).apply {
            text = toArabicDigits(count)
            textSize = 54f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        }

        val progressHintTv = TextView(context).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#F5E6B8"))
            setPadding(0, 8, 0, 0)
        }

        val tapInstructionTv = TextView(context).apply {
            text = "اضغط هنا للتسبيح"
            textSize = 13f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#BFE3D0"))
            setPadding(0, 12, 0, 0)
        }

        bigButtonContainer.addView(countTv)
        bigButtonContainer.addView(progressHintTv)
        bigButtonContainer.addView(tapInstructionTv)
        container.addView(bigButtonContainer)

        val statsTv = TextView(context).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorTextMuted))
            background = cardBg(colorCard, colorCardBorder, 28f)
            setPadding(20, 16, 20, 16)
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        container.addView(statsTv)

        fun updateDisplay() {
            countTv.text = toArabicDigits(count)
            val target = targets[targetIdx]
            if (target > 0) {
                val remainder = count % target
                val rounds = count / target
                progressHintTv.text = "الدورة: ${toArabicDigits(remainder)} / ${toArabicDigits(target)}  (الدورات: ${toArabicDigits(rounds)})"
            } else {
                progressHintTv.text = "تسبيح مفتوح"
            }
            statsTv.text = "إجمالي تسبيحاتك الكلي: ${toArabicDigits(totalAllTime)} تسبيحة"
        }
        updateDisplay()

        bigButtonContainer.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(70).start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
                }
            }
            false
        }

        bigButtonContainer.setOnClickListener { v ->
            count++
            totalAllTime++
            prefs.edit()
                .putInt("QUICK_TASBEEH_$currentPhraseIdx", count)
                .putInt("TASBEEH_TOTAL_ALL", totalAllTime)
                .apply()

            if (vibrationEnabled) {
                val target = targets[targetIdx]
                if (target > 0 && count % target == 0) {
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    Toast.makeText(context, "ما شاء الله! أتممت ${toArabicDigits(target)} تسبيحة", Toast.LENGTH_SHORT).show()
                } else {
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
            }
            updateDisplay()
        }

        btnChangePhrase.setOnClickListener {
            android.app.AlertDialog.Builder(context)
                .setTitle("اختر الذكر للتسبيح")
                .setItems(phrases.toTypedArray()) { _, which ->
                    currentPhraseIdx = which
                    prefs.edit().putInt("TASBEEH_PHRASE_IDX", currentPhraseIdx).apply()
                    phraseTv.text = phrases[currentPhraseIdx]
                    count = prefs.getInt("QUICK_TASBEEH_$currentPhraseIdx", 0)
                    updateDisplay()
                }
                .show()
        }

        btnTarget.setOnClickListener {
            targetIdx = (targetIdx + 1) % targets.size
            prefs.edit().putInt("TASBEEH_TARGET_IDX", targetIdx).apply()
            btnTarget.text = "الهدف: ${targetLabels[targetIdx]}"
            updateDisplay()
        }

        btnVibrate.setOnClickListener {
            vibrationEnabled = !vibrationEnabled
            prefs.edit().putBoolean("TASBEEH_VIBRATION", vibrationEnabled).apply()
            btnVibrate.text = if (vibrationEnabled) "📳 اهتزاز" else "📴 صامت"
        }

        btnReset.setOnClickListener {
            if (count > 0) {
                android.app.AlertDialog.Builder(context)
                    .setTitle("تصفير العداد")
                    .setMessage("هل تريد تصفير عداد هذا الذكر؟")
                    .setPositiveButton("نعم، صفّر") { _, _ ->
                        count = 0
                        prefs.edit().putInt("QUICK_TASBEEH_$currentPhraseIdx", 0).apply()
                        updateDisplay()
                    }
                    .setNegativeButton("إلغاء", null)
                    .show()
            }
        }
    }

    private fun bigCircleDrawable(): LayerDrawable {
        val outerRing = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(colorPrimaryDark))
            setStroke(8, Color.parseColor(colorGold))
        }
        val innerCircle = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#187A4E"), Color.parseColor(colorPrimary))
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(3, Color.parseColor("#80F5E6B8"))
        }
        return LayerDrawable(arrayOf(outerRing, innerCircle)).apply {
            setLayerInset(1, 14, 14, 14, 22)
        }
    }

    private fun toArabicDigits(num: Int): String {
        val arabicChars = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        return num.toString().map { if (it.isDigit()) arabicChars[it - '0'] else it }.joinToString("")
    }

    private fun pillBg(fillHex: String, strokeHex: String?) = GradientDrawable().apply {
        setColor(Color.parseColor(fillHex))
        cornerRadius = 50f
        if (strokeHex != null) setStroke(2, Color.parseColor(strokeHex))
    }

    private fun cardBg(fillHex: String, strokeHex: String, radius: Float) = GradientDrawable().apply {
        setColor(Color.parseColor(fillHex))
        cornerRadius = radius
        setStroke(2, Color.parseColor(strokeHex))
    }
}
