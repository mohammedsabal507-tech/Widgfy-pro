package com.widgfy.pro.lock

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.widgfy.pro.R
import com.widgfy.pro.core.PrayerCalculator
import com.widgfy.pro.core.WidgfyPrefs
import com.widgfy.pro.ui.MainActivity
import java.time.LocalDate
import java.time.ZoneId

object LockPrayerRenderer {
    fun shouldUseNativeClockColor(context: Context): Boolean {
        val follow = WidgfyPrefs.isLockFollowClockColor(context)
        val isCustomFont = WidgfyPrefs.getFontChoice(context) == "custom" && WidgfyPrefs.customFontFile(context).exists()
        return follow && !isCustomFont
    }

    fun render(context: Context, rows: List<Pair<String, String>>): Bitmap {
        val scale = context.resources.displayMetrics.density.coerceIn(2.5f, 3.25f)
        val w = (116f * scale).toInt().coerceAtLeast(1); val h = (52f * scale).toInt().coerceAtLeast(1)
        val padH = 4f * scale; val padV = 2.5f * scale
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); bmp.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(bmp)
        val followClock = WidgfyPrefs.isLockFollowClockColor(context)
        val tf = WidgfyPrefs.loadTypeface(context)
        val col = if (followClock) Color.WHITE else WidgfyPrefs.getLockTextColor(context)
        val sh = !followClock && WidgfyPrefs.isLockShadow(context)
        val dotOn = WidgfyPrefs.isLockDotEnabled(context)

        val lp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = tf; color = col; textAlign = Paint.Align.RIGHT; if (sh) setShadowLayer(1.6f * scale, 0f, 0.8f * scale, 0x99000000.toInt()) }
        val tp = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = tf; color = col; textAlign = Paint.Align.RIGHT; fontFeatureSettings = "tnum"; if (sh) setShadowLayer(1.6f * scale, 0f, 0.8f * scale, 0x99000000.toInt()) }
        val dp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = col; alpha = if (followClock) 255 else (Color.alpha(col) * 0.9f).toInt().coerceIn(0, 255); textAlign = Paint.Align.CENTER; if (sh) setShadowLayer(1.2f * scale, 0f, 0.6f * scale, 0x80000000.toInt()) }

        var tPx = WidgfyPrefs.getLockTextSizeSp(context) * scale
        var lGap = WidgfyPrefs.getLockLineGapDp(context) * scale
        var dGap = WidgfyPrefs.getLockDotGapDp(context) * scale
        val dot = "\u2022"; val availW = (w - padH * 2f).coerceAtLeast(1f); val availH = (h - padV * 2f).coerceAtLeast(1f)
        for (s in 0..16) {
            lp.textSize = tPx; tp.textSize = tPx; dp.textSize = tPx * 0.85f
            val fm = lp.fontMetrics; val rowH = fm.descent - fm.ascent
            val totH = rowH * rows.size + lGap * (rows.size - 1).coerceAtLeast(0)
            val totW = (rows.maxOfOrNull { tp.measureText(it.second) } ?: 0f) + (if (dotOn) dGap * 2f + dp.measureText(dot) else dGap) + (rows.maxOfOrNull { lp.measureText(it.first) } ?: 0f)
            if (totH <= availH && totW <= availW) break
            val f = minOf(if (totH > availH) availH / totH else 1f, if (totW > availW) availW / totW else 1f, 0.96f).coerceAtLeast(0.55f)
            tPx *= f; lGap *= f; dGap *= f
        }
        lp.textSize = tPx; tp.textSize = tPx; dp.textSize = tPx * 0.85f
        val fm = lp.fontMetrics; val rowH = fm.descent - fm.ascent
        val totH = rowH * rows.size + lGap * (rows.size - 1).coerceAtLeast(0)
        val maxTW = rows.maxOfOrNull { tp.measureText(it.second) } ?: 0f
        val maxLW = rows.maxOfOrNull { lp.measureText(it.first) } ?: 0f
        val dotW = if (dotOn) dp.measureText(dot) else 0f
        val totW = maxTW + (if (dotOn) dGap * 2f + dotW else dGap) + maxLW
        val sx = (w - totW) / 2f; val tx = sx + maxTW; val dx = tx + dGap + dotW / 2f; val lx = sx + totW
        var topY = (h - totH) / 2f
        for ((label, time) in rows) {
            val base = topY - fm.ascent
            canvas.drawText(time, tx, base, tp)
            if (dotOn) { val dfm = dp.fontMetrics; canvas.drawText(dot, dx, topY + rowH / 2f - (dfm.ascent + dfm.descent) / 2f, dp) }
            canvas.drawText(label, lx, base, lp); topY += rowH + lGap
        }
        return bmp
    }

    fun morningRows(c: Context): List<Pair<String, String>> {
        val t = PrayerCalculator.calculate(WidgfyPrefs.getLat(c), WidgfyPrefs.getLon(c), method = WidgfyPrefs.getCalcMethod(c), hanafiAsr = WidgfyPrefs.isAsrHanafi(c))
        val u = WidgfyPrefs.isUse24h(c); val a = WidgfyPrefs.isArabicDigits(c)
        return listOf("الفجر" to PrayerCalculator.format(t.fajr, u, a), "الشروق" to PrayerCalculator.format(t.sunrise, u, a), "الظهر" to PrayerCalculator.format(t.dhuhr, u, a))
    }

    fun eveningRows(c: Context): List<Pair<String, String>> {
        val t = PrayerCalculator.calculate(WidgfyPrefs.getLat(c), WidgfyPrefs.getLon(c), method = WidgfyPrefs.getCalcMethod(c), hanafiAsr = WidgfyPrefs.isAsrHanafi(c))
        val u = WidgfyPrefs.isUse24h(c); val a = WidgfyPrefs.isArabicDigits(c)
        return listOf("العصر" to PrayerCalculator.format(t.asr, u, a), "المغرب" to PrayerCalculator.format(t.maghrib, u, a), "العشاء" to PrayerCalculator.format(t.isha, u, a))
    }
}

object LockPrayerScheduler {
    const val ACTION_REFRESH = "com.widgfy.pro.ACTION_REFRESH_LOCK_PRAYER"
    fun refreshAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val mIds = mgr.getAppWidgetIds(ComponentName(context, PrayerMorningLockWidgetProvider::class.java))
        if (mIds.isNotEmpty()) PrayerMorningLockWidgetProvider.updateWidgets(context, mgr, mIds)
        val eIds = mgr.getAppWidgetIds(ComponentName(context, PrayerEveningLockWidgetProvider::class.java))
        if (eIds.isNotEmpty()) PrayerEveningLockWidgetProvider.updateWidgets(context, mgr, eIds)
        scheduleNextMidnight(context)
    }
    fun scheduleNextMidnight(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(context, 8101, Intent(context, PrayerMorningLockWidgetProvider::class.java).apply { action = ACTION_REFRESH }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val nextMs = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 2_000L
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMs, pi)
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextMs, pi)
        }
    }
    internal fun openLockSettingsPi(context: Context, req: Int): PendingIntent =
        PendingIntent.getActivity(context, req, Intent(context, MainActivity::class.java).apply { putExtra(MainActivity.EXTRA_OPEN_PAGE, "lock_settings"); addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP) }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

class PrayerMorningLockWidgetProvider : AppWidgetProvider() {
    override fun onReceive(c: Context, i: Intent) { super.onReceive(c, i); if (i.action in listOf(LockPrayerScheduler.ACTION_REFRESH, Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_BOOT_COMPLETED)) LockPrayerScheduler.refreshAll(c) }
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { updateWidgets(c, m, ids); LockPrayerScheduler.scheduleNextMidnight(c) }
    companion object {
        fun updateWidgets(c: Context, m: AppWidgetManager, ids: IntArray) {
            val rows = LockPrayerRenderer.morningRows(c)
            val click = LockPrayerScheduler.openLockSettingsPi(c, 8102)
            val useNative = LockPrayerRenderer.shouldUseNativeClockColor(c)
            val textSp = WidgfyPrefs.getLockTextSizeSp(c).coerceIn(9f, 13.5f)
            val dotVis = if (WidgfyPrefs.isLockDotEnabled(c)) View.VISIBLE else View.GONE
            val bmp = if (!useNative) LockPrayerRenderer.render(c, rows) else null

            ids.forEach { id ->
                val v = RemoteViews(c.packageName, R.layout.widget_lock_prayer_morning)
                if (useNative) {
                    v.setViewVisibility(R.id.lock_morning_text_group, View.VISIBLE)
                    v.setViewVisibility(R.id.lock_prayer_morning_img, View.GONE)
                    val tIds = intArrayOf(R.id.lm_t1, R.id.lm_t2, R.id.lm_t3)
                    val lIds = intArrayOf(R.id.lm_l1, R.id.lm_l2, R.id.lm_l3)
                    val dIds = intArrayOf(R.id.lm_d1, R.id.lm_d2, R.id.lm_d3)
                    for (i in 0..2) {
                        v.setTextViewText(tIds[i], rows[i].second)
                        v.setTextViewText(lIds[i], rows[i].first)
                        v.setTextViewTextSize(tIds[i], TypedValue.COMPLEX_UNIT_SP, textSp)
                        v.setTextViewTextSize(lIds[i], TypedValue.COMPLEX_UNIT_SP, textSp)
                        v.setViewVisibility(dIds[i], dotVis)
                    }
                } else {
                    v.setViewVisibility(R.id.lock_morning_text_group, View.GONE)
                    v.setViewVisibility(R.id.lock_prayer_morning_img, View.VISIBLE)
                    if (bmp != null) v.setImageViewBitmap(R.id.lock_prayer_morning_img, bmp)
                }
                v.setOnClickPendingIntent(R.id.lock_prayer_morning_root, click)
                m.updateAppWidget(id, v)
            }
        }
    }
}

class PrayerEveningLockWidgetProvider : AppWidgetProvider() {
    override fun onReceive(c: Context, i: Intent) { super.onReceive(c, i); if (i.action in listOf(LockPrayerScheduler.ACTION_REFRESH, Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_BOOT_COMPLETED)) LockPrayerScheduler.refreshAll(c) }
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) { updateWidgets(c, m, ids); LockPrayerScheduler.scheduleNextMidnight(c) }
    companion object {
        fun updateWidgets(c: Context, m: AppWidgetManager, ids: IntArray) {
            val rows = LockPrayerRenderer.eveningRows(c)
            val click = LockPrayerScheduler.openLockSettingsPi(c, 8103)
            val useNative = LockPrayerRenderer.shouldUseNativeClockColor(c)
            val textSp = WidgfyPrefs.getLockTextSizeSp(c).coerceIn(9f, 13.5f)
            val dotVis = if (WidgfyPrefs.isLockDotEnabled(c)) View.VISIBLE else View.GONE
            val bmp = if (!useNative) LockPrayerRenderer.render(c, rows) else null

            ids.forEach { id ->
                val v = RemoteViews(c.packageName, R.layout.widget_lock_prayer_evening)
                if (useNative) {
                    v.setViewVisibility(R.id.lock_evening_text_group, View.VISIBLE)
                    v.setViewVisibility(R.id.lock_prayer_evening_img, View.GONE)
                    val tIds = intArrayOf(R.id.le_t1, R.id.le_t2, R.id.le_t3)
                    val lIds = intArrayOf(R.id.le_l1, R.id.le_l2, R.id.le_l3)
                    val dIds = intArrayOf(R.id.le_d1, R.id.le_d2, R.id.le_d3)
                    for (i in 0..2) {
                        v.setTextViewText(tIds[i], rows[i].second)
                        v.setTextViewText(lIds[i], rows[i].first)
                        v.setTextViewTextSize(tIds[i], TypedValue.COMPLEX_UNIT_SP, textSp)
                        v.setTextViewTextSize(lIds[i], TypedValue.COMPLEX_UNIT_SP, textSp)
                        v.setViewVisibility(dIds[i], dotVis)
                    }
                } else {
                    v.setViewVisibility(R.id.lock_evening_text_group, View.GONE)
                    v.setViewVisibility(R.id.lock_prayer_evening_img, View.VISIBLE)
                    if (bmp != null) v.setImageViewBitmap(R.id.lock_prayer_evening_img, bmp)
                }
                v.setOnClickPendingIntent(R.id.lock_prayer_evening_root, click)
                m.updateAppWidget(id, v)
            }
        }
    }
}
