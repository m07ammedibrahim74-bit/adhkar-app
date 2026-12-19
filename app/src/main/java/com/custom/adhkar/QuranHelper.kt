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

    private const val colorBg = "#F7F3E8"
    private const val colorPaper = "#FFFDF6"
    private const val colorCard = "#EFE8D5"
    private const val colorCardBorder = "#D5CBB3"
    private const val colorPrimary = "#115E3B"
    private const val colorGold = "#B8860B"
    private const val colorPrimaryLight = "#E1EFE7"
    private const val colorTextDark = "#181C1A"
    private const val colorTextMuted = "#5A635E"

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

    private fun playFlipSound(enabled: Boolean) {
        if (!enabled || flipSoundId == 0) return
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

    private fun buildMushafPageText(ayas: List<AyaItem>): SpannableStringBuilder {
        val builder = SpannableStringBuilder()
        val bismillah = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ"

        for ((idx, aya) in ayas.withIndex()) {
            if (aya.ayaIndex == 1) {
                if (idx > 0) builder.append("\n")
                val headerStart = builder.length
                builder.append("۞ سُورَةُ ${aya.suraName} ۞\n")
                builder.setSpan(ForegroundColorSpan(Color.parseColor(colorPrimary)), headerStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                builder.setSpan(RelativeSizeSpan(0.95f), headerStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

                if (aya.suraIndex != 1 && aya.suraIndex != 9) {
                    val bisStart = builder.length
                    builder.append("$bismillah\n")
                    builder.setSpan(ForegroundColorSpan(Color.parseColor(colorGold)), bisStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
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
            builder.setSpan(ForegroundColorSpan(Color.parseColor(colorPrimary)), numStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            builder.setSpan(RelativeSizeSpan(0.88f), numStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return builder
    }

    private fun mushafFrameBg(): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(colorPaper))
            cornerRadius = 18f
            setStroke(6, Color.parseColor(colorGold))
        }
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

        val indexLayout = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val readerLayout = FrameLayout(context).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor(colorBg))
            layoutParams = LinearLayout.LayoutParams(-1, context.resources.displayMetrics.heightPixels)
        }

        val bookmarkCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg(colorPrimaryLight, colorPrimary, 36f)
            setPadding(24, 20, 24, 20)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 18 }
        }
        val bookmarkText = TextView(context).apply {
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val btnResume = Button(context).apply {
            text = "متابعة الورد ◀"
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = pillBg(colorPrimary, null)
            setPadding(20, 10, 20, 10)
        }
        bookmarkCard.addView(bookmarkText)
        bookmarkCard.addView(btnResume)

        fun updateBookmarkBanner() {
            val savedPage = prefs.getInt("QURAN_LAST_PAGE", 1).coerceIn(1, 604)
            val firstAya = pagesMap[savedPage]?.firstOrNull()
            val suraLabel = if (firstAya != null) "سورة ${firstAya.suraName}" else ""
            bookmarkText.text = "علامة التوقف: صفحة ${toArabicDigits(savedPage)} ($suraLabel)"
        }
        updateBookmarkBanner()
        indexLayout.addView(bookmarkCard)

        val indexListContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        indexLayout.addView(indexListContainer)

        var openPage: (Int, Boolean) -> Unit = { _, _ -> }

        for (sura in suras) {
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = cardBg(colorCard, colorCardBorder, 32f)
                setPadding(22, 18, 22, 18)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 }
                setOnClickListener { openPage(sura.startPage, false) }
            }
            val numBadge = TextView(context).apply {
                text = toArabicDigits(sura.index)
                textSize = 14f
                gravity = Gravity.CENTER
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                background = pillBg(colorPrimary, null)
                layoutParams = LinearLayout.LayoutParams(68, 68).apply { marginEnd = 16 }
            }
            val nameTv = TextView(context).apply {
                text = "سورة ${sura.name}"
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor(colorTextDark))
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            }
            val pageTv = TextView(context).apply {
                text = "ص ${toArabicDigits(sura.startPage)}"
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor(colorPrimary))
            }
            card.addView(numBadge)
            card.addView(nameTv)
            card.addView(pageTv)
            indexListContainer.addView(card)
        }

        var currentPage = prefs.getInt("QURAN_LAST_PAGE", 1).coerceIn(1, 604)
        var soundEnabled = prefs.getBoolean("QURAN_FLIP_SOUND", true)
        var overlayVisible = true

        val mushafPageFrame = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = mushafFrameBg()
            setPadding(24, 18, 24, 18)
            layoutParams = FrameLayout.LayoutParams(-1, -1).apply {
                setMargins(16, 16, 16, 16)
            }
        }

        val pageHeaderRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12, 8, 12, 12)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F5EEDB"))
                cornerRadius = 14f
                setStroke(2, Color.parseColor(colorGold))
            }
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 }
        }
        val headerSuraTv = TextView(context).apply {
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val headerPageTv = TextView(context).apply {
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorGold))
        }
        pageHeaderRow.addView(headerSuraTv)
        pageHeaderRow.addView(headerPageTv)

        val textScrollView = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }

        val mushafTextView = TextView(context).apply {
            typeface = quranTypeface
            textSize = 22f
            setLineSpacing(14f, 1.35f)
            setTextColor(Color.parseColor(colorTextDark))
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(8, 8, 8, 80)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                justificationMode = android.text.Layout.JUSTIFICATION_MODE_INTER_WORD
            }
        }
        textScrollView.addView(mushafTextView)

        mushafPageFrame.addView(pageHeaderRow)
        mushafPageFrame.addView(textScrollView)
        val searchResultsOverlay = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            background = cardBg("#FAFFFDF7", colorPrimary, 28f)
            setPadding(20, 20, 20, 20)
            layoutParams = FrameLayout.LayoutParams(-1, (context.resources.displayMetrics.heightPixels * 0.58).toInt(), Gravity.BOTTOM).apply {
                setMargins(20, 0, 20, 145)
            }
        }

        val searchResultsTitle = TextView(context).apply {
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            setPadding(4, 0, 4, 10)
        }
        val searchResultsScroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }
        val searchResultsList = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        searchResultsScroll.addView(searchResultsList)
        searchResultsOverlay.addView(searchResultsTitle)
        searchResultsOverlay.addView(searchResultsScroll)

        val floatingBottomBar = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg("#F2EFE8D5", colorPrimary, 32f)
            setPadding(16, 12, 16, 12)
            layoutParams = FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
                setMargins(16, 0, 16, 20)
            }
        }

        val bottomSearchBox = EditText(context).apply {
            hint = "🔍 ابحث عن آية، كلمة (مثل: الله)، أو رقم صفحة..."
            textSize = 14f
            isSingleLine = true
            setTextColor(Color.parseColor(colorTextDark))
            setHintTextColor(Color.parseColor(colorTextMuted))
            background = cardBg("#FFFFFF", colorCardBorder, 24f)
            setPadding(20, 12, 20, 12)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 10 }
        }

        val controlsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val btnBack = Button(context).apply {
            text = "→ الفهرس"
            textSize = 13f
            isAllCaps = false
            setTextColor(Color.parseColor(colorTextDark))
            background = pillBg(colorBg, colorCardBorder)
            setPadding(16, 6, 16, 6)
            setOnClickListener {
                searchResultsOverlay.visibility = View.GONE
                bottomSearchBox.setText("")
                readerLayout.visibility = View.GONE
                indexLayout.visibility = View.VISIBLE
                onFullScreenChanged(false)
                updateBookmarkBanner()
            }
        }

        val bottomPageInfoTv = TextView(context).apply {
            textSize = 14f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }

        val btnBookmark = Button(context).apply {
            text = "🔖"
            textSize = 15f
            setPadding(0, 0, 0, 0)
            background = pillBg(colorPrimary, null)
            layoutParams = LinearLayout.LayoutParams(64, 64).apply { marginEnd = 8 }
            setOnClickListener {
                prefs.edit().putInt("QURAN_LAST_PAGE", currentPage).apply()
                Toast.makeText(context, "تم حفظ علامة التوقف عند صفحة ${toArabicDigits(currentPage)}", Toast.LENGTH_SHORT).show()
            }
        }

        val btnSound = Button(context).apply {
            text = if (soundEnabled) "🔊" else "🔇"
            textSize = 14f
            setPadding(0, 0, 0, 0)
            background = pillBg(colorBg, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(64, 64)
            setOnClickListener {
                soundEnabled = !soundEnabled
                prefs.edit().putBoolean("QURAN_FLIP_SOUND", soundEnabled).apply()
                text = if (soundEnabled) "🔊" else "🔇"
            }
        }

        controlsRow.addView(btnBack)
        controlsRow.addView(bottomPageInfoTv)
        controlsRow.addView(btnBookmark)
        controlsRow.addView(btnSound)

        floatingBottomBar.addView(bottomSearchBox)
        floatingBottomBar.addView(controlsRow)
        bottomSearchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val q = s?.toString()?.trim() ?: ""
                searchResultsList.removeAllViews()

                if (q.isEmpty()) {
                    searchResultsOverlay.visibility = View.GONE
                    return
                }

                val pageNum = q.toIntOrNull()
                if (pageNum != null && pageNum in 1..604) {
                    searchResultsTitle.text = "انتقال سريع:"
                    val goBtn = TextView(context).apply {
                        text = "📖 الذهاب إلى صفحة ${toArabicDigits(pageNum)}"
                        textSize = 16f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.WHITE)
                        background = pillBg(colorPrimary, null)
                        setPadding(24, 16, 24, 16)
                        setOnClickListener {
                            bottomSearchBox.setText("")
                            searchResultsOverlay.visibility = View.GONE
                            openPage(pageNum, false)
                        }
                    }
                    searchResultsList.addView(goBtn)
                    searchResultsOverlay.visibility = View.VISIBLE
                    return
                }

                val cleanQ = normalizeArabic(q)
                if (cleanQ.length >= 2) {
                    val matches = allAyas.filter { it.cleanText.contains(cleanQ) }
                    searchResultsTitle.text = "تم العثور على (${toArabicDigits(matches.size)}) نتيجة:"
                    searchResultsOverlay.visibility = View.VISIBLE

                    val displayList = matches.take(150)
                    for (aya in displayList) {
                        val itemCard = LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            background = cardBg(colorCard, colorCardBorder, 20f)
                            setPadding(18, 12, 18, 12)
                            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 }
                            setOnClickListener {
                                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                imm?.hideSoftInputFromWindow(bottomSearchBox.windowToken, 0)
                                bottomSearchBox.setText("")
                                searchResultsOverlay.visibility = View.GONE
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
                            setTextColor(Color.parseColor(colorTextDark))
                        }
                        itemCard.addView(meta)
                        itemCard.addView(body)
                        searchResultsList.addView(itemCard)
                    }
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        readerLayout.addView(mushafPageFrame)
        readerLayout.addView(searchResultsOverlay)
        readerLayout.addView(floatingBottomBar)

        fun animatePageTurn(isNext: Boolean, onMidFlip: () -> Unit) {
            playFlipSound(soundEnabled)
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
                val firstSuraName = ayas.firstOrNull()?.suraName ?: ""
                headerSuraTv.text = "سورة $firstSuraName"
                headerPageTv.text = "صفحة ${toArabicDigits(currentPage)}"
                bottomPageInfoTv.text = "${toArabicDigits(currentPage)} / ٦٠٤"

                mushafTextView.text = buildMushafPageText(ayas)
                textScrollView.scrollTo(0, 0)

                indexLayout.visibility = View.GONE
                readerLayout.visibility = View.VISIBLE
                onFullScreenChanged(true)
            }

            if (withAnimation) {
                animatePageTurn(targetPage > currentPage) { renderAction() }
            } else {
                renderAction()
            }
        }

        btnResume.setOnClickListener {
            openPage(prefs.getInt("QURAN_LAST_PAGE", 1), false)
        }

        val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (searchResultsOverlay.visibility == View.VISIBLE) {
                    searchResultsOverlay.visibility = View.GONE
                    return true
                }
                overlayVisible = !overlayVisible
                floatingBottomBar.visibility = if (overlayVisible) View.VISIBLE else View.GONE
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

        openPageRef = openPage
        pendingJumpPage?.let { p ->
            pendingJumpPage = null
            openPage(p, false)
        }

        container.addView(indexLayout)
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
