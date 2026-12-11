package com.custom.adhkar

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.SoundPool
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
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
    @SuppressLint("ClickableViewAccessibility")
    fun buildQuranTab(context: Context, container: LinearLayout, prefs: android.content.SharedPreferences) {
        initSound(context)
        loadQuranData(context)

        val pagesMap = cachedPages ?: emptyMap()
        val allAyas = cachedAllAyas ?: emptyList()
        val suras = cachedSuras ?: emptyList()

        if (pagesMap.isEmpty() || suras.isEmpty()) {
            val err = TextView(context).apply {
                text = "تعذر تحميل المصحف (تأكد من وجود quran.xml في assets)"
                textSize = 16f
                gravity = Gravity.CENTER
                setTextColor(Color.RED)
                setPadding(20, 40, 20, 40)
            }
            container.addView(err)
            return
        }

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
            background = cardBg(colorCard, colorCardBorder, 32f)
            setPadding(26, 20, 26, 20)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 18 }
        }
        indexLayout.addView(searchBox)

        val listContainer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        indexLayout.addView(listContainer)

        lateinit var openPage: (Int, Boolean) -> Unit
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
                        textSize = 15f
                        gravity = Gravity.CENTER
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.WHITE)
                        background = pillBg(colorPrimary, null)
                        layoutParams = LinearLayout.LayoutParams(74, 74).apply { marginEnd = 18 }
                    }

                    val nameTv = TextView(context).apply {
                        text = "سورة ${sura.name}"
                        textSize = 18f
                        setTypeface(null, Typeface.BOLD)
                        setTextColor(Color.parseColor(colorTextDark))
                        layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                    }

                    val pageTv = TextView(context).apply {
                        text = "صفحة ${toArabicDigits(sura.startPage)}"
                        textSize = 14f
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
        var fontSize = prefs.getFloat("QURAN_TEXT_SIZE", 21f)
        var soundEnabled = prefs.getBoolean("QURAN_FLIP_SOUND", true)
        var foldScale = 1f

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
            layoutParams = LinearLayout.LayoutParams(68, 68).apply { marginEnd = 6 }
            setOnClickListener {
                soundEnabled = !soundEnabled
                prefs.edit().putBoolean("QURAN_FLIP_SOUND", soundEnabled).apply()
                text = if (soundEnabled) "🔊" else "🔇"
            }
        }

        val versesTv = TextView(context).apply {
            textSize = fontSize
            setLineSpacing(14f, 1.42f)
            setTextColor(Color.parseColor(colorTextDark))
        }

        val btnFontMinus = Button(context).apply {
            text = "ع-"
            textSize = 12f
            setPadding(0, 0, 0, 0)
            setTextColor(Color.parseColor(colorPrimary))
            background = pillBg(colorBg, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(68, 68).apply { marginEnd = 6 }
            setOnClickListener {
                if (fontSize > 16f) {
                    fontSize -= 2f
                    prefs.edit().putFloat("QURAN_TEXT_SIZE", fontSize).apply()
                    versesTv.textSize = fontSize
                }
            }
        }

        val btnFontPlus = Button(context).apply {
            text = "ع+"
            textSize = 15f
            setPadding(0, 0, 0, 0)
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(colorPrimary, null)
            layoutParams = LinearLayout.LayoutParams(68, 68)
            setOnClickListener {
                if (fontSize < 34f) {
                    fontSize += 2f
                    prefs.edit().putFloat("QURAN_TEXT_SIZE", fontSize).apply()
                    versesTv.textSize = fontSize
                }
            }
        }

        topBar.addView(btnBack)
        topBar.addView(pageInfoTv)
        topBar.addView(btnSound)
        topBar.addView(btnFontMinus)
        topBar.addView(btnFontPlus)
        readerLayout.addView(topBar)

        // إطار صفحة المصحف مع رسم الورقة المطوية في الزاوية العلوية اليسرى
        val pageFrame = object : FrameLayout(context) {
            private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#35000000")
                style = Paint.Style.FILL
            }
            private val foldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E3D8BC")
                style = Paint.Style.FILL
            }
            private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor(colorCardBorder)
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }

            override fun dispatchDraw(canvas: Canvas) {
                super.dispatchDraw(canvas)
                val foldSize = 68f * foldScale
                if (foldSize > 4f) {
                    // ظل خفيف أسفل الورقة المطوية
                    val shadowPath = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(foldSize + 10f, 0f)
                        lineTo(0f, foldSize + 10f)
                        close()
                    }
                    canvas.drawPath(shadowPath, shadowPaint)

                    // مثلث الورقة المطوية نفسه
                    val foldPath = Path().apply {
                        moveTo(foldSize, 0f)
                        lineTo(foldSize, foldSize)
                        lineTo(0f, foldSize)
                        close()
                    }
                    canvas.drawPath(foldPath, foldPaint)
                    canvas.drawPath(foldPath, borderPaint)
                }
            }
        }.apply {
            background = cardBg(colorCard, colorCardBorder, 32f)
            elevation = 4f
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16 }
        }

        val pageContent = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 28)
        }
        pageContent.addView(versesTv)
        pageFrame.addView(pageContent)
        readerLayout.addView(pageFrame)
        val navRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 }
        }
        val btnPrevPage = Button(context).apply {
            text = "→ السابقة"
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.parseColor(colorTextDark))
            background = pillBg(colorCard, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 8 }
        }
        val btnBookmark = Button(context).apply {
            text = "🔖 حفظ العلامة"
            textSize = 14f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(colorPrimary, null)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1.2f).apply { marginEnd = 8 }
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
            foldScale = 2.4f
            pageFrame.invalidate()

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
                        .withEndAction {
                            foldScale = 1f
                            pageFrame.invalidate()
                        }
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

                val sb = SpannableStringBuilder()
                var lastSuraIdx = -1

                for (aya in ayas) {
                    if (aya.suraIndex != lastSuraIdx) {
                        if (sb.isNotEmpty()) sb.append("\n\n")
                        val headerStart = sb.length
                        sb.append("۞ سُورَةُ ${aya.suraName} ۞\n")
                        sb.setSpan(ForegroundColorSpan(Color.parseColor(colorPrimary)), headerStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        sb.setSpan(StyleSpan(Typeface.BOLD), headerStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

                        if (aya.ayaIndex == 1 && aya.suraIndex != 1 && aya.suraIndex != 9) {
                            val bisStart = sb.length
                            sb.append("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ\n")
                            sb.setSpan(ForegroundColorSpan(Color.parseColor(colorPrimary)), bisStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            sb.setSpan(StyleSpan(Typeface.BOLD), bisStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        lastSuraIdx = aya.suraIndex
                    }

                    var cleanAya = aya.text
                    if (aya.ayaIndex == 1 && aya.suraIndex != 1 && aya.suraIndex != 9) {
                        cleanAya = cleanAya
                            .removePrefix("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ ")
                            .removePrefix("بِسْمِ اللَّهِ الرَّحْمَنِ الرَّحِيمِ ")
                            .removePrefix("بسم الله الرحمن الرحيم ")
                    }

                    sb.append(cleanAya).append(" ")
                    val badge = "﴿${toArabicDigits(aya.ayaIndex)}﴾ "
                    val bStart = sb.length
                    sb.append(badge)
                    sb.setSpan(ForegroundColorSpan(Color.parseColor(colorPrimary)), bStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }

                versesTv.text = sb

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

        // دعم السحب بالإصبع يميناً ويساراً لتقليب الصفحات
        val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null) return false
                val diffX = e2.x - e1.x
                val diffY = e2.y - e1.y
                if (abs(diffX) > abs(diffY) && abs(diffX) > 90 && abs(velocityX) > 100) {
                    if (diffX > 0 && currentPage < 604) {
                        // السحب لليمين يفتح الصفحة التالية في المصحف العربي
                        openPage(currentPage + 1, true)
                        return true
                    } else if (diffX < 0 && currentPage > 1) {
                        // السحب لليسار يعود للصفحة السابقة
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
