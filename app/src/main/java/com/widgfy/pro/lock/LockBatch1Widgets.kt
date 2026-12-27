package com.widgfy.pro.lock

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.*
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.widget.RemoteViews
import com.widgfy.pro.R
import com.widgfy.pro.core.PrayerCalculator
import com.widgfy.pro.core.WidgfyPrefs
import java.time.LocalDate
import java.time.LocalTime
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.util.Locale

object LockBatch1Renderer {
    private val HIJRI_MONTHS_AR = arrayOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر",
        "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
        "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )
    private val GREG_MONTHS_AR = arrayOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )

    private fun baseColor(c: Context): Int =
        if (WidgfyPrefs.isLockFollowClockColor(c)) Color.WHITE else WidgfyPrefs.getLockTextColor(c)

    private fun dimColor(col: Int, alpha: Int = 115): Int =
        Color.argb(alpha, Color.red(col), Color.green(col), Color.blue(col))

    fun getBatteryInfo(c: Context): Pair<Int, Boolean> {
        val bm = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = bm?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bm?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale).coerceIn(0, 100) else 50
        val status = bm?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        return pct to charging
    }

    /** (name, minuteOfDay, progress 0..1, millisUntilNext) */
    fun nextPrayerInfo(c: Context): Triple<String, Int, Float> {
        val t = PrayerCalculator.calculate(
            WidgfyPrefs.getLat(c), WidgfyPrefs.getLon(c),
            method = WidgfyPrefs.getCalcMethod(c), hanafiAsr = WidgfyPrefs.isAsrHanafi(c)
        )
        val now = LocalTime.now()
        val nowMin = now.hour * 60 + now.minute
        val list = listOf(
            "الفجر" to t.fajr, "الشروق" to t.sunrise, "الظهر" to t.dhuhr,
            "العصر" to t.asr, "المغرب" to t.maghrib, "العشاء" to t.isha
        )
        val nextIdx = list.indexOfFirst { it.second > nowMin }
        return if (nextIdx == -1) {
            val prev = list.last().second
            val next = list.first().second + 1440
            val prog = ((nowMin - prev).toFloat() / (next - prev).coerceAtLeast(1)).coerceIn(0f, 1f)
            Triple(list.first().first, list.first().second, prog)
        } else {
            val prev = if (nextIdx == 0) list.last().second - 1440 else list[nextIdx - 1].second
            val next = list[nextIdx].second
            val prog = ((nowMin - prev).toFloat() / (next - prev).coerceAtLeast(1)).coerceIn(0f, 1f)
            Triple(list[nextIdx].first, next, prog)
        }
    }

    /** Next 3 upcoming prayers with (label, timeStr, isCurrent/Next) */
    fun next3PrayerRows(c: Context): List<Triple<String, String, Boolean>> {
        val t = PrayerCalculator.calculate(
            WidgfyPrefs.getLat(c), WidgfyPrefs.getLon(c),
            method = WidgfyPrefs.getCalcMethod(c), hanafiAsr = WidgfyPrefs.isAsrHanafi(c)
        )
        val use24 = WidgfyPrefs.isUse24h(c)
        val arDig = WidgfyPrefs.isArabicDigits(c)
        val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
        val all = listOf(
            "الفجر" to t.fajr, "الشروق" to t.sunrise, "الظهر" to t.dhuhr,
            "العصر" to t.asr, "المغرب" to t.maghrib, "العشاء" to t.isha
        )
        val startIdx = all.indexOfFirst { it.second > nowMin }.let { if (it == -1) 0 else it }
        return (0..2).map { off ->
            val p = all[(startIdx + off) % all.size]
            Triple(p.first, PrayerCalculator.format(p.second, use24, arDig), off == 0)
        }
    }

    // 1. Progress bar bitmap for Next Prayer & Battery Bar
    fun renderProgressBar(c: Context, progress: Float, widthDp: Float = 112f, heightDp: Float = 4f): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2f, 3f)
        val w = (widthDp * d).toInt().coerceAtLeast(16)
        val h = (heightDp * d).toInt().coerceAtLeast(4)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val col = baseColor(c)
        val r = h / 2f
        cv.drawRoundRect(0f, 0f, w.toFloat(), h.toFloat(), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dimColor(col, 85) })
        val fw = (w * progress.coerceIn(0.04f, 1f))
        cv.drawRoundRect(0f, 0f, fw, h.toFloat(), r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
        return bmp
    }

    // 2. Next Prayer Arc Gauge (1x1)
    fun renderNextPrayerGauge(c: Context): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f)
        val s = (52f * d).toInt()
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val col = baseColor(c)
        val tf = WidgfyPrefs.loadTypeface(c)
        val (name, min, prog) = nextPrayerInfo(c)
        val timeStr = PrayerCalculator.format(min, WidgfyPrefs.isUse24h(c), WidgfyPrefs.isArabicDigits(c))

        val stroke = 3.8f * d
        val pad = stroke + 1.5f * d
        val oval = RectF(pad, pad, s - pad, s - pad)
        cv.drawArc(oval, 135f, 270f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND; color = dimColor(col, 85)
        })
        cv.drawArc(oval, 135f, 270f * prog, false, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND; color = col
        })

        val cx = s / 2f
        cv.drawText(name, cx, s * 0.48f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(tf, Typeface.BOLD); color = col; textAlign = Paint.Align.CENTER; textSize = 10.5f * d
        })
        cv.drawText(timeStr, cx, s * 0.68f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf; color = col; textAlign = Paint.Align.CENTER; textSize = 9.5f * d; fontFeatureSettings = "tnum"
        })
        return bmp
    }

    // 3. 3 Upcoming Prayers with Filled / Hollow Dot (2x1)
    fun renderNext3Prayers(c: Context): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f)
        val w = (122f * d).toInt(); val h = (52f * d).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val col = baseColor(c)
        val tf = WidgfyPrefs.loadTypeface(c)
        val rows = next3PrayerRows(c)

        val labelP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = col; textAlign = Paint.Align.RIGHT; textSize = 11f * d }
        val timeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = col; textAlign = Paint.Align.LEFT; textSize = 11f * d; fontFeatureSettings = "tnum" }
        val dotFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col; style = Paint.Style.FILL }
        val dotRing = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dimColor(col, 175); style = Paint.Style.STROKE; strokeWidth = 1.2f * d }

        val rowH = h / 3f
        rows.forEachIndexed { idx, (label, time, isNext) ->
            val cy = rowH * idx + rowH / 2f
            val fm = labelP.fontMetrics
            val base = cy - (fm.ascent + fm.descent) / 2f
            val dotX = w - 8f * d
            if (isNext) cv.drawCircle(dotX, cy, 3.2f * d, dotFill) else cv.drawCircle(dotX, cy, 3.2f * d, dotRing)
            cv.drawText(label, dotX - 7f * d, base, labelP)
            cv.drawText(time, 6f * d, base, timeP)
        }
        return bmp
    }

    // 4. Hijri Date (14 رجب 1448 - 1x1)
    fun renderHijriText1x1(c: Context): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f)
        val w = (58f * d).toInt(); val h = (52f * d).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val col = baseColor(c)
        val tf = WidgfyPrefs.loadTypeface(c)
        val hijri = HijrahDate.from(LocalDate.now()).plus(WidgfyPrefs.getHijriOffset(c).toLong(), ChronoUnit.DAYS)
        val arDig = WidgfyPrefs.isArabicDigits(c)
        val day = hijri.get(ChronoField.DAY_OF_MONTH).toString().let { if (arDig) WidgfyPrefs.toArabicDigits(it) else it }
        val month = HIJRI_MONTHS_AR[(hijri.get(ChronoField.MONTH_OF_YEAR) - 1).coerceIn(0, 11)]
        val year = hijri.get(ChronoField.YEAR_OF_ERA).toString().let { if (arDig) WidgfyPrefs.toArabicDigits(it) else it }

        val dayP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(tf, Typeface.BOLD); color = col; textAlign = Paint.Align.RIGHT; textSize = 23f * d }
        val mP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = col; textAlign = Paint.Align.LEFT; textSize = 11f * d }
        val yP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = dimColor(col, 200); textAlign = Paint.Align.LEFT; textSize = 10f * d }

        cv.drawText(day, w - 3f * d, h * 0.68f, dayP)
        cv.drawText(month, 3f * d, h * 0.42f, mP)
        cv.drawText(year, 3f * d, h * 0.70f, yP)
        return bmp
    }

    // 5. Hijri Digital (28-08 / 1447 - 1x1)
    fun renderHijriDigital1x1(c: Context): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f)
        val w = (54f * d).toInt(); val h = (52f * d).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val col = baseColor(c)
        val tf = WidgfyPrefs.loadTypeface(c)
        val hijri = HijrahDate.from(LocalDate.now()).plus(WidgfyPrefs.getHijriOffset(c).toLong(), ChronoUnit.DAYS)
        val arDig = WidgfyPrefs.isArabicDigits(c)
        val dm = String.format(Locale.ENGLISH, "%02d-%02d", hijri.get(ChronoField.DAY_OF_MONTH), hijri.get(ChronoField.MONTH_OF_YEAR))
            .let { if (arDig) WidgfyPrefs.toArabicDigits(it) else it }
        val yr = hijri.get(ChronoField.YEAR_OF_ERA).toString().let { if (arDig) WidgfyPrefs.toArabicDigits(it) else it }

        val cx = w / 2f
        cv.drawText(dm, cx, h * 0.48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(tf, Typeface.BOLD); color = col; textAlign = Paint.Align.CENTER; textSize = 14.5f * d; fontFeatureSettings = "tnum" })
        cv.drawText(yr, cx, h * 0.76f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = dimColor(col, 210); textAlign = Paint.Align.CENTER; textSize = 12f * d; fontFeatureSettings = "tnum" })
        return bmp
    }

    // 6. Gregorian Arabic (ديسمبر 23 - 2x1)
    fun renderGregorianAr(c: Context): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f)
        val w = (122f * d).toInt(); val h = (52f * d).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val col = baseColor(c)
        val tf = WidgfyPrefs.loadTypeface(c)
        val now = LocalDate.now()
        val month = GREG_MONTHS_AR[(now.monthValue - 1).coerceIn(0, 11)]
        val day = now.dayOfMonth.toString().let { if (WidgfyPrefs.isArabicDigits(c)) WidgfyPrefs.toArabicDigits(it) else it }

        cv.drawText(month, w / 2f, h * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(tf, Typeface.BOLD); color = col; textAlign = Paint.Align.CENTER; textSize = 15f * d
        })
        cv.drawText(day, w / 2f, h * 0.80f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(tf, Typeface.BOLD); color = dimColor(col, 215); textAlign = Paint.Align.CENTER; textSize = 20f * d; fontFeatureSettings = "tnum"
        })
        return bmp
    }

    // 7. Mini 3-Week Calendar (2x1)
    fun renderMiniCalendar(c: Context): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f)
        val w = (126f * d).toInt(); val h = (52f * d).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val col = baseColor(c)
        val tf = WidgfyPrefs.loadTypeface(c)
        val today = LocalDate.now()
        val startOfWeek = today.minusDays((today.dayOfWeek.value % 7).toLong()) // Sunday = 0
        val firstDay = startOfWeek.minusDays(7)
        val letters = arrayOf("S", "M", "T", "W", "T", "F", "S")
        val colW = w / 7f
        val rowH = h / 4f

        val hdrP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(tf, Typeface.BOLD); color = col; textAlign = Paint.Align.CENTER; textSize = 8.5f * d }
        val dayP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = dimColor(col, 210); textAlign = Paint.Align.CENTER; textSize = 8.5f * d; fontFeatureSettings = "tnum" }
        val todayBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col; style = Paint.Style.FILL }
        val todayTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(tf, Typeface.BOLD); color = Color.BLACK; textAlign = Paint.Align.CENTER; textSize = 8.5f * d; fontFeatureSettings = "tnum" }

        for (i in 0..6) {
            val cx = colW * i + colW / 2f
            cv.drawText(letters[i], cx, rowH * 0.78f, hdrP)
        }
        for (row in 0..2) {
            for (i in 0..6) {
                val dt = firstDay.plusDays((row * 7 + i).toLong())
                val cx = colW * i + colW / 2f
                val cy = rowH * (row + 1) + rowH / 2f
                if (dt == today) {
                    val pr = RectF(cx - 7.5f * d, cy - 5.2f * d, cx + 7.5f * d, cy + 5.2f * d)
                    cv.drawRoundRect(pr, 5.2f * d, 5.2f * d, todayBg)
                    val fm = todayTxt.fontMetrics
                    cv.drawText(dt.dayOfMonth.toString(), cx, cy - (fm.ascent + fm.descent) / 2f, todayTxt)
                } else {
                    val fm = dayP.fontMetrics
                    dayP.alpha = if (dt.monthValue == today.monthValue) 220 else 110
                    cv.drawText(dt.dayOfMonth.toString(), cx, cy - (fm.ascent + fm.descent) / 2f, dayP)
                }
            }
        }
        return bmp
    }

    // 8A. Battery Bar (2x1)
    fun renderBatteryBar(c: Context): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f)
        val w = (122f * d).toInt(); val h = (52f * d).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val col = baseColor(c)
        val tf = WidgfyPrefs.loadTypeface(c)
        val (pct, charging) = getBatteryInfo(c)
        val pctStr = (if (WidgfyPrefs.isArabicDigits(c)) WidgfyPrefs.toArabicDigits("$pct") else "$pct") + "%"
        val devName = Build.MODEL.take(14)

        val pPct = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(tf, Typeface.BOLD); color = col; textAlign = Paint.Align.RIGHT; textSize = 15f * d; fontFeatureSettings = "tnum" }
        val pDev = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = dimColor(col, 210); textAlign = Paint.Align.RIGHT; textSize = 10f * d }
        cv.drawText(pctStr + if (charging) " ⚡" else "", w - 6f * d, h * 0.42f, pPct)
        cv.drawText(devName, w - 6f * d, h * 0.68f, pDev)

        val barTop = h * 0.80f; val barH = 4.2f * d
        cv.drawRoundRect(6f * d, barTop, w - 6f * d, barTop + barH, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dimColor(col, 85) })
        val fw = 6f * d + ((w - 12f * d) * (pct / 100f)).coerceAtLeast(barH)
        cv.drawRoundRect(6f * d, barTop, fw, barTop + barH, barH / 2f, barH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
        return bmp
    }

    // 8B. Battery Ring (1x1)
    fun renderBatteryRing(c: Context): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f)
        val s = (52f * d).toInt()
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val col = baseColor(c)
        val tf = WidgfyPrefs.loadTypeface(c)
        val (pct, charging) = getBatteryInfo(c)

        val stroke = 3.8f * d
        val pad = stroke + 1.5f * d
        val oval = RectF(pad, pad, s - pad, s - pad)
        cv.drawArc(oval, -90f, 360f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; color = dimColor(col, 85) })
        cv.drawArc(oval, -90f, 360f * (pct / 100f), false, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND; color = col })

        val cx = s / 2f
        val txt = (if (charging) "⚡" else "") + "$pct%"
        cv.drawText(txt, cx, s * 0.56f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(tf, Typeface.BOLD); color = col; textAlign = Paint.Align.CENTER; textSize = 11.5f * d; fontFeatureSettings = "tnum"
        })
        return bmp
    }
}

object LockBatch1Updater {
    fun refreshAll(c: Context) {
        val m = AppWidgetManager.getInstance(c)
        fun upd(cls: Class<*>, fn: (Context, AppWidgetManager, IntArray) -> Unit) {
            val ids = m.getAppWidgetIds(ComponentName(c, cls))
            if (ids.isNotEmpty()) fn(c, m, ids)
        }
        upd(NextPrayerBarLockWidgetProvider::class.java, NextPrayerBarLockWidgetProvider::update)
        upd(NextPrayerGaugeLockWidgetProvider::class.java, NextPrayerGaugeLockWidgetProvider::update)
        upd(Next3PrayersLockWidgetProvider::class.java, Next3PrayersLockWidgetProvider::update)
        upd(HijriTextLockWidgetProvider::class.java, HijriTextLockWidgetProvider::update)
        upd(HijriDigitalLockWidgetProvider::class.java, HijriDigitalLockWidgetProvider::update)
        upd(GregorianArLockWidgetProvider::class.java, GregorianArLockWidgetProvider::update)
        upd(MiniCalendarLockWidgetProvider::class.java, MiniCalendarLockWidgetProvider::update)
        upd(BatteryBarLockWidgetProvider::class.java, BatteryBarLockWidgetProvider::update)
        upd(BatteryRingLockWidgetProvider::class.java, BatteryRingLockWidgetProvider::update)
    }
}

private fun simpleBmpProvider(c: Context, m: AppWidgetManager, ids: IntArray, layout: Int, rootId: Int, imgId: Int, bmp: Bitmap, req: Int) {
    val pi = LockPrayerScheduler.openLockSettingsPi(c, req)
    ids.forEach { id ->
        val v = RemoteViews(c.packageName, layout)
        v.setImageViewBitmap(imgId, bmp)
        v.setOnClickPendingIntent(rootId, pi)
        m.updateAppWidget(id, v)
    }
}

class NextPrayerBarLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c, m, ids)
    companion object {
        fun update(c: Context, m: AppWidgetManager, ids: IntArray) {
            val (name, min, prog) = LockBatch1Renderer.nextPrayerInfo(c)
            val timeStr = PrayerCalculator.format(min, WidgfyPrefs.isUse24h(c), WidgfyPrefs.isArabicDigits(c))
            val now = LocalTime.now()
            val diffMin = ((min - (now.hour * 60 + now.minute)) + 1440) % 1440
            val barBmp = LockBatch1Renderer.renderProgressBar(c, prog)
            val pi = LockPrayerScheduler.openLockSettingsPi(c, 8201)
            ids.forEach { id ->
                val v = RemoteViews(c.packageName, R.layout.widget_lock_next_prayer_bar)
                v.setTextViewText(R.id.lnp_name, "$name ☼")
                v.setTextViewText(R.id.lnp_time, timeStr)
                v.setImageViewBitmap(R.id.lnp_bar, barBmp)
                v.setChronometerCountDown(R.id.lnp_timer, true)
                v.setChronometer(R.id.lnp_timer, SystemClock.elapsedRealtime() + diffMin * 60_000L, "$name بعد: %s", true)
                v.setOnClickPendingIntent(R.id.lnp_root, pi)
                m.updateAppWidget(id, v)
            }
        }
    }
}

class NextPrayerGaugeLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c, m, ids)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray) = simpleBmpProvider(c, m, ids, R.layout.widget_lock_slot_1x1, R.id.ls1_root, R.id.ls1_img, LockBatch1Renderer.renderNextPrayerGauge(c), 8202) }
}

class Next3PrayersLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c, m, ids)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray) = simpleBmpProvider(c, m, ids, R.layout.widget_lock_slot_2x1, R.id.ls2_root, R.id.ls2_img, LockBatch1Renderer.renderNext3Prayers(c), 8203) }
}

class HijriTextLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c, m, ids)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray) = simpleBmpProvider(c, m, ids, R.layout.widget_lock_slot_1x1, R.id.ls1_root, R.id.ls1_img, LockBatch1Renderer.renderHijriText1x1(c), 8204) }
}

class HijriDigitalLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c, m, ids)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray) = simpleBmpProvider(c, m, ids, R.layout.widget_lock_slot_1x1, R.id.ls1_root, R.id.ls1_img, LockBatch1Renderer.renderHijriDigital1x1(c), 8205) }
}

class GregorianArLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c, m, ids)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray) = simpleBmpProvider(c, m, ids, R.layout.widget_lock_slot_2x1, R.id.ls2_root, R.id.ls2_img, LockBatch1Renderer.renderGregorianAr(c), 8206) }
}

class MiniCalendarLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c, m, ids)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray) = simpleBmpProvider(c, m, ids, R.layout.widget_lock_slot_2x1, R.id.ls2_root, R.id.ls2_img, LockBatch1Renderer.renderMiniCalendar(c), 8207) }
}

class BatteryBarLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c, m, ids)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray) = simpleBmpProvider(c, m, ids, R.layout.widget_lock_slot_2x1, R.id.ls2_root, R.id.ls2_img, LockBatch1Renderer.renderBatteryBar(c), 8208) }
}

class BatteryRingLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c, m, ids)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray) = simpleBmpProvider(c, m, ids, R.layout.widget_lock_slot_1x1, R.id.ls1_root, R.id.ls1_img, LockBatch1Renderer.renderBatteryRing(c), 8209) }
}
