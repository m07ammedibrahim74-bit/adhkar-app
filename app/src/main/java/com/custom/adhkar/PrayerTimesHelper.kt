package com.custom.adhkar

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.Drawable
import android.location.LocationManager
import androidx.core.content.ContextCompat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.*

object PrayerTimesHelper {

    data class CityPreset(val name: String, val lat: Double, val lng: Double, val method: Int)

    // method 0 = الهيئة المصرية العامة للمساحة (19.5 / 17.5)، method 1 = أم القرى (18.5 / 90 دقيقة)
    val presetCities = listOf(
        CityPreset("القاهرة، مصر", 30.0444, 31.2357, 0),
        CityPreset("بني سويف، مصر", 29.0661, 31.0994, 0),
        CityPreset("الجيزة، مصر", 30.0131, 31.2089, 0),
        CityPreset("الإسكندرية، مصر", 31.2001, 29.9187, 0),
        CityPreset("المنصورة، مصر", 31.0409, 31.3785, 0),
        CityPreset("طنطا، مصر", 30.7865, 31.0004, 0),
        CityPreset("الزقازيق، مصر", 30.5765, 31.5041, 0),
        CityPreset("الفيوم، مصر", 29.3084, 30.8428, 0),
        CityPreset("المنيا، مصر", 28.0871, 30.7618, 0),
        CityPreset("أسيوط، مصر", 27.1783, 31.1859, 0),
        CityPreset("سوهاج، مصر", 26.5591, 31.6957, 0),
        CityPreset("قنا، مصر", 26.1551, 32.7160, 0),
        CityPreset("الأقصر، مصر", 25.6872, 32.6396, 0),
        CityPreset("أسوان، مصر", 24.0889, 32.8998, 0),
        CityPreset("مكة المكرمة، السعودية", 21.3891, 39.8579, 1),
        CityPreset("المدينة المنورة، السعودية", 24.5247, 39.5692, 1),
        CityPreset("الرياض، السعودية", 24.7136, 46.6753, 1),
        CityPreset("دبي، الإمارات", 25.2048, 55.2708, 1),
        CityPreset("الكويت", 29.3759, 47.9774, 1),
        CityPreset("عمّان، الأردن", 31.9454, 35.9284, 0)
    )

    data class PrayerInfo(
        val name: String,
        val timeFormatted: String,
        val minutesFromMidnight: Int,
        val isNext: Boolean
    )

    data class DailyPrayersResult(
        val cityName: String,
        val prayers: List<PrayerInfo>,
        val nextPrayerName: String,
        val remainingText: String
    )

    @SuppressLint("MissingPermission")
    fun detectDeviceLocation(context: Context, prefs: android.content.SharedPreferences): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return false

        return try {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                ?: lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
            if (loc != null) {
                val method = if (loc.longitude in 35.0..60.0 && loc.latitude in 12.0..32.0) 1 else 0
                prefs.edit()
                    .putFloat("PRAYER_LAT", loc.latitude.toFloat())
                    .putFloat("PRAYER_LNG", loc.longitude.toFloat())
                    .putString("PRAYER_CITY", "موقعك الحالي")
                    .putInt("PRAYER_METHOD", method)
                    .apply()
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun saveCityPreset(prefs: android.content.SharedPreferences, city: CityPreset) {
        prefs.edit()
            .putFloat("PRAYER_LAT", city.lat.toFloat())
            .putFloat("PRAYER_LNG", city.lng.toFloat())
            .putString("PRAYER_CITY", city.name)
            .putInt("PRAYER_METHOD", city.method)
            .apply()
    }

    fun getTodayPrayers(prefs: android.content.SharedPreferences): DailyPrayersResult {
        val lat = prefs.getFloat("PRAYER_LAT", 30.0444f).toDouble()
        val lng = prefs.getFloat("PRAYER_LNG", 31.2357f).toDouble()
        val cityName = prefs.getString("PRAYER_CITY", "القاهرة، مصر") ?: "القاهرة، مصر"
        val method = prefs.getInt("PRAYER_METHOD", 0)

        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val tzHours = TimeZone.getDefault().getOffset(cal.timeInMillis) / 3600000.0

        val times = computeTimes(year, month, day, lat, lng, tzHours, method)
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        val rawList = listOf(
            Pair("الفجر", times[0]),
            Pair("الظهر", times[1]),
            Pair("العصر", times[2]),
            Pair("المغرب", times[3]),
            Pair("العشاء", times[4])
        )

        var nextIdx = rawList.indexOfFirst { it.second > nowMinutes }
        var diffMinutes = 0
        if (nextIdx == -1) {
            nextIdx = 0
            diffMinutes = (24 * 60 - nowMinutes) + rawList[0].second
        } else {
            diffMinutes = rawList[nextIdx].second - nowMinutes
        }

        val remH = diffMinutes / 60
        val remM = diffMinutes % 60
        val remText = if (remH > 0) {
            "متبقي ${toArabicDigits(remH)} س و ${toArabicDigits(remM)} د"
        } else {
            "متبقي ${toArabicDigits(remM)} دقيقة"
        }

        val infoList = rawList.mapIndexed { idx, pair ->
            PrayerInfo(
                name = pair.first,
                timeFormatted = formatMinutes12(pair.second),
                minutesFromMidnight = pair.second,
                isNext = (idx == nextIdx)
            )
        }

        return DailyPrayersResult(
            cityName = cityName,
            prayers = infoList,
            nextPrayerName = rawList[nextIdx].first,
            remainingText = remText
        )
    }
    private fun computeTimes(
        year: Int,
        month: Int,
        day: Int,
        lat: Double,
        lng: Double,
        tz: Double,
        method: Int
    ): IntArray {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        val jd = floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5 - lng / 360.0

        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * sinDeg(g) + 0.020 * sinDeg(2 * g))
        val e = 23.439 - 0.00000036 * d

        val ra = atan2Deg(cosDeg(e) * sinDeg(l), cosDeg(l)) / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val decl = asinDeg(sinDeg(e) * sinDeg(l))

        val noon = fixHour(12 + tz - lng / 15.0 - eqt)

        val fajrAngle = if (method == 1) 18.5 else 19.5
        val fajr = noon - sunAngleTime(fajrAngle, lat, decl)
        val asr = noon + asrTime(1.0, lat, decl)
        val maghrib = noon + sunAngleTime(0.833, lat, decl)
        val isha = if (method == 1) {
            maghrib + 1.5
        } else {
            noon + sunAngleTime(17.5, lat, decl)
        }

        return intArrayOf(
            toMinutes(fajr),
            toMinutes(noon),
            toMinutes(asr),
            toMinutes(maghrib),
            toMinutes(isha)
        )
    }

    private fun sunAngleTime(angle: Double, lat: Double, decl: Double): Double {
        val term = (-sinDeg(angle) - sinDeg(lat) * sinDeg(decl)) / (cosDeg(lat) * cosDeg(decl))
        return acosDeg(term.coerceIn(-1.0, 1.0)) / 15.0
    }

    private fun asrTime(factor: Double, lat: Double, decl: Double): Double {
        val angle = -acotDeg(factor + tanDeg(abs(lat - decl)))
        return sunAngleTime(angle, lat, decl)
    }

    private fun toMinutes(hours: Double): Int {
        val h = fixHour(hours)
        return (h * 60.0).roundToInt() % (24 * 60)
    }

    private fun formatMinutes12(totalMins: Int): String {
        val h24 = (totalMins / 60) % 24
        val m = totalMins % 60
        val h12 = if (h24 % 12 == 0) 12 else h24 % 12
        val formatted = String.format(Locale.US, "%d:%02d", h12, m)
        return toArabicDigitsStr(formatted)
    }

    private fun toArabicDigits(num: Int): String = toArabicDigitsStr(num.toString())

    private fun toArabicDigitsStr(input: String): String {
        val arabicChars = charArrayOf('٠', '١', '٢', '٣', '٤', '٥', '٦', '٧', '٨', '٩')
        return input.map { if (it.isDigit()) arabicChars[it - '0'] else it }.joinToString("")
    }

    private fun sinDeg(d: Double) = sin(Math.toRadians(d))
    private fun cosDeg(d: Double) = cos(Math.toRadians(d))
    private fun tanDeg(d: Double) = tan(Math.toRadians(d))
    private fun asinDeg(x: Double) = Math.toDegrees(asin(x))
    private fun acosDeg(x: Double) = Math.toDegrees(acos(x))
    private fun atan2Deg(y: Double, x: Double) = Math.toDegrees(atan2(y, x))
    private fun acotDeg(x: Double) = Math.toDegrees(atan(1.0 / x))
    private fun fixAngle(a: Double): Double {
        var v = a - 360.0 * floor(a / 360.0)
        if (v < 0) v += 360.0
        return v
    }
    private fun fixHour(a: Double): Double {
        var v = a - 24.0 * floor(a / 24.0)
        if (v < 0) v += 24.0
        return v
    }

    // رسم خلفيات إسلامية هندسية هادئة (4 ألوان هادئة) بحجم 0 كيلوبايت
    fun createIslamicArtDrawable(themeIndex: Int, cornerRadius: Float = 44f): Drawable {
        val themes = listOf(
            intArrayOf(Color.parseColor("#0F4C33"), Color.parseColor("#1A6B4A"), Color.parseColor("#28855E")), // 0: زمردي هادئ
            intArrayOf(Color.parseColor("#1B3B48"), Color.parseColor("#2A5769"), Color.parseColor("#3B738A")), // 1: أزرق ليلي هادئ
            intArrayOf(Color.parseColor("#3D4F3A"), Color.parseColor("#546B50"), Color.parseColor("#6D8768")), // 2: أخضر زيتوني دافئ
            intArrayOf(Color.parseColor("#4A3F35"), Color.parseColor("#665648"), Color.parseColor("#826E5D"))  // 3: رملي عتيق دافئ
        )
        val palette = themes[themeIndex.mod(themes.size)]

        return object : Drawable() {
            private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = Color.argb(38, 255, 248, 225)
            }
            private val goldBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = Color.argb(95, 235, 205, 130)
            }
            private val clipPath = Path()

            override fun draw(canvas: Canvas) {
                val rect = RectF(bounds)
                clipPath.reset()
                clipPath.addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)

                canvas.save()
                canvas.clipPath(clipPath)

                bgPaint.shader = LinearGradient(
                    0f, 0f, rect.width(), rect.height(),
                    palette[0], palette[1], Shader.TileMode.CLAMP
                )
                canvas.drawRect(rect, bgPaint)

                // رسم شبكة نجوم ثمانية إسلامية متكررة بنعومة
                val step = 110f
                val r = 42f
                var y = 0f
                while (y <= rect.height() + step) {
                    var x = 0f
                    while (x <= rect.width() + step) {
                        drawEightPointStar(canvas, x, y, r, linePaint)
                        canvas.drawCircle(x + step / 2f, y + step / 2f, 14f, linePaint)
                        x += step
                    }
                    y += step
                }

                // قوس محراب علوي خفيف في المنتصف
                val archRect = RectF(
                    rect.centerX() - rect.width() * 0.42f,
                    14f,
                    rect.centerX() + rect.width() * 0.42f,
                    rect.height() * 1.4f
                )
                canvas.drawArc(archRect, 180f, 180f, false, goldBorderPaint)

                canvas.restore()
                canvas.drawRoundRect(rect, cornerRadius, cornerRadius, goldBorderPaint)
            }

            private fun drawEightPointStar(canvas: Canvas, cx: Float, cy: Float, radius: Float, paint: Paint) {
                val half = radius * 0.72f
                canvas.drawRect(cx - half, cy - half, cx + half, cy + half, paint)
                canvas.save()
                canvas.rotate(45f, cx, cy)
                canvas.drawRect(cx - half, cy - half, cx + half, cy + half, paint)
                canvas.restore()
            }

            override fun setAlpha(alpha: Int) {}
            override fun setColorFilter(colorFilter: ColorFilter?) {}
            @Deprecated("Deprecated in Java")
            override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
        }
    }
}

