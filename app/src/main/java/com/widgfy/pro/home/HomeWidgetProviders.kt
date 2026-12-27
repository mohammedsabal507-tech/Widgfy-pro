package com.widgfy.pro.home

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.os.Build
import android.provider.AlarmClock
import android.util.TypedValue
import android.widget.RemoteViews
import com.widgfy.pro.R
import com.widgfy.pro.core.HomeWidgetKind
import com.widgfy.pro.core.HomeWidgetStyle
import com.widgfy.pro.core.WidgetTapAction
import com.widgfy.pro.core.WidgfyPrefs
import com.widgfy.pro.ui.MainActivity
import com.widgfy.pro.ui.WidgetConfigActivity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object HomeWidgetUpdater {
    const val ACTION_TIME_ROLL_TICK = "com.widgfy.pro.ACTION_TIME_ROLL_TICK"

    fun renderGlassBg(context: Context, st: HomeWidgetStyle, wDp: Float, hDp: Float, tiltAngleDeg: Float = 35f): Bitmap {
        val d = context.resources.displayMetrics.density.coerceIn(2f, 3f)
        val w = (wDp * d).toInt().coerceAtLeast(64); val h = (hDp * d).toInt().coerceAtLeast(64)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val canvas = Canvas(bmp)
        drawGlassCard(canvas, w.toFloat(), h.toFloat(), d, st, tiltAngleDeg)
        return bmp
    }

    private fun drawGlassCard(canvas: Canvas, w: Float, h: Float, d: Float, st: HomeWidgetStyle, tiltAngleDeg: Float) {
        val pad = 1.6f * d
        val rect = RectF(pad, pad, w - pad, h - pad)
        val r = (st.cornerRadiusDp * d).coerceAtMost(minOf(w, h) / 2f - pad)
        val fillA = (st.glassOpacity * 255).toInt().coerceIn(0, 255)
        val baseColor = Color.argb(fillA, Color.red(st.tintColor), Color.green(st.tintColor), Color.blue(st.tintColor))
        canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = baseColor })

        val glossA = (st.glassEdgeGlow * 70f).toInt().coerceIn(0, 95)
        if (glossA > 4) {
            canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, 0f, h * 0.42f, Color.argb(glossA, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
        }

        if (st.glassEdgeGlow > 0.01f) {
            val brdA = (st.glassEdgeGlow * 235f).toInt().coerceIn(12, 245)
            val dimA = (brdA * 0.14f).toInt().coerceIn(0, 80)
            val rad = Math.toRadians(tiltAngleDeg.toDouble())
            val cx = w / 2f; val cy = h / 2f
            val dx = (Math.cos(rad) * w * 0.55).toFloat()
            val dy = (Math.sin(rad) * h * 0.55).toFloat()
            canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.4f * d
                shader = LinearGradient(
                    cx - dx, cy - dy, cx + dx, cy + dy,
                    intArrayOf(Color.argb(brdA, 255, 255, 255), Color.argb(dimA, 255, 255, 255), Color.argb((brdA * 0.55f).toInt(), 255, 255, 255)),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            })
        }
    }

    fun renderTimeRollBitmap(context: Context, st: HomeWidgetStyle): Bitmap {
        val d = context.resources.displayMetrics.density.coerceIn(2f, 3f)
        val w = (176f * d).toInt(); val h = (176f * d).toInt()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawGlassCard(canvas, w.toFloat(), h.toFloat(), d, st, 35f)

        val use24 = WidgfyPrefs.isUse24h(context)
        val fmt = SimpleDateFormat(if (use24) "HH:mm" else "hh:mm", Locale.ENGLISH)
        val cal = Calendar.getInstance()
        val curStr = fmt.format(cal.time)
        val prevCal = (cal.clone() as Calendar).apply { add(Calendar.MINUTE, -1) }
        val nextCal = (cal.clone() as Calendar).apply { add(Calendar.MINUTE, 1) }
        val prevStr = fmt.format(prevCal.time)
        val nextStr = fmt.format(nextCal.time)
        val dateStr = SimpleDateFormat("EEE, MMM d", Locale.ENGLISH).format(cal.time)

        val tf = WidgfyPrefs.loadTypeface(context, st.fontChoice)
        val tc = st.textColor
        val cx = w / 2f

        val topPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf; color = Color.argb(175, Color.red(tc), Color.green(tc), Color.blue(tc))
            textAlign = Paint.Align.CENTER; textSize = 11.5f * d
        }
        canvas.drawText("Time", cx, h * 0.17f, topPaint)

        val mainPx = (st.textSizeSp * 1.02f * d).coerceIn(20f * d, 42f * d)
        val sidePx = mainPx * 0.72f

        val sidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf; color = Color.argb(120, Color.red(tc), Color.green(tc), Color.blue(tc))
            textAlign = Paint.Align.CENTER; textSize = sidePx; fontFeatureSettings = "tnum"
        }
        val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(tf, Typeface.BOLD)
            color = tc; textAlign = Paint.Align.CENTER; textSize = mainPx; fontFeatureSettings = "tnum"
        }

        canvas.drawText(prevStr, cx, h * 0.37f, sidePaint)
        canvas.drawText(curStr, cx, h * 0.56f, mainPaint)
        canvas.drawText(nextStr, cx, h * 0.72f, sidePaint)

        val pillW = w * 0.62f; val pillH = 22f * d
        val pillRect = RectF(cx - pillW / 2f, h * 0.80f, cx + pillW / 2f, h * 0.80f + pillH)
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, Color.red(tc), Color.green(tc), Color.blue(tc))
        })
        canvas.drawRoundRect(pillRect, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 0.9f * d
            color = Color.argb(95, Color.red(tc), Color.green(tc), Color.blue(tc))
        })
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf; color = Color.argb(230, Color.red(tc), Color.green(tc), Color.blue(tc))
            textAlign = Paint.Align.CENTER; textSize = 10.5f * d
        }
        val pfm = pillPaint.fontMetrics
        canvas.drawText(dateStr, cx, pillRect.centerY() - (pfm.ascent + pfm.descent) / 2f, pillPaint)
        return bmp
    }

    fun updateAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        updateKind(context, mgr, HomeWidgetKind.CLOCK, GlassClockWidgetProvider::class.java)
        updateKind(context, mgr, HomeWidgetKind.ROLLER, TimeRollWidgetProvider::class.java)
        updateKind(context, mgr, HomeWidgetKind.PILL, GlassPillWidgetProvider::class.java)
        updateKind(context, mgr, HomeWidgetKind.MINI, MiniGlassWidgetProvider::class.java)
    }

    fun updateKind(context: Context, mgr: AppWidgetManager, kind: HomeWidgetKind, cls: Class<*>) {
        val ids = mgr.getAppWidgetIds(ComponentName(context, cls))
        if (ids.isNotEmpty()) updateIds(context, mgr, kind, ids)
    }

    private fun buildTapPendingIntent(context: Context, widgetId: Int, kind: HomeWidgetKind, tapAction: String): PendingIntent? {
        val intent = when (tapAction) {
            WidgetTapAction.NONE.id -> return null
            WidgetTapAction.OPEN_APP.id -> Intent(context, MainActivity::class.java)
            WidgetTapAction.CLOCK_APP.id -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            else -> Intent(context, WidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(WidgetConfigActivity.EXTRA_WIDGET_KIND, kind.id)
            }
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(context, widgetId + kind.ordinal * 10000, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun scheduleTimeRollTick(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, TimeRollWidgetProvider::class.java))
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(context, 8201, Intent(context, TimeRollWidgetProvider::class.java).apply { action = ACTION_TIME_ROLL_TICK }, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (ids.isEmpty()) { am.cancel(pi); return }
        val now = System.currentTimeMillis()
        val nextMin = ((now / 60_000L) + 1L) * 60_000L + 300L
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC, nextMin, pi)
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC, nextMin, pi)
        }
    }

    fun updateIds(context: Context, mgr: AppWidgetManager, kind: HomeWidgetKind, ids: IntArray) {
        val st = WidgfyPrefs.getHomeStyle(context, kind)
        val use24 = WidgfyPrefs.isUse24h(context)
        val dateStr = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(Date())
        val dayStr = SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date())

        if (kind == HomeWidgetKind.ROLLER) {
            val rollerBmp = renderTimeRollBitmap(context, st)
            ids.forEach { id ->
                val v = RemoteViews(context.packageName, R.layout.widget_home_roller)
                v.setImageViewBitmap(R.id.hw_roller_canvas, rollerBmp)
                buildTapPendingIntent(context, id, kind, st.tapAction)?.let { v.setOnClickPendingIntent(R.id.hw_root, it) }
                mgr.updateAppWidget(id, v)
            }
            scheduleTimeRollTick(context)
            return
        }

        val (wDp, hDp, layoutId) = when (kind) {
            HomeWidgetKind.CLOCK -> Triple(220f, 130f, R.layout.widget_home_clock)
            HomeWidgetKind.PILL -> Triple(180f, 70f, R.layout.widget_home_pill)
            else -> Triple(90f, 90f, R.layout.widget_home_mini)
        }
        val bgBmp = renderGlassBg(context, st, wDp, hDp)
        val subCol = Color.argb(210, Color.red(st.textColor), Color.green(st.textColor), Color.blue(st.textColor))
        ids.forEach { id ->
            val v = RemoteViews(context.packageName, layoutId)
            v.setImageViewBitmap(R.id.hw_bg, bgBmp)
            buildTapPendingIntent(context, id, kind, st.tapAction)?.let { v.setOnClickPendingIntent(R.id.hw_root, it) }
            when (kind) {
                HomeWidgetKind.CLOCK -> {
                    val fmt = if (use24) "HH:mm" else "hh:mm"
                    v.setCharSequence(R.id.hw_time, "setFormat12Hour", fmt); v.setCharSequence(R.id.hw_time, "setFormat24Hour", fmt)
                    v.setTextViewTextSize(R.id.hw_time, TypedValue.COMPLEX_UNIT_SP, st.textSizeSp); v.setTextColor(R.id.hw_time, st.textColor)
                    v.setTextViewText(R.id.hw_date, dateStr); v.setTextColor(R.id.hw_date, subCol)
                    val pf = if (use24) "'24H'" else "a"
                    v.setCharSequence(R.id.hw_period, "setFormat12Hour", pf); v.setCharSequence(R.id.hw_period, "setFormat24Hour", pf)
                }
                HomeWidgetKind.PILL -> {
                    val fmt = if (use24) "HH:mm" else "hh:mm a"
                    v.setCharSequence(R.id.hw_time, "setFormat12Hour", fmt); v.setCharSequence(R.id.hw_time, "setFormat24Hour", fmt)
                    v.setTextViewTextSize(R.id.hw_time, TypedValue.COMPLEX_UNIT_SP, st.textSizeSp); v.setTextColor(R.id.hw_time, st.textColor)
                    v.setTextViewText(R.id.hw_date, dateStr); v.setTextColor(R.id.hw_date, subCol)
                }
                else -> {
                    val fmt = if (use24) "HH:mm" else "hh:mm"
                    v.setCharSequence(R.id.hw_time, "setFormat12Hour", fmt); v.setCharSequence(R.id.hw_time, "setFormat24Hour", fmt)
                    v.setTextViewTextSize(R.id.hw_time, TypedValue.COMPLEX_UNIT_SP, st.textSizeSp); v.setTextColor(R.id.hw_time, st.textColor)
                    v.setTextViewText(R.id.hw_date, dayStr)
                }
            }
            mgr.updateAppWidget(id, v)
        }
    }
}

abstract class BaseHomeWidgetProvider(private val kind: HomeWidgetKind) : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = HomeWidgetUpdater.updateIds(c, m, kind, ids)
    override fun onDeleted(c: Context, ids: IntArray) { super.onDeleted(c, ids); if (kind == HomeWidgetKind.ROLLER) HomeWidgetUpdater.scheduleTimeRollTick(c) }
    override fun onReceive(c: Context, i: Intent) {
        super.onReceive(c, i)
        if (i.action in listOf(HomeWidgetUpdater.ACTION_TIME_ROLL_TICK, Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_BOOT_COMPLETED)) {
            HomeWidgetUpdater.updateAll(c)
        }
    }
}

class GlassClockWidgetProvider : BaseHomeWidgetProvider(HomeWidgetKind.CLOCK)
class TimeRollWidgetProvider : BaseHomeWidgetProvider(HomeWidgetKind.ROLLER)
class GlassPillWidgetProvider : BaseHomeWidgetProvider(HomeWidgetKind.PILL)
class MiniGlassWidgetProvider : BaseHomeWidgetProvider(HomeWidgetKind.MINI)
