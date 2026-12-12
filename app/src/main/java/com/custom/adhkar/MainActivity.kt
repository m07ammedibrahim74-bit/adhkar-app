package com.custom.adhkar

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream

class MainActivity : AppCompatActivity() {

    private val colorBg = "#F7F3E8"
    private val colorCard = "#EFE8D5"
    private val colorCardBorder = "#D5CBB3"
    private val colorPrimary = "#115E3B"
    private val colorPrimaryDark = "#093B24"
    private val colorPrimaryLight = "#E1EFE7"
    private val colorTextDark = "#1E2421"
    private val colorTextMuted = "#5A635E"
    private val colorDanger = "#B71C1C"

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

    data class ReadDhikr(val title: String, val text: String, val targetCount: Int)

    private val readableAdhkar = listOf(
        ReadDhikr(
            "سيد الاستغفار",
            "اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَهَ إِلَّا أَنْتَ، خَلَقْتَنِي وَأَنَا عَبْدُكَ، وَأَنَا عَلَى عَهْدِكَ وَوَعْدِكَ مَا اسْتَطَعْتُ، أَعُوذُ بِكَ مِنْ شَرِّ مَا صَنَعْتُ، أَبُوءُ لَكَ بِنِعْمَتِكَ عَلَيَّ، وَأَبُوءُ لَكَ بِذَنْبِي فَاغْفِرْ لِي، فَإِنَّهُ لَا يَغْفِرُ الذُّنُوبَ إِلَّا أَنْتَ.",
            1
        ),
        ReadDhikr(
            "أذكار الصباح والمساء",
            "بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ وَهُوَ السَّمِيعُ الْعَلِيمُ.",
            3
        ),
        ReadDhikr(
            "الرضا بالله رباً",
            "رَضِيتُ بِاللَّهِ رَبًّا، وَبِالْإِسْلَامِ دِينًا، وَبِمُحَمَّدٍ ﷺ نَبِيًّا.",
            3
        ),
        ReadDhikr(
            "التسبيح المضاعف",
            "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ: عَدَدَ خَلْقِهِ، وَرِضَا نَفْسِهِ، وَزِنَةَ عَرْشِهِ، وَمِدَادَ كَلِمَاتِهِ.",
            3
        ),
        ReadDhikr(
            "الصلاة على النبي ﷺ",
            "اللَّهُمَّ صَلِّ وَسَلِّمْ وَبَارِكْ عَلَى نَبِيِّنَا مُحَمَّدٍ وَعَلَى آلِهِ وَصَحْبِهِ أَجْمَعِينَ.",
            10
        ),
        ReadDhikr(
            "الباقيات الصالحات",
            "سُبْحَانَ اللَّهِ، وَالْحَمْدُ لِلَّهِ، وَلَا إِلَهَ إِلَّا اللَّهُ، وَاللَّهُ أَكْبَرُ.",
            33
        ),
        ReadDhikr(
            "الاستغفار والتوبة",
            "أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ الَّذِي لَا إِلَهَ إِلَّا هُوَ الْحَيَّ الْقَيُّومَ وَأَتُوبُ إِلَيْهِ.",
            100
        )
    )

    private var customContainer: LinearLayout? = null
    private var playingId: Int = -1
    private var playingBtn: Button? = null
    private var readTextSize = 19f
    private val readTextViews = mutableListOf<TextView>()

    private val pickAudioLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            askNameForAudio(uri)
        }
    }
    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        window.statusBarColor = Color.parseColor(colorBg)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }

        val prefs = getSharedPreferences("AdhkarPrefs", MODE_PRIVATE)
        readTextSize = prefs.getFloat("READ_TEXT_SIZE", 19f)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.parseColor(colorBg))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(34, 40, 34, 44)
        }

        val title = TextView(this).apply {
            text = "نفحـــات"
            textSize = 34f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            setPadding(0, 0, 0, 4)
        }
        val subtitle = TextView(this).apply {
            text = "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor(colorTextMuted))
            setPadding(0, 0, 0, 24)
        }
        root.addView(title)
        root.addView(subtitle)

        val sectionHeaderBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = card3DBg("#E6F2EB", "#CBE0D4", "#8DB59E", 36f, 8)
            setPadding(24, 16, 24, 22)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 22 }
        }
        val currentSectionTitle = TextView(this).apply {
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val btnHome = Button(this).apply {
            text = "🏠 الرئيسية"
            textSize = 14f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(colorPrimary, null)
            setPadding(24, 10, 24, 10)
        }
        sectionHeaderBar.addView(currentSectionTitle)
        sectionHeaderBar.addView(btnHome)
        root.addView(sectionHeaderBar)

        val dashboardGrid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val pages = List(4) {
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                visibility = View.GONE
            }
        }

        val topWirdCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = card3DBg("#E5F2EA", "#CCE3D5", "#86B098", 38f, 10)
            setPadding(26, 20, 26, 28)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 22 }
        }
        val topWirdText = TextView(this).apply {
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val topWirdBadge = TextView(this).apply {
            text = "متابعة ◀"
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(colorPrimary, null)
            setPadding(20, 10, 20, 10)
        }
        topWirdCard.addView(topWirdText)
        topWirdCard.addView(topWirdBadge)

        fun refreshDashboardStats() {
            val lastPage = prefs.getInt("QURAN_LAST_PAGE", 1).coerceIn(1, 604)
            topWirdText.text = "📖 ورد المصحف: وصلت إلى صفحة $lastPage / 604"
        }
        refreshDashboardStats()

        fun showHomeDashboard() {
            refreshDashboardStats()
            pages.forEach { it.visibility = View.GONE }
            sectionHeaderBar.visibility = View.GONE
            dashboardGrid.visibility = View.VISIBLE
            scroll.scrollTo(0, 0)
        }

        fun openSection(index: Int, sectionName: String) {
            dashboardGrid.visibility = View.GONE
            pages.forEachIndexed { i, p -> p.visibility = if (i == index) View.VISIBLE else View.GONE }
            currentSectionTitle.text = sectionName
            sectionHeaderBar.visibility = View.VISIBLE
            scroll.scrollTo(0, 0)
        }

        topWirdCard.setOnClickListener { openSection(2, "المصحف الشريف") }
        dashboardGrid.addView(topWirdCard)

        btnHome.setOnClickListener { showHomeDashboard() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (dashboardGrid.visibility != View.VISIBLE) {
                    showHomeDashboard()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
        data class MenuBox(val icon: String, val name: String, val desc: String, val pageIdx: Int)
        val menuItems = listOf(
            MenuBox("🔊", "الأذكار الصوتية", "تنبيهات ومنبه تلقائي", 0),
            MenuBox("📖", "أذكار مقروءة", "حصن المسلم اليومي", 1),
            MenuBox("🕌", "المصحف الشريف", "٦٠٤ صفحة مع البحث", 2),
            MenuBox("🌿", "حول التطبيق", "صدقة جارية ومشاركة", 3)
        )

        for (rowIdx in 0..1) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = if (rowIdx == 0) 20 else 22
                }
            }
            for (colIdx in 0..1) {
                val item = menuItems[rowIdx * 2 + colIdx]
                val boxCard = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    background = card3DBg("#F5EFE0", "#E6DCC3", "#B8AA88", 46f, 14)
                    elevation = 10f
                    setPadding(18, 52, 18, 62)
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                        marginEnd = if (colIdx == 0) 20 else 0
                    }
                    setOnTouchListener { v, event ->
                        when (event.action) {
                            MotionEvent.ACTION_DOWN -> {
                                v.animate().translationY(8f).scaleX(0.97f).scaleY(0.97f).setDuration(80).start()
                            }
                            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                                v.animate().translationY(0f).scaleX(1f).scaleY(1f).setDuration(100).start()
                            }
                        }
                        false
                    }
                    setOnClickListener { openSection(item.pageIdx, item.name) }
                }

                val iconCircle = TextView(this).apply {
                    text = item.icon
                    textSize = 36f
                    gravity = Gravity.CENTER
                    background = card3DBg("#FFFFFF", "#E8F3EC", "#9EC2AD", 60f, 6)
                    layoutParams = LinearLayout.LayoutParams(124, 128).apply { bottomMargin = 16 }
                }
                val nameTv = TextView(this).apply {
                    text = item.name
                    textSize = 18f
                    gravity = Gravity.CENTER
                    setTypeface(null, Typeface.BOLD)
                    setTextColor(Color.parseColor(colorPrimary))
                    setPadding(0, 0, 0, 6)
                }
                val descTv = TextView(this).apply {
                    text = item.desc
                    textSize = 13f
                    gravity = Gravity.CENTER
                    setTextColor(Color.parseColor(colorTextMuted))
                }

                boxCard.addView(iconCircle)
                boxCard.addView(nameTv)
                boxCard.addView(descTv)
                rowLayout.addView(boxCard)
            }
            dashboardGrid.addView(rowLayout)
        }

        var tasbeehCount = prefs.getInt("QUICK_TASBEEH", 0)
        val tasbeehCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = card3DBg("#F5EFE0", "#E6DCC3", "#B8AA88", 40f, 12)
            elevation = 8f
            setPadding(26, 24, 26, 34)
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        val tasbeehInfo = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val tasbeehTitle = TextView(this).apply {
            text = "📿 السبحة السريعة"
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
        }
        val tasbeehPhrase = TextView(this).apply {
            text = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ"
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorTextDark))
            setPadding(0, 4, 0, 0)
        }
        tasbeehInfo.addView(tasbeehTitle)
        tasbeehInfo.addView(tasbeehPhrase)

        val btnTasbeehCount = Button(this).apply {
            text = "$tasbeehCount"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = card3DBg(colorPrimary, colorPrimary, colorPrimaryDark, 50f, 10)
            layoutParams = LinearLayout.LayoutParams(130, 110).apply { marginEnd = 12 }
            setOnClickListener {
                tasbeehCount++
                prefs.edit().putInt("QUICK_TASBEEH", tasbeehCount).apply()
                text = "$tasbeehCount"
            }
        }
        val btnTasbeehReset = Button(this).apply {
            text = "↺"
            textSize = 18f
            setTextColor(Color.parseColor(colorTextDark))
            background = pillBg(colorBg, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(84, 96)
            setOnClickListener {
                tasbeehCount = 0
                prefs.edit().putInt("QUICK_TASBEEH", 0).apply()
                btnTasbeehCount.text = "0"
            }
        }
        tasbeehCard.addView(tasbeehInfo)
        tasbeehCard.addView(btnTasbeehCount)
        tasbeehCard.addView(btnTasbeehReset)
        dashboardGrid.addView(tasbeehCard)

        root.addView(dashboardGrid)

        val btnMyAdhkar = Button(this).apply {
            text = "+ أذكاري الخاصة (إضافة ذكر صوتي)"
            textSize = 17f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(colorPrimary, null)
            elevation = 4f
            setPadding(24, 22, 24, 22)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 }
            setOnClickListener { showMyAdhkarDialog() }
        }
        pages[0].addView(btnMyAdhkar)

        adhkarList.forEachIndexed { idx, name ->
            val id = idx + 1
            pages[0].addView(createDhikrCard(prefs, id, name, isCustom = false))
        }

        buildReadableTab(pages[1], prefs)
        QuranHelper.buildQuranTab(this, pages[2], prefs)
        buildAboutTab(pages[3])

        pages.forEach { root.addView(it) }

        scroll.addView(root)
        setContentView(scroll)
        askPermissions()
    }

    private fun buildReadableTab(container: LinearLayout, prefs: android.content.SharedPreferences) {
        val fontBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg(colorCard, colorCardBorder, 40f)
            setPadding(24, 14, 24, 14)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 22 }
        }
        val fontLabel = TextView(this).apply {
            text = "حجم خط القراءة:"
            textSize = 15f
            setTextColor(Color.parseColor(colorTextDark))
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        val btnZoomOut = Button(this).apply {
            text = "ع"
            textSize = 13f
            setPadding(0, 0, 0, 0)
            setTextColor(Color.parseColor(colorPrimary))
            background = pillBg(colorBg, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(96, 80).apply { marginEnd = 10 }
            setOnClickListener {
                if (readTextSize > 15f) {
                    readTextSize -= 2f
                    prefs.edit().putFloat("READ_TEXT_SIZE", readTextSize).apply()
                    readTextViews.forEach { it.textSize = readTextSize }
                }
            }
        }
        val btnZoomIn = Button(this).apply {
            text = "ع"
            textSize = 21f
            setPadding(0, 0, 0, 0)
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(colorPrimary, null)
            layoutParams = LinearLayout.LayoutParams(96, 80)
            setOnClickListener {
                if (readTextSize < 30f) {
                    readTextSize += 2f
                    prefs.edit().putFloat("READ_TEXT_SIZE", readTextSize).apply()
                    readTextViews.forEach { it.textSize = readTextSize }
                }
            }
        }
        fontBar.addView(fontLabel)
        fontBar.addView(btnZoomOut)
        fontBar.addView(btnZoomIn)
        container.addView(fontBar)

        readableAdhkar.forEach { dhikr ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(28, 24, 28, 24)
                background = cardBg(colorCard, colorCardBorder, 36f)
                elevation = 2f
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 }
            }

            val titleTv = TextView(this).apply {
                text = dhikr.title
                textSize = 17f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.parseColor(colorPrimary))
                setPadding(0, 0, 0, 12)
            }

            val bodyTv = TextView(this).apply {
                text = dhikr.text
                textSize = readTextSize
                setLineSpacing(10f, 1.25f)
                setTextColor(Color.parseColor(colorTextDark))
                setPadding(0, 4, 0, 4)
            }
            readTextViews.add(bodyTv)

            card.addView(titleTv)
            card.addView(bodyTv)
            container.addView(card)
        }
    }

    private fun buildAboutTab(container: LinearLayout) {
        val infoCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            background = cardBg(colorCard, colorCardBorder, 36f)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 }
        }
        val appTitle = TextView(this).apply {
            text = "تطبيق نفحـــات"
            textSize = 23f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            setPadding(0, 0, 0, 12)
        }
        val appDesc = TextView(this).apply {
            text = "رفيقك اليومي لذكر الله بالصوت والقراءة، صُمم ليكون خفيفاً، مجانياً بالكامل، وخالياً من أي إعلانات لتبقى في أجواء إيمانية هادئة.\n\nالإصدار: 2.1\nتصميم وتطوير: محمد الدسوقي"
            textSize = 17f
            gravity = Gravity.CENTER
            setLineSpacing(8f, 1.2f)
            setTextColor(Color.parseColor(colorTextDark))
        }
        infoCard.addView(appTitle)
        infoCard.addView(appDesc)
        container.addView(infoCard)

        val duaCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 28, 32, 28)
            background = cardBg(colorPrimaryLight, colorPrimary, 36f)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 24 }
        }
        val duaText = TextView(this).apply {
            text = "« اللهم اجعل هذا العمل خالصاً لوجهك الكريم، واغفر لصاحبه ولمن ساهم فيه ولوالديه، وارزقهم شفاعة حبيبك المصطفى ﷺ »"
            textSize = 18f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setLineSpacing(8f, 1.25f)
            setTextColor(Color.parseColor(colorPrimary))
        }
        duaCard.addView(duaText)
        container.addView(duaCard)

        val btnShare = Button(this).apply {
            text = "مشاركة التطبيق (الدال على الخير كفاعله)"
            textSize = 17f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(colorPrimary, null)
            elevation = 4f
            setPadding(24, 22, 24, 22)
            layoutParams = LinearLayout.LayoutParams(-1, -2)
            setOnClickListener {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "تطبيق نفحات للأذكار")
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "أهديك تطبيق (نفحـــات) للتذكير بالصلاة على النبي ﷺ والأذكار الصوتية والمقروءة بدون إعلانات. اللهم اجعله صدقة جارية لنا ولكم."
                    )
                }
                startActivity(Intent.createChooser(shareIntent, "مشاركة تطبيق نفحات عبر"))
            }
        }
        container.addView(btnShare)
    }

    private fun showMyAdhkarDialog() {
        val dlg = android.app.Dialog(this)
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 36, 32, 32)
            setBackgroundColor(Color.parseColor(colorBg))
        }
        val header = TextView(this).apply {
            text = "أذكاري الخاصة"
            textSize = 23f
            gravity = Gravity.CENTER
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorPrimary))
            setPadding(0, 0, 0, 20)
        }
        val btnAdd = Button(this).apply {
            text = "+ إضافة ذكر جديد (ملف صوتي)"
            textSize = 17f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(colorPrimary, null)
            setPadding(0, 18, 0, 18)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 20 }
            setOnClickListener { promptAddCustomDhikr() }
        }
        val listScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, (resources.displayMetrics.heightPixels * 0.50).toInt())
        }
        customContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        refreshCustomList()
        listScroll.addView(customContainer)

        val btnClose = Button(this).apply {
            text = "إغلاق"
            textSize = 17f
            isAllCaps = false
            setTextColor(Color.parseColor(colorTextDark))
            background = pillBg(colorCard, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 16 }
            setOnClickListener { stopAudioPreview(); dlg.dismiss() }
        }

        container.addView(header)
        container.addView(btnAdd)
        container.addView(listScroll)
        container.addView(btnClose)

        dlg.setContentView(container)
        val width = (resources.displayMetrics.widthPixels * 0.94).toInt()
        dlg.window?.setLayout(width, -2)
        dlg.show()
    }
    private fun createDhikrCard(prefs: android.content.SharedPreferences, id: Int, name: String, isCustom: Boolean): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 22, 28, 22)
            background = cardBg(colorCard, colorCardBorder, 36f)
            elevation = 2f
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 18 }
        }
        val sw = Switch(this).apply {
            text = name
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor(colorTextDark))
            isChecked = prefs.getBoolean("ACTIVE_$id", false)
            styleSwitchEmerald(this, isChecked)
        }
        card.addView(sw)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 18, 0, 0)
        }
        val btnTime = Button(this).apply {
            text = formatScheduleText(prefs, id)
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.parseColor(colorTextDark))
            background = pillBg(colorBg, colorCardBorder)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1.5f).apply { marginEnd = 10 }
        }
        val btnPlay = Button(this).apply {
            text = if (playingId == id) "■ إيقاف" else "▶ تجربة"
            textSize = 14f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg(if (playingId == id) colorDanger else colorPrimary, null)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        }
        row.addView(btnTime)
        row.addView(btnPlay)

        if (isCustom) {
            val btnDel = Button(this).apply {
                text = "حذف"
                textSize = 14f
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = pillBg(colorDanger, null)
                layoutParams = LinearLayout.LayoutParams(0, -2, 0.7f).apply { marginStart = 10 }
                setOnClickListener {
                    android.app.AlertDialog.Builder(this@MainActivity)
                        .setTitle("تأكيد الحذف")
                        .setMessage("هل أنت متأكد من حذف «$name»؟")
                        .setPositiveButton("نعم، احذف") { _, _ ->
                            if (playingId == id) stopAudioPreview()
                            deleteCustomDhikr(id)
                            Toast.makeText(this@MainActivity, "تم حذف الذكر", Toast.LENGTH_SHORT).show()
                        }
                        .setNegativeButton("إلغاء", null)
                        .show()
                }
            }
            row.addView(btnDel)
        }
        card.addView(row)

        sw.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("ACTIVE_$id", isChecked).apply()
            styleSwitchEmerald(sw, isChecked)
            if (isChecked) AdhkarReceiver.scheduleForSound(this, id) else AdhkarReceiver.cancelForSound(this, id)
        }
        btnPlay.setOnClickListener {
            if (playingId == id) {
                stopAudioPreview()
            } else {
                playingBtn?.apply {
                    text = "▶ تجربة"
                    background = pillBg(colorPrimary, null)
                }
                playingId = id
                playingBtn = btnPlay
                btnPlay.text = "■ إيقاف"
                btnPlay.background = pillBg(colorDanger, null)

                val intent = Intent(this, AudioPlayerService::class.java).apply {
                    putExtra("SOUND_INDEX", id)
                    putExtra("IS_PREVIEW", true)
                }
                startService(intent)
            }
        }
        btnTime.setOnClickListener {
            android.app.AlertDialog.Builder(this).setTitle("موعد وتكرار: $name").setItems(freqLabels) { _, which ->
                val h = prefs.getInt("HOUR_$id", 9)
                val m = prefs.getInt("MIN_$id", 0)
                android.app.TimePickerDialog(this, { _, selH, selM ->
                    saveSchedule(prefs, id, which, selH, selM, btnTime, sw)
                }, h, m, false).show()
            }.show()
        }
        return card
    }

    private fun stopAudioPreview() {
        val stopIntent = Intent(this, AudioPlayerService::class.java).apply { action = "STOP_AUDIO" }
        startService(stopIntent)
        playingBtn?.apply {
            text = "▶ تجربة"
            background = pillBg(colorPrimary, null)
        }
        playingId = -1
        playingBtn = null
    }

    private fun promptAddCustomDhikr() {
        pickAudioLauncher.launch("audio/*")
    }


    private fun askNameForAudio(uri: Uri) {
        val defaultName = getFileNameFromUri(uri).substringBeforeLast(".")
        val input = EditText(this).apply {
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
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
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
            Toast.makeText(this, "تمت إضافة الذكر بنجاح", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "حدث خطأ أثناء حفظ الملف الصوتي", Toast.LENGTH_SHORT).show()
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

    private fun styleSwitchEmerald(sw: Switch, isChecked: Boolean) {
        val thumbColor = if (isChecked) Color.parseColor(colorPrimary) else Color.parseColor("#9E9E9E")
        val trackColor = if (isChecked) Color.parseColor("#A5D6A7") else Color.parseColor("#D5CBB3")
        sw.thumbDrawable?.setTint(thumbColor)
        sw.trackDrawable?.setTint(trackColor)
    }

    private fun saveSchedule(p: android.content.SharedPreferences, id: Int, freq: Int, h: Int, m: Int, btn: Button, sw: Switch) {
        p.edit().putInt("FREQ_$id", freq).putInt("HOUR_$id", h).putInt("MIN_$id", m).putBoolean("ACTIVE_$id", true).apply()
        btn.text = formatScheduleText(p, id)
        sw.isChecked = true
        AdhkarReceiver.scheduleForSound(this, id)
    }

    private fun formatScheduleText(p: android.content.SharedPreferences, id: Int): String {
        val freq = p.getInt("FREQ_$id", AdhkarReceiver.FREQ_1H)
        val h = p.getInt("HOUR_$id", 9)
        val m = p.getInt("MIN_$id", 0)
        val label = freqLabels.getOrElse(freq) { "كل ساعة" }
        val h12 = if (h % 12 == 0) 12 else h % 12
        return String.format("%s (%02d:%02d)", label, h12, m)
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

    private fun card3DBg(topHex: String, bottomHex: String, depthHex: String, radius: Float, depthPx: Int): LayerDrawable {
        val baseLayer = GradientDrawable().apply {
            setColor(Color.parseColor(depthHex))
            cornerRadius = radius
        }
        val topLayer = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor(topHex), Color.parseColor(bottomHex))
        ).apply {
            cornerRadius = radius
            setStroke(2, Color.parseColor("#FFFFFF"))
        }
        return LayerDrawable(arrayOf(baseLayer, topLayer)).apply {
            setLayerInset(1, 0, 0, 0, depthPx)
        }
    }

    private fun askPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                } catch (_: Exception) {
                }
            }
        }
    }
}
