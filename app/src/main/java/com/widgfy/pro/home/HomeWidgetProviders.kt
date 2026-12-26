package com.widgfy.pro.home

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.util.TypedValue
import android.widget.RemoteViews
import com.widgfy.pro.R
import com.widgfy.pro.core.HomeWidgetKind
import com.widgfy.pro.core.HomeWidgetStyle
import com.widgfy.pro.core.WidgfyPrefs
import com.widgfy.pro.ui.WidgetConfigActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object HomeWidgetUpdater {
    fun renderGlassBg(context: Context, st: HomeWidgetStyle, wDp: Float, hDp: Float): Bitmap {
        val d = context.resources.displayMetrics.density.coerceIn(2f, 3f)
        val w = (wDp * d).toInt().coerceAtLeast(64); val h = (hDp * d).toInt().coerceAtLeast(64)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val canvas = Canvas(bmp)
        val pad = 1.5f * d; val rect = RectF(pad, pad, w - pad, h - pad)
        val r = (st.cornerRadiusDp * d).coerceAtMost(minOf(w, h) / 2f - pad)
        val fillA = (st.glassOpacity * 255).toInt().coerceIn(10, 240)
        val baseColor = Color.argb(fillA, Color.red(st.tintColor), Color.green(st.tintColor), Color.blue(st.tintColor))
        val topGloss = Color.argb((fillA * 0.55f).toInt().coerceIn(8, 120), 255, 255, 255)
        canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = baseColor })
        canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = LinearGradient(0f, 0f, 0f, h * 0.45f, topGloss, Color.TRANSPARENT, Shader.TileMode.CLAMP) })
        if (st.borderOpacity > 0.01f) {
            val brdA = (st.borderOpacity * 255).toInt().coerceIn(0, 255)
            canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.25f * d
                shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), Color.argb(brdA, 255, 255, 255), Color.argb(brdA / 3, 255, 255, 255), Shader.TileMode.CLAMP)
            })
        }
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

    fun updateIds(context: Context, mgr: AppWidgetManager, kind: HomeWidgetKind, ids: IntArray) {
        val st = WidgfyPrefs.getHomeStyle(context, kind)
        val use24 = WidgfyPrefs.isUse24h(context)
        val dateStr = SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(Date())
        val dayStr = SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date())
        val (wDp, hDp, layoutId) = when (kind) {
            HomeWidgetKind.CLOCK -> Triple(220f, 130f, R.layout.widget_home_clock)
            HomeWidgetKind.ROLLER -> Triple(160f, 140f, R.layout.widget_home_roller)
            HomeWidgetKind.PILL -> Triple(180f, 70f, R.layout.widget_home_pill)
            HomeWidgetKind.MINI -> Triple(90f, 90f, R.layout.widget_home_mini)
        }
        val bgBmp = renderGlassBg(context, st, wDp, hDp)
        val subCol = Color.argb(210, Color.red(st.textColor), Color.green(st.textColor), Color.blue(st.textColor))
        ids.forEach { id ->
            val v = RemoteViews(context.packageName, layoutId)
            v.setImageViewBitmap(R.id.hw_bg, bgBmp)
            val cfg = Intent(context, WidgetConfigActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                putExtra(WidgetConfigActivity.EXTRA_WIDGET_KIND, kind.id)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            v.setOnClickPendingIntent(R.id.hw_root, PendingIntent.getActivity(context, id + kind.ordinal * 10000, cfg, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            when (kind) {
                HomeWidgetKind.CLOCK -> {
                    val fmt = if (use24) "HH:mm" else "hh:mm"
                    v.setCharSequence(R.id.hw_time, "setFormat12Hour", fmt); v.setCharSequence(R.id.hw_time, "setFormat24Hour", fmt)
                    v.setTextViewTextSize(R.id.hw_time, TypedValue.COMPLEX_UNIT_SP, st.textSizeSp); v.setTextColor(R.id.hw_time, st.textColor)
                    v.setTextViewText(R.id.hw_date, dateStr); v.setTextColor(R.id.hw_date, subCol)
                    val pf = if (use24) "'24H'" else "a"
                    v.setCharSequence(R.id.hw_period, "setFormat12Hour", pf); v.setCharSequence(R.id.hw_period, "setFormat24Hour", pf)
                }
                HomeWidgetKind.ROLLER -> {
                    val hf = if (use24) "HH" else "hh"
                    v.setCharSequence(R.id.hw_hour, "setFormat12Hour", hf); v.setCharSequence(R.id.hw_hour, "setFormat24Hour", hf)
                    v.setTextViewTextSize(R.id.hw_hour, TypedValue.COMPLEX_UNIT_SP, st.textSizeSp)
                    v.setTextViewTextSize(R.id.hw_min, TypedValue.COMPLEX_UNIT_SP, st.textSizeSp)
                    v.setTextViewTextSize(R.id.hw_colon, TypedValue.COMPLEX_UNIT_SP, st.textSizeSp * 0.9f)
                    v.setTextColor(R.id.hw_hour, st.textColor); v.setTextColor(R.id.hw_min, st.textColor)
                }
                HomeWidgetKind.PILL -> {
                    val fmt = if (use24) "HH:mm" else "hh:mm a"
                    v.setCharSequence(R.id.hw_time, "setFormat12Hour", fmt); v.setCharSequence(R.id.hw_time, "setFormat24Hour", fmt)
                    v.setTextViewTextSize(R.id.hw_time, TypedValue.COMPLEX_UNIT_SP, st.textSizeSp); v.setTextColor(R.id.hw_time, st.textColor)
                    v.setTextViewText(R.id.hw_date, dateStr); v.setTextColor(R.id.hw_date, subCol)
                }
                HomeWidgetKind.MINI -> {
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
    override fun onReceive(c: Context, i: Intent) {
        super.onReceive(c, i)
        if (i.action in listOf(Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_BOOT_COMPLETED)) {
            HomeWidgetUpdater.updateAll(c)
        }
    }
}

class GlassClockWidgetProvider : BaseHomeWidgetProvider(HomeWidgetKind.CLOCK)
class TimeRollWidgetProvider : BaseHomeWidgetProvider(HomeWidgetKind.ROLLER)
class GlassPillWidgetProvider : BaseHomeWidgetProvider(HomeWidgetKind.PILL)
class MiniGlassWidgetProvider : BaseHomeWidgetProvider(HomeWidgetKind.MINI)
