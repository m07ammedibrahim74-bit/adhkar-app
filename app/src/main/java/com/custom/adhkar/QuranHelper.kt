package com.custom.adhkar

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.*
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import kotlin.math.abs

object QuranHelper {

    private const val colorPrimary = "#115E3B"
    private const val colorGold = "#B8860B"

    data class AyaItem(
        val suraIndex: Int,
        val suraName: String,
        val ayaIndex: Int,
        val text: String,
        val cleanText: String,
        val page: Int
    )

    data class SuraInfo(
        val index: Int,
        val name: String,
        val ayaCount: Int,
        val startPage: Int
    )

    private var cachedPages: Map<Int, List<AyaItem>>? = null
    private var cachedAllAyas: List<AyaItem>? = null
    private var cachedSuras: List<SuraInfo>? = null

    private var soundPool: SoundPool? = null
    private var flipSoundId: Int = 0

    // أرقام بداية الأجزاء الـ 30 في مصحف المدينة (604 صفحة)
    private val juzStartPages = intArrayOf(
        1, 22, 42, 62, 82, 102, 121, 142, 162, 182,
        201, 222, 242, 262, 282, 302, 322, 342, 362, 382,
        402, 422, 442, 462, 482, 502, 522, 542, 562, 582
    )

    private fun getJuzForPage(page: Int): Int {
        for (i in juzStartPages.indices.reversed()) {
            if (page >= juzStartPages[i]) return i + 1
        }
        return 1
    }

    private fun initSound(context: Context) {
        if (soundPool != null) return
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            soundPool = SoundPool.Builder().setMaxStreams(2).setAudioAttributes(attrs).build()
            val resId = context.resources.getIdentifier("page_flip", "raw", context.packageName)
            if (resId != 0) {
                flipSoundId = soundPool?.load(context, resId, 1) ?: 0
            }
        } catch (_: Exception) {
        }
    }

    private fun playFlipSound() {
        if (flipSoundId == 0) return
        try {
            soundPool?.play(flipSoundId, 0.25f, 0.25f, 1, 0, 1.0f)
        } catch (_: Exception) {
        }
    }

    private fun normalizeArabic(input: String): String {
        return input
            .replace(Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0640]"), "")
            .replace(Regex("[أإآٱ]"), "ا")
            .replace("ى", "ي")
            .replace("ؤ", "ء")
            .replace("ئ", "ء")
            .replace("ة", "ه")
            .replace("لله", "الله")
    }

    private fun loadQuranData(context: Context) {
        if (cachedPages != null && cachedSuras != null) return
        val pagesMap = mutableMapOf<Int, MutableList<AyaItem>>()
        val allAyasList = mutableListOf<AyaItem>()
        val surasList = mutableListOf<SuraInfo>()

        try {
            val inputStream = context.assets.open("quran.xml")
            val parser = XmlPullParserFactory.newInstance().newPullParser()
            parser.setInput(inputStream, "UTF-8")

            var eventType = parser.eventType
            var curSuraIdx = 0
            var curSuraName = ""
            var curAyaCount = 0
            var curStartPage = 1

            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "sura" -> {
                            curSuraIdx = parser.getAttributeValue(null, "index")?.toIntOrNull() ?: 0
                            curSuraName = parser.getAttributeValue(null, "name") ?: ""
                            curAyaCount = 0
                            curStartPage = QuranPageMap.getPageForAya(curSuraIdx, 1)
                        }
                        "aya" -> {
                            val ayaIdx = parser.getAttributeValue(null, "index")?.toIntOrNull() ?: 0
                            val rawText = parser.getAttributeValue(null, "text") ?: ""
                            val page = QuranPageMap.getPageForAya(curSuraIdx, ayaIdx)
                            val item = AyaItem(
                                suraIndex = curSuraIdx,
                                suraName = curSuraName,
                                ayaIndex = ayaIdx,
                                text = rawText,
                                cleanText = normalizeArabic(rawText),
                                page = page
                            )
                            pagesMap.getOrPut(page) { mutableListOf() }.add(item)
                            allAyasList.add(item)
                            curAyaCount++
                        }
                    }
                } else if (eventType == XmlPullParser.END_TAG && parser.name == "sura") {
                    surasList.add(SuraInfo(curSuraIdx, curSuraName, curAyaCount, curStartPage))
                }
                eventType = parser.next()
            }
            inputStream.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        cachedPages = pagesMap
        cachedAllAyas = allAyasList
        cachedSuras = surasList
    }

    fun getAyaDetails(context: Context, suraIdx: Int, ayaIdx: Int): AyaItem? {
        loadQuranData(context)
        return cachedAllAyas?.firstOrNull { it.suraIndex == suraIdx && it.ayaIndex == ayaIdx }
    }

    var pendingJumpPage: Int? = null
    private var openPageRef: ((Int, Boolean) -> Unit)? = null

    fun jumpToPage(pageNum: Int) {
        if (openPageRef != null) {
            openPageRef?.invoke(pageNum, false)
        } else {
            pendingJumpPage = pageNum
        }
    }
    private fun buildMushafPageText(ayas: List<AyaItem>, isNightMode: Boolean): SpannableStringBuilder {
        val builder = SpannableStringBuilder()
        val bismillah = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ"
        val headerColor = Color.parseColor(if (isNightMode) "#6EE7B7" else colorPrimary)
        val goldColor = Color.parseColor(if (isNightMode) "#FCD34D" else colorGold)

        for ((idx, aya) in ayas.withIndex()) {
            if (aya.ayaIndex == 1) {
                if (idx > 0) builder.append("\n")
                val headerStart = builder.length
                builder.append("۞ سُورَةُ ${aya.suraName} ۞\n")
                builder.setSpan(ForegroundColorSpan(headerColor), headerStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                builder.setSpan(RelativeSizeSpan(0.95f), headerStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

                if (aya.suraIndex != 1 && aya.suraIndex != 9) {
                    val bisStart = builder.length
                    builder.append("$bismillah\n")
                    builder.setSpan(ForegroundColorSpan(goldColor), bisStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    builder.setSpan(RelativeSizeSpan(0.90f), bisStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }

            var cleanAyaText = aya.text
            if (aya.ayaIndex == 1 && aya.suraIndex != 1 && aya.suraIndex != 9 && cleanAyaText.startsWith(bismillah)) {
                cleanAyaText = cleanAyaText.removePrefix(bismillah).trim()
            }

            builder.append(cleanAyaText)
            builder.append(" ")

            val numStart = builder.length
            builder.append("﴿${toArabicDigits(aya.ayaIndex)}﴾ ")
            builder.setSpan(ForegroundColorSpan(headerColor), numStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            builder.setSpan(RelativeSizeSpan(0.88f), numStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return builder
    }

    @SuppressLint("ClickableViewAccessibility", "WrongConstant")
    fun buildQuranTab(
        context: Context,
        container: LinearLayout,
        prefs: android.content.SharedPreferences,
        onFullScreenChanged: (Boolean) -> Unit = {}
    ) {
        initSound(context)
        loadQuranData(context)

        val pagesMap = cachedPages ?: emptyMap()
        val allAyas = cachedAllAyas ?: emptyList()
        val suras = cachedSuras ?: emptyList()

        val quranTypeface = try {
            Typeface.createFromAsset(context.assets, "fonts/uthmanic.ttf")
        } catch (_: Exception) {
            Typeface.create("serif", Typeface.NORMAL)
        }

        var currentPage = prefs.getInt("QURAN_LAST_PAGE", 1).coerceIn(1, 604)
        var isNightMode = prefs.getBoolean("QURAN_NIGHT_MODE", false)
        var overlayVisible = false

        val readerLayout = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(-1, context.resources.displayMetrics.heightPixels)
        }

        // إطار صفحة المصحف
        val mushafPageFrame = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 18, 24, 12)
            layoutParams = FrameLayout.LayoutParams(-1, -1).apply {
                setMargins(14, 14, 14, 14)
            }
        }

        val textScrollView = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }

        val mushafTextView = TextView(context).apply {
            typeface = quranTypeface
            textSize = 22f
            setLineSpacing(14f, 1.35f)
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(8, 12, 8, 24)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                justificationMode = android.text.Layout.JUSTIFICATION_MODE_INTER_WORD
            }
        }
        textScrollView.addView(mushafTextView)

        // الشريط السفلي الدائم: الجزء • الصفحة • السورة الحالية
        val bottomInfoStrip = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(16, 10, 16, 10)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 8 }
        }
        val bottomStatusTv = TextView(context).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
        }
        bottomInfoStrip.addView(bottomStatusTv)

        mushafPageFrame.addView(textScrollView)
        mushafPageFrame.addView(bottomInfoStrip)
        // الشريط العلوي العائم (يظهر عند اللمس في أي مكان بالصفحة)
        val floatingTopBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg("#F2115E3B", "#B8860B", 32f)
            setPadding(20, 14, 20, 14)
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(-1, -2, Gravity.TOP).apply {
                setMargins(20, 28, 20, 0)
            }
        }

        val btnMainMenu = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 8, 16, 8)
            background = pillBg("#26FFFFFF", "#66F5E6B8")
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 12 }
        }
        val menuIconTv = TextView(context).apply {
            text = "☰  القائمة الرئيسية"
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        }
        btnMainMenu.addView(menuIconTv)

        val btnSearchIcon = Button(context).apply {
            text = "🔍 بحث"
            textSize = 14f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#115E3B"))
            background = pillBg("#F5E6B8", null)
            setPadding(22, 8, 22, 8)
            layoutParams = LinearLayout.LayoutParams(-2, 72)
        }

        floatingTopBar.addView(btnMainMenu)
        floatingTopBar.addView(btnSearchIcon)

        // لوحة البحث المنبثقة (تظهر عند الضغط على 🔍)
        val searchOverlay = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = cardBg("#FAFFFDF7", colorPrimary, 32f)
            setPadding(22, 22, 22, 22)
            layoutParams = FrameLayout.LayoutParams(-1, (context.resources.displayMetrics.heightPixels * 0.68).toInt(), Gravity.TOP).apply {
                setMargins(20, 120, 20, 0)
            }
        }

        val searchHeaderRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 }
        }
        val searchInput = EditText(context).apply {
            hint = "اكتب كلمة للبحث (مثل: الله) أو رقم صفحة..."
            textSize = 15f
            isSingleLine = true
            setTextColor(Color.parseColor("#181C1A"))
            setHintTextColor(Color.parseColor("#5A635E"))
            background = cardBg("#FFFFFF", "#D5CBB3", 24f)
            setPadding(20, 14, 20, 14)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 8 }
        }
        val btnCloseSearch = Button(context).apply {
            text = "✕"
            textSize = 16f
            setTextColor(Color.WHITE)
            background = pillBg("#B71C1C", null)
            layoutParams = LinearLayout.LayoutParams(72, 72)
        }
        searchHeaderRow.addView(searchInput)
        searchHeaderRow.addView(btnCloseSearch)

        val searchCountTv = TextView(context).apply {
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            setPadding(6, 0, 6, 8)
        }
        val searchScroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }
        val searchList = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        searchScroll.addView(searchList)
        searchOverlay.addView(searchHeaderRow)
        searchOverlay.addView(searchCountTv)
        searchOverlay.addView(searchScroll)
        var openPage: (Int, Boolean) -> Unit = { _, _ -> }

        fun applyThemeColors() {
            val bgHex = if (isNightMode) "#121614" else "#F7F3E8"
            val paperHex = if (isNightMode) "#1A201D" else "#FFFDF6"
            val textHex = if (isNightMode) "#E5ECE8" else "#181C1A"
            val stripBgHex = if (isNightMode) "#242D29" else "#F5EEDB"
            val stripTextHex = if (isNightMode) "#FCD34D" else colorPrimary

            readerLayout.setBackgroundColor(Color.parseColor(bgHex))
            mushafPageFrame.background = GradientDrawable().apply {
                setColor(Color.parseColor(paperHex))
                cornerRadius = 18f
                setStroke(6, Color.parseColor(colorGold))
            }
            mushafTextView.setTextColor(Color.parseColor(textHex))
            bottomInfoStrip.background = GradientDrawable().apply {
                setColor(Color.parseColor(stripBgHex))
                cornerRadius = 14f
                setStroke(2, Color.parseColor(colorGold))
            }
            bottomStatusTv.setTextColor(Color.parseColor(stripTextHex))
        }

        fun showSurasDialog() {
            val names = suras.map { "${toArabicDigits(it.index)}. سورة ${it.name}  (ص ${toArabicDigits(it.startPage)})" }.toTypedArray()
            android.app.AlertDialog.Builder(context)
                .setTitle("📖 فهرس السور")
                .setItems(names) { _, which -> openPage(suras[which].startPage, false) }
                .show()
        }

        fun showJuzDialog() {
            val juzNames = (1..30).map { j ->
                val p = juzStartPages[j - 1]
                "الجزء ${toArabicDigits(j)}  —  صفحة ${toArabicDigits(p)}"
            }.toTypedArray()
            android.app.AlertDialog.Builder(context)
                .setTitle("📑 الأجزاء الثلاثون")
                .setItems(juzNames) { _, which -> openPage(juzStartPages[which], false) }
                .show()
        }

        fun showGoToPageDialog() {
            val input = EditText(context).apply {
                inputType = android.text.InputType.TYPE_CLASS_NUMBER
                hint = "أدخل رقم الصفحة (١ - ٦٠٤)"
                gravity = Gravity.CENTER
                textSize = 18f
                setPadding(24, 24, 24, 24)
            }
            android.app.AlertDialog.Builder(context)
                .setTitle("🔢 الانتقال إلى صفحة")
                .setView(input)
                .setPositiveButton("انتقال") { _, _ ->
                    val p = input.text.toString().toIntOrNull()
                    if (p != null && p in 1..604) {
                        openPage(p, false)
                    } else {
                        Toast.makeText(context, "يرجى إدخال رقم بين 1 و 604", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("إلغاء", null)
                .show()
        }

        btnMainMenu.setOnClickListener {
            val nightLabel = if (isNightMode) "☀️ الوضع النهاري" else "🌙 الوضع الليلي"
            val savedBookmark = prefs.getInt("QURAN_BOOKMARK_PAGE", 1)
            val menuOptions = arrayOf(
                "📖 الفهرس (السور)",
                "📑 الأجزاء",
                "🔢 الصفحات (انتقال برقم الصفحة)",
                "🔖 حفظ علامة (على صفحة ${toArabicDigits(currentPage)})",
                "📌 انتقال إلى العلامة (صفحة ${toArabicDigits(savedBookmark)})",
                nightLabel
            )
            android.app.AlertDialog.Builder(context)
                .setTitle("☰ القائمة الرئيسية للمصحف")
                .setItems(menuOptions) { _, which ->
                    when (which) {
                        0 -> showSurasDialog()
                        1 -> showJuzDialog()
                        2 -> showGoToPageDialog()
                        3 -> {
                            prefs.edit().putInt("QURAN_BOOKMARK_PAGE", currentPage).apply()
                            Toast.makeText(context, "تم حفظ العلامة عند صفحة ${toArabicDigits(currentPage)}", Toast.LENGTH_SHORT).show()
                        }
                        4 -> {
                            val target = prefs.getInt("QURAN_BOOKMARK_PAGE", 1).coerceIn(1, 604)
                            openPage(target, false)
                        }
                        5 -> {
                            isNightMode = !isNightMode
                            prefs.edit().putBoolean("QURAN_NIGHT_MODE", isNightMode).apply()
                            applyThemeColors()
                            val ayas = pagesMap[currentPage] ?: emptyList()
                            mushafTextView.text = buildMushafPageText(ayas, isNightMode)
                        }
                    }
                }
                .show()
        }
        btnSearchIcon.setOnClickListener {
            searchOverlay.visibility = View.VISIBLE
            searchInput.requestFocus()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT)
        }

        btnCloseSearch.setOnClickListener {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(searchInput.windowToken, 0)
            searchInput.setText("")
            searchOverlay.visibility = View.GONE
        }

        searchInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val q = s?.toString()?.trim() ?: ""
                searchList.removeAllViews()
                if (q.isEmpty()) {
                    searchCountTv.text = ""
                    return
                }

                val pNum = q.toIntOrNull()
                if (pNum != null && pNum in 1..604) {
                    searchCountTv.text = "انتقال سريع:"
                    val goTv = TextView(context).apply {
                        text = "📖 الذهاب إلى صفحة ${toArabicDigits(pNum)}"
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.WHITE)
                        background = pillBg(colorPrimary, null)
                        setPadding(24, 16, 24, 16)
                        setOnClickListener {
                            btnCloseSearch.performClick()
                            openPage(pNum, false)
                        }
                    }
                    searchList.addView(goTv)
                    return
                }

                val cleanQ = normalizeArabic(q)
                if (cleanQ.length >= 2) {
                    val matches = allAyas.filter { it.cleanText.contains(cleanQ) }
                    searchCountTv.text = "عدد النتائج: (${toArabicDigits(matches.size)})"
                    for (aya in matches.take(150)) {
                        val card = LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            background = cardBg("#EFE8D5", "#D5CBB3", 20f)
                            setPadding(18, 12, 18, 12)
                            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 }
                            setOnClickListener {
                                btnCloseSearch.performClick()
                                openPage(aya.page, false)
                            }
                        }
                        val meta = TextView(context).apply {
                            text = "سورة ${aya.suraName} • آية ${toArabicDigits(aya.ayaIndex)} • صفحة ${toArabicDigits(aya.page)}"
                            textSize = 12f
                            setTypeface(null, Typeface.BOLD)
                            setTextColor(Color.parseColor(colorPrimary))
                        }
                        val body = TextView(context).apply {
                            text = aya.text
                            textSize = 15f
                            setTextColor(Color.parseColor("#181C1A"))
                        }
                        card.addView(meta)
                        card.addView(body)
                        searchList.addView(card)
                    }
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        readerLayout.addView(mushafPageFrame)
        readerLayout.addView(floatingTopBar)
        readerLayout.addView(searchOverlay)

        fun animatePageTurn(isNext: Boolean, onMidFlip: () -> Unit) {
            playFlipSound()
            val slideOut = if (isNext) 110f else -110f
            mushafPageFrame.animate()
                .translationX(slideOut)
                .alpha(0.35f)
                .setDuration(140)
                .withEndAction {
                    onMidFlip()
                    mushafPageFrame.translationX = -slideOut
                    mushafPageFrame.animate()
                        .translationX(0f)
                        .alpha(1f)
                        .setDuration(170)
                        .start()
                }
                .start()
        }

        openPage = { pageNum, withAnimation ->
            val targetPage = pageNum.coerceIn(1, 604)
            val renderAction = {
                currentPage = targetPage
                prefs.edit().putInt("QURAN_LAST_PAGE", currentPage).apply()

                val ayas = pagesMap[currentPage] ?: emptyList()
                val suraName = ayas.firstOrNull()?.suraName ?: ""
                val juzNum = getJuzForPage(currentPage)

                bottomStatusTv.text = "الجزء ${toArabicDigits(juzNum)}   •   صفحة ${toArabicDigits(currentPage)} / ٦٠٤   •   سورة $suraName"

                applyThemeColors()
                mushafTextView.text = buildMushafPageText(ayas, isNightMode)
                textScrollView.scrollTo(0, 0)
                onFullScreenChanged(true)
            }

            if (withAnimation) {
                animatePageTurn(targetPage > currentPage) { renderAction() }
            } else {
                renderAction()
            }
        }

        val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (searchOverlay.visibility == View.VISIBLE) {
                    btnCloseSearch.performClick()
                    return true
                }
                overlayVisible = !overlayVisible
                floatingTopBar.visibility = if (overlayVisible) View.VISIBLE else View.GONE
                return true
            }

            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null) return false
                val diffX = e2.x - e1.x
                val diffY = e2.y - e1.y
                if (abs(diffX) > abs(diffY) && abs(diffX) > 70 && abs(velocityX) > 80) {
                    if (diffX > 0 && currentPage < 604) {
                        openPage(currentPage + 1, true)
                        return true
                    } else if (diffX < 0 && currentPage > 1) {
                        openPage(currentPage - 1, true)
                        return true
                    }
                }
                return false
            }
        })

        textScrollView.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            false
        }

        val initialPage = pendingJumpPage ?: prefs.getInt("QURAN_LAST_PAGE", 1)
        pendingJumpPage = null
        openPage(initialPage, false)

        openPageRef = openPage
        container.addView(readerLayout)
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
