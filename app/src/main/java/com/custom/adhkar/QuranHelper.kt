package com.custom.adhkar

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.SoundPool
import android.text.Editable
import android.text.TextWatcher
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.util.Locale
import kotlin.math.abs

object QuranHelper {

    private const val colorBg = "#F7F3E8"
    private const val colorCard = "#EFE8D5"
    private const val colorCardBorder = "#D5CBB3"
    private const val colorPrimary = "#115E3B"
    private const val colorPrimaryLight = "#E1EFE7"
    private const val colorTextDark = "#1E2421"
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
            soundPool?.play(flipSoundId, 0.85f, 0.85f, 1, 0, 1.0f)
        } catch (_: Exception) {
        }
    }

    private fun stripTashkeel(input: String): String {
        return input.replace(Regex("[\\u064B-\\u065F\\u0670\\u06D6-\\u06ED]"), "")
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
            .replace("ٱ", "ا")
            .replace("ى", "ي")
            .replace("ؤ", "ء")
            .replace("ئ", "ء")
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
                                cleanText = stripTashkeel(rawText),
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

    private fun loadPageBitmap(context: Context, pageNum: Int): Bitmap? {
        val fileName = String.format(Locale.US, "quran_pages/page_%03d.webp", pageNum)
        return try {
            context.assets.open(fileName).use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } catch (_: Exception) {
            null
        }
    }
    @SuppressLint("ClickableViewAccessibility")
    fun buildQuranTab(context: Context, container: LinearLayout, prefs: android.content.SharedPreferences) {
        initSound(context)
        loadQuranData(context)

        val pagesMap = cachedPages ?: emptyMap()
        val allAyas = cachedAllAyas ?: emptyList()
        val suras = cachedSuras ?: emptyList()

        val indexLayout = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        val readerLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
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

        val searchBox = EditText(context).apply {
            hint = "ابحث بكلمة في الآيات، اسم سورة، أو رقم صفحة..."
            textSize = 15f
            setTextColor(Color.parseColor(colorTextDark))
            setHintTextColor(Color.parseColor(colorTextMuted))
            background = cardBg("#FFFFFF", colorCardBorder, 32f)
            setPadding(26, 20, 26, 20)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 18 }
        }
        indexLayout.addView(searchBox)

        val listContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        indexLayout.addView(listContainer)

        var openPage: (Int, Boolean) -> Unit = { _, _ -> }

        fun renderIndexOrSearch(query: String) {
            listContainer.removeAllViews()
            val q = query.trim()

            if (q.isEmpty()) {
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
                    listContainer.addView(card)
                }
                return
            }

            val pageNum = q.toIntOrNull()
            if (pageNum != null && pageNum in 1..604) {
                val goCard = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = cardBg(colorPrimaryLight, colorPrimary, 32f)
                    setPadding(26, 22, 26, 22)
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16 }
                    setOnClickListener { openPage(pageNum, false) }
                }
                val tv = TextView(context).apply {
                    text = "📖 الانتقال مباشرة إلى صفحة ${toArabicDigits(pageNum)}"
                    textSize = 17f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor(colorPrimary))
                }
                goCard.addView(tv)
                listContainer.addView(goCard)
            }

            val cleanQ = stripTashkeel(q)
            val matchingSuras = suras.filter { stripTashkeel(it.name).contains(cleanQ) }
            for (sura in matchingSuras) {
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = cardBg(colorCard, colorPrimary, 32f)
                    setPadding(22, 18, 22, 18)
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 }
                    setOnClickListener { openPage(sura.startPage, false) }
                }
                val tv = TextView(context).apply {
                    text = "سورة ${sura.name} — صفحة ${toArabicDigits(sura.startPage)}"
                    textSize = 17f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor(colorPrimary))
                }
                card.addView(tv)
                listContainer.addView(card)
            }

            if (cleanQ.length >= 2) {
                val matchingAyas = allAyas.filter { it.cleanText.contains(cleanQ) }.take(40)
                if (matchingAyas.isNotEmpty()) {
                    val headerTv = TextView(context).apply {
                        text = "نتائج البحث في الآيات (${toArabicDigits(matchingAyas.size)}):"
                        textSize = 15f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.parseColor(colorTextMuted))
                        setPadding(8, 12, 8, 12)
                    }
                    listContainer.addView(headerTv)

                    for (aya in matchingAyas) {
                        val resCard = LinearLayout(context).apply {
                            orientation = LinearLayout.VERTICAL
                            background = cardBg(colorCard, colorCardBorder, 32f)
                            setPadding(24, 18, 24, 18)
                            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 12 }
                            setOnClickListener { openPage(aya.page, false) }
                        }
                        val metaTv = TextView(context).apply {
                            text = "سورة ${aya.suraName} • آية ${toArabicDigits(aya.ayaIndex)} • صفحة ${toArabicDigits(aya.page)}"
                            textSize = 13f
                            setTypeface(null, Typeface.BOLD)
                            setTextColor(Color.parseColor(colorPrimary))
                            setPadding(0, 0, 0, 8)
                        }
                        val ayaTv = TextView(context).apply {
                            text = aya.text
                            textSize = 17f
                            setLineSpacing(6f, 1.2f)
                            setTextColor(Color.parseColor(colorTextDark))
                        }
                        resCard.addView(metaTv)
                        resCard.addView(ayaTv)
                        listContainer.addView(resCard)
                    }
                }
            }
        }

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderIndexOrSearch(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        renderIndexOrSearch("")
        var currentPage = prefs.getInt("QURAN_LAST_PAGE", 1).coerceIn(1, 604)
        var soundEnabled = prefs.getBoolean("QURAN_FLIP_SOUND", true)
        var currentBitmap: Bitmap? = null

        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg(colorCard, colorCardBorder, 32f)
            setPadding(16, 14, 16, 14)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 14 }
        }

        val btnBack = Button(context).apply {
            text = "→ الفهرس"
            textSize = 13f
            isAllCaps = false
            setTextColor(Color.parseColor(colorTextDark))
            background = pillBg(colorBg, colorCardBorder)
            setPadding(16, 8, 16, 8)
            setOnClickListener {
                readerLayout.visibility = View.GONE
                indexLayout.visibility = View.VISIBLE
                updateBookmarkBanner()
            }
        }

        val pageInfoTv = TextView(context).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }

        val btnSound = Button(context).apply {
            text = if (soundEnabled) "🔊" else "🔇"
            textSize = 15f
            setPadding(0, 0, 0, 0)
            background = pillBg(colorBg, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(68, 68)
            setOnClickListener {
                soundEnabled = !soundEnabled
                prefs.edit().putBoolean("QURAN_FLIP_SOUND", soundEnabled).apply()
                text = if (soundEnabled) "🔊" else "🔇"
            }
        }

        topBar.addView(btnBack)
        topBar.addView(pageInfoTv)
        topBar.addView(btnSound)
        readerLayout.addView(topBar)

        val pageFrame = FrameLayout(context).apply {
            background = cardBg("#FFFDF7", "#C5B692", 24f)
            setPadding(10, 10, 10, 10)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16 }
        }

        val pageImageView = ImageView(context).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(-1, -2)
        }

        val missingImageTv = TextView(context).apply {
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colorTextMuted))
            setPadding(24, 120, 24, 120)
            visibility = View.GONE
        }

        pageFrame.addView(pageImageView)
        pageFrame.addView(missingImageTv)
        readerLayout.addView(pageFrame)

        val navRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val btnPrevPage = Button(context).apply {
            text = "→ السابقة"
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.parseColor(colorTextDark))
            background = pillBg(colorCard, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 10 }
        }

        val btnBookmark = Button(context).apply {
            text = "🔖 حفظ العلامة"
            textSize = 14f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(colorPrimary, null)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1.2f).apply { marginEnd = 10 }
        }

        val btnNextPage = Button(context).apply {
            text = "التالية ←"
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.parseColor(colorTextDark))
            background = pillBg(colorCard, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }

        navRow.addView(btnPrevPage)
        navRow.addView(btnBookmark)
        navRow.addView(btnNextPage)
        readerLayout.addView(navRow)

        fun animatePageTurn(isNext: Boolean, onMidFlip: () -> Unit) {
            playFlipSound(soundEnabled)
            val slideOut = if (isNext) 90f else -90f
            pageFrame.animate()
                .translationX(slideOut)
                .alpha(0.35f)
                .setDuration(140)
                .withEndAction {
                    onMidFlip()
                    pageFrame.translationX = -slideOut
                    pageFrame.animate()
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
                pageInfoTv.text = "سورة $firstSuraName  |  ${toArabicDigits(currentPage)} / ٦٠٤"

                val newBmp = loadPageBitmap(context, currentPage)
                if (newBmp != null) {
                    pageImageView.setImageBitmap(newBmp)
                    currentBitmap?.recycle()
                    currentBitmap = newBmp
                    pageImageView.visibility = View.VISIBLE
                    missingImageTv.visibility = View.GONE
                } else {
                    pageImageView.visibility = View.GONE
                    missingImageTv.visibility = View.VISIBLE
                    val expectedPath = String.format(Locale.US, "assets/quran_pages/page_%03d.webp", currentPage)
                    missingImageTv.text = "لم يتم العثور على صورة الصفحة:\n$expectedPath"
                }

                btnPrevPage.isEnabled = currentPage > 1
                btnPrevPage.alpha = if (currentPage > 1) 1f else 0.4f
                btnNextPage.isEnabled = currentPage < 604
                btnNextPage.alpha = if (currentPage < 604) 1f else 0.4f

                indexLayout.visibility = View.GONE
                readerLayout.visibility = View.VISIBLE
            }

            if (withAnimation) {
                animatePageTurn(targetPage > currentPage) { renderAction() }
            } else {
                renderAction()
            }
        }

        btnPrevPage.setOnClickListener { if (currentPage > 1) openPage(currentPage - 1, true) }
        btnNextPage.setOnClickListener { if (currentPage < 604) openPage(currentPage + 1, true) }
        btnBookmark.setOnClickListener {
            prefs.edit().putInt("QURAN_LAST_PAGE", currentPage).apply()
            Toast.makeText(context, "تم حفظ علامة التوقف عند صفحة ${toArabicDigits(currentPage)}", Toast.LENGTH_SHORT).show()
        }
        btnResume.setOnClickListener {
            openPage(prefs.getInt("QURAN_LAST_PAGE", 1), false)
        }

        val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null) return false
                val diffX = e2.x - e1.x
                val diffY = e2.y - e1.y
                if (abs(diffX) > abs(diffY) && abs(diffX) > 90 && abs(velocityX) > 100) {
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

        pageFrame.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true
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
