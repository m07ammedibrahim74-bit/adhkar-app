package com.custom.adhkar

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.widget.*
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

object QuranHelper {

    private const val colorBg = "#F7F3E8"
    private const val colorCard = "#EFE8D5"
    private const val colorCardBorder = "#D5CBB3"
    private const val colorPrimary = "#115E3B"
    private const val colorPrimaryLight = "#E1EFE7"
    private const val colorTextDark = "#1E2421"
    private const val colorTextMuted = "#5A635E"

    data class Aya(val index: Int, val text: String)
    data class Sura(val index: Int, val name: String, val ayas: List<Aya>)

    private var cachedSuras: List<Sura>? = null

    private fun loadQuran(context: Context): List<Sura> {
        cachedSuras?.let { return it }
        val surasList = mutableListOf<Sura>()
        try {
            val inputStream = context.assets.open("quran.xml")
            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(inputStream, "UTF-8")

            var eventType = parser.eventType
            var currentSuraIndex = 0
            var currentSuraName = ""
            var currentAyas = mutableListOf<Aya>()

            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "sura" -> {
                            currentSuraIndex = parser.getAttributeValue(null, "index")?.toIntOrNull() ?: 0
                            currentSuraName = parser.getAttributeValue(null, "name") ?: ""
                            currentAyas = mutableListOf()
                        }
                        "aya" -> {
                            val ayaIdx = parser.getAttributeValue(null, "index")?.toIntOrNull() ?: 0
                            val ayaText = parser.getAttributeValue(null, "text") ?: ""
                            currentAyas.add(Aya(ayaIdx, ayaText))
                        }
                    }
                } else if (eventType == XmlPullParser.END_TAG && parser.name == "sura") {
                    surasList.add(Sura(currentSuraIndex, currentSuraName, currentAyas))
                }
                eventType = parser.next()
            }
            inputStream.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        cachedSuras = surasList
        return surasList
    }
    fun buildQuranTab(context: Context, container: LinearLayout, prefs: android.content.SharedPreferences) {
        val suras = loadQuran(context)
        if (suras.isEmpty()) {
            val err = TextView(context).apply {
                text = "تعذر تحميل ملف المصحف (تأكد من وجود quran.xml في assets)"
                textSize = 16f
                gravity = Gravity.CENTER
                setTextColor(Color.RED)
                setPadding(20, 40, 20, 40)
            }
            container.addView(err)
            return
        }

        val indexLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        val readerLayout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        // بطاقة متابعة الورد
        val bookmarkCard = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg(colorPrimaryLight, colorPrimary, 36f)
            setPadding(28, 22, 28, 22)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 }
        }
        val bookmarkText = TextView(context).apply {
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val btnResume = Button(context).apply {
            text = "متابعة ◀"
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = pillBg(colorPrimary, null)
            setPadding(24, 10, 24, 10)
        }
        bookmarkCard.addView(bookmarkText)
        bookmarkCard.addView(btnResume)

        fun updateBookmarkBanner() {
            val savedIdx = prefs.getInt("QURAN_LAST_SURA", 1)
            val savedSura = suras.find { it.index == savedIdx } ?: suras.first()
            bookmarkText.text = "علامة التوقف: سورة ${savedSura.name}"
        }
        updateBookmarkBanner()
        indexLayout.addView(bookmarkCard)

        // مربع البحث
        val searchBox = EditText(context).apply {
            hint = "ابحث باسم السورة (مثال: الكهف، الملك)..."
            textSize = 16f
            setTextColor(Color.parseColor(colorTextDark))
            setHintTextColor(Color.parseColor(colorTextMuted))
            background = cardBg(colorCard, colorCardBorder, 32f)
            setPadding(28, 20, 28, 20)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 }
        }
        indexLayout.addView(searchBox)

        val surasContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        indexLayout.addView(surasContainer)

        lateinit var openSuraReader: (Sura) -> Unit

        fun renderSuraList(query: String) {
            surasContainer.removeAllViews()
            val cleanQuery = query.trim()
            val filtered = if (cleanQuery.isEmpty()) suras else suras.filter { it.name.contains(cleanQuery) }

            for (sura in filtered) {
                val card = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = cardBg(colorCard, colorCardBorder, 32f)
                    setPadding(24, 20, 24, 20)
                    layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 14 }
                    setOnClickListener { openSuraReader(sura) }
                }

                val numBadge = TextView(context).apply {
                    text = "${sura.index}"
                    textSize = 15f
                    gravity = Gravity.CENTER
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.WHITE)
                    background = pillBg(colorPrimary, null)
                    layoutParams = LinearLayout.LayoutParams(76, 76).apply { marginEnd = 20 }
                }

                val nameTv = TextView(context).apply {
                    text = "سورة ${sura.name}"
                    textSize = 19f
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor(colorTextDark))
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
                }

                val countTv = TextView(context).apply {
                    text = "${sura.ayas.size} آية"
                    textSize = 14f
                    setTextColor(Color.parseColor(colorTextMuted))
                }

                card.addView(numBadge)
                card.addView(nameTv)
                card.addView(countTv)
                surasContainer.addView(card)
            }
        }

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                renderSuraList(s?.toString() ?: "")
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        renderSuraList("")

        // شاشة قراءة السورة
        var fontSize = prefs.getFloat("QURAN_TEXT_SIZE", 22f)
        var currentSura: Sura = suras.first()

        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg(colorCard, colorCardBorder, 36f)
            setPadding(20, 16, 20, 16)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 }
        }

        val btnBack = Button(context).apply {
            text = "→ الفهرس"
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.parseColor(colorTextDark))
            background = pillBg(colorBg, colorCardBorder)
            setPadding(20, 10, 20, 10)
            setOnClickListener {
                readerLayout.visibility = View.GONE
                indexLayout.visibility = View.VISIBLE
                updateBookmarkBanner()
            }
        }

        val readerTitle = TextView(context).apply {
            textSize = 19f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }

        val versesTv = TextView(context).apply {
            textSize = fontSize
            setLineSpacing(16f, 1.45f)
            setTextColor(Color.parseColor(colorTextDark))
        }

        val btnFontMinus = Button(context).apply {
            text = "ع-"
            textSize = 13f
            setPadding(0, 0, 0, 0)
            setTextColor(Color.parseColor(colorPrimary))
            background = pillBg(colorBg, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(76, 72).apply { marginEnd = 8 }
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
            textSize = 16f
            setPadding(0, 0, 0, 0)
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(colorPrimary, null)
            layoutParams = LinearLayout.LayoutParams(76, 72)
            setOnClickListener {
                if (fontSize < 36f) {
                    fontSize += 2f
                    prefs.edit().putFloat("QURAN_TEXT_SIZE", fontSize).apply()
                    versesTv.textSize = fontSize
                }
            }
        }

        topBar.addView(btnBack)
        topBar.addView(readerTitle)
        topBar.addView(btnFontMinus)
        topBar.addView(btnFontPlus)
        readerLayout.addView(topBar)

        val bismillahBox = TextView(context).apply {
            text = "بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ"
            textSize = 21f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            background = cardBg(colorPrimaryLight, colorPrimary, 32f)
            setPadding(24, 18, 24, 18)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 }
        }
        readerLayout.addView(bismillahBox)

        val versesCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg(colorCard, colorCardBorder, 36f)
            setPadding(28, 28, 28, 28)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 }
        }
        versesCard.addView(versesTv)
        readerLayout.addView(versesCard)

        val btnSaveBookmark = Button(context).apply {
            text = "🔖 حفظ علامة التوقف عند هذه السورة"
            textSize = 16f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(colorPrimary, null)
            setPadding(20, 20, 20, 20)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16 }
            setOnClickListener {
                prefs.edit().putInt("QURAN_LAST_SURA", currentSura.index).apply()
                Toast.makeText(context, "تم حفظ علامة التوقف عند سورة ${currentSura.name}", Toast.LENGTH_SHORT).show()
            }
        }
        readerLayout.addView(btnSaveBookmark)

        val navRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 }
        }
        val btnPrevSura = Button(context).apply {
            text = "→ السورة السابقة"
            textSize = 15f
            isAllCaps = false
            setTextColor(Color.parseColor(colorTextDark))
            background = pillBg(colorCard, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = 10 }
        }
        val btnNextSura = Button(context).apply {
            text = "السورة التالية ←"
            textSize = 15f
            isAllCaps = false
            setTextColor(Color.parseColor(colorTextDark))
            background = pillBg(colorCard, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        navRow.addView(btnPrevSura)
        navRow.addView(btnNextSura)
        readerLayout.addView(navRow)

        openSuraReader = { sura ->
            currentSura = sura
            readerTitle.text = "سورة ${sura.name}"
            bismillahBox.visibility = if (sura.index == 1 || sura.index == 9) View.GONE else View.VISIBLE

            val sb = SpannableStringBuilder()
            for (aya in sura.ayas) {
                var cleanText = aya.text
                if (aya.index == 1 && sura.index != 1 && sura.index != 9) {
                    cleanText = cleanText
                        .removePrefix("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ ")
                        .removePrefix("بِسْمِ اللَّهِ الرَّحْمَنِ الرَّحِيمِ ")
                        .removePrefix("بسم الله الرحمن الرحيم ")
                }
                sb.append(cleanText).append(" ")
                val badge = "﴿${toArabicDigits(aya.index)}﴾ "
                val start = sb.length
                sb.append(badge)
                sb.setSpan(
                    ForegroundColorSpan(Color.parseColor(colorPrimary)),
                    start,
                    sb.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            versesTv.text = sb

            btnPrevSura.isEnabled = sura.index > 1
            btnPrevSura.alpha = if (sura.index > 1) 1f else 0.4f
            btnPrevSura.setOnClickListener {
                suras.find { it.index == sura.index - 1 }?.let { openSuraReader(it) }
            }

            btnNextSura.isEnabled = sura.index < suras.size
            btnNextSura.alpha = if (sura.index < suras.size) 1f else 0.4f
            btnNextSura.setOnClickListener {
                suras.find { it.index == sura.index + 1 }?.let { openSuraReader(it) }
            }

            indexLayout.visibility = View.GONE
            readerLayout.visibility = View.VISIBLE
        }

        btnResume.setOnClickListener {
            val savedIdx = prefs.getInt("QURAN_LAST_SURA", 1)
            val savedSura = suras.find { it.index == savedIdx } ?: suras.first()
            openSuraReader(savedSura)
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
