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
import android.widget.RemoteViews
import com.widgfy.pro.R
import com.widgfy.pro.core.HomeWidgetKind
import com.widgfy.pro.core.HomeWidgetStyle
import com.widgfy.pro.core.WidgetTapAction
import com.widgfy.pro.core.WidgfyPrefs
import com.widgfy.pro.ui.MainActivity
import com.widgfy.pro.ui.WidgetConfigActivity
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

object HomeWidgetUpdater {
    const val ACTION_HOME_WIDGET_TICK = "com.widgfy.pro.ACTION_HOME_WIDGET_TICK"

    private fun drawGlassSquare(canvas: Canvas, rect: RectF, d: Float, st: HomeWidgetStyle, tiltAngleDeg: Float = 35f) {
        val w = rect.width(); val h = rect.height()
        val r = (st.cornerRadiusDp * d * st.widgetScale.coerceIn(0.85f, 1.25f)).coerceAtMost(minOf(w, h) / 2f)
        val fillA = (st.glassOpacity * 255).toInt().coerceIn(0, 255)
        val baseColor = Color.argb(fillA, Color.red(st.tintColor), Color.green(st.tintColor), Color.blue(st.tintColor))
        canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = baseColor })

        val glossA = (st.glassEdgeGlow * 72f).toInt().coerceIn(0, 95)
        if (glossA > 4) {
            canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(rect.left, rect.top, rect.left, rect.top + h * 0.44f, Color.argb(glossA, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            })
        }

        if (st.glassEdgeGlow > 0.01f) {
            val brdA = (st.glassEdgeGlow * 235f).toInt().coerceIn(12, 245)
            val dimA = (brdA * 0.14f).toInt().coerceIn(0, 80)
            val rad = Math.toRadians(tiltAngleDeg.toDouble())
            val cx = rect.centerX(); val cy = rect.centerY()
            val dx = (cos(rad) * w * 0.55).toFloat()
            val dy = (sin(rad) * h * 0.55).toFloat()
            canvas.drawRoundRect(rect, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.45f * d
                shader = LinearGradient(
                    cx - dx, cy - dy, cx + dx, cy + dy,
                    intArrayOf(Color.argb(brdA, 255, 255, 255), Color.argb(dimA, 255, 255, 255), Color.argb((brdA * 0.55f).toInt(), 255, 255, 255)),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            })
        }
    }

    fun renderSquareWidgetBitmap(context: Context, kind: HomeWidgetKind, st: HomeWidgetStyle): Bitmap {
        val d = context.resources.displayMetrics.density.coerceIn(2f, 3f)
        val labelExtraH = if (st.showWidgetName) (24f * d).toInt() else 0
        val canvasW = (220f * d).toInt()
        val canvasH = canvasW + labelExtraH
        val bmp = Bitmap.createBitmap(canvasW, canvasH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val scale = st.widgetScale.coerceIn(0.70f, 1.40f)
        val cardSide = (canvasW * 0.78f * scale).coerceIn(canvasW * 0.52f, canvasW - 4f * d)
        val left = (canvasW - cardSide) / 2f
        val top = if (st.showWidgetName) ((canvasW - cardSide) / 2f).coerceAtLeast(2f * d) else (canvasH - cardSide) / 2f
        val cardRect = RectF(left, top, left + cardSide, top + cardSide)

        drawGlassSquare(canvas, cardRect, d, st)

        val isAr = WidgfyPrefs.resolveWidgetIsArabic(context, st)
        val use24 = WidgfyPrefs.resolveWidgetUse24h(context, st)
        val arDig = st.arabicDigits
        val cal = Calendar.getInstance()
        val nowDate = cal.time
        val curStr = WidgfyPrefs.formatWidgetTime(nowDate, use24, arDig)
        val prevStr = WidgfyPrefs.formatWidgetTime((cal.clone() as Calendar).apply { add(Calendar.MINUTE, -1) }.time, use24, arDig)
        val nextStr = WidgfyPrefs.formatWidgetTime((cal.clone() as Calendar).apply { add(Calendar.MINUTE, 1) }.time, use24, arDig)
        val dateStr = WidgfyPrefs.formatWidgetDate(nowDate, isAr, arDig)
        val periodStr = WidgfyPrefs.formatWidgetPeriod(nowDate, use24, isAr, arDig)

        val tf = WidgfyPrefs.loadTypeface(context, st.fontChoice)
        val tc = st.textColor
        val subTc = Color.argb(200, Color.red(tc), Color.green(tc), Color.blue(tc))
        val dimTc = Color.argb(122, Color.red(tc), Color.green(tc), Color.blue(tc))
        val cx = cardRect.centerX()
        val cy = cardRect.centerY()
        val sRatio = cardSide / (172f * d)

        when (kind) {
            HomeWidgetKind.CLOCK -> {
                val mainPx = (st.textSizeSp * 1.10f * d * sRatio).coerceIn(22f * d, cardSide * 0.30f)
                val datePx = (11.5f * d * sRatio).coerceIn(9f * d, cardSide * 0.11f)
                val perPx = (11f * d * sRatio).coerceIn(8.5f * d, cardSide * 0.10f)

                canvas.drawText(dateStr, cx, cardRect.top + cardSide * 0.28f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = tf; color = subTc; textAlign = Paint.Align.CENTER; textSize = datePx
                })
                val mainP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.create(tf, Typeface.BOLD); color = tc; textAlign = Paint.Align.CENTER; textSize = mainPx; fontFeatureSettings = "tnum"
                }
                val fm = mainP.fontMetrics
                canvas.drawText(curStr, cx, cy - (fm.ascent + fm.descent) / 2f + cardSide * 0.02f, mainP)
                canvas.drawText(periodStr, cx, cardRect.bottom - cardSide * 0.17f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.create(tf, Typeface.BOLD); color = Color.argb(230, 56, 189, 248); textAlign = Paint.Align.CENTER; textSize = perPx
                })
            }

            HomeWidgetKind.ROLLER -> {
                val topLabel = if (isAr) "الوقت" else "Time"
                canvas.drawText(topLabel, cx, cardRect.top + cardSide * 0.16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = tf; color = subTc; textAlign = Paint.Align.CENTER; textSize = 11f * d * sRatio
                })
                val mainPx = (st.textSizeSp * 1.05f * d * sRatio).coerceIn(18f * d, cardSide * 0.25f)
                val sidePx = mainPx * 0.70f
                val sideP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = dimTc; textAlign = Paint.Align.CENTER; textSize = sidePx; fontFeatureSettings = "tnum" }
                val mainP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(tf, Typeface.BOLD); color = tc; textAlign = Paint.Align.CENTER; textSize = mainPx; fontFeatureSettings = "tnum" }

                canvas.drawText(prevStr, cx, cardRect.top + cardSide * 0.36f, sideP)
                canvas.drawText(curStr, cx, cardRect.top + cardSide * 0.56f, mainP)
                canvas.drawText(nextStr, cx, cardRect.top + cardSide * 0.72f, sideP)

                val pillW = cardSide * 0.72f; val pillH = 20f * d * sRatio
                val pr = RectF(cx - pillW / 2f, cardRect.bottom - cardSide * 0.19f, cx + pillW / 2f, cardRect.bottom - cardSide * 0.19f + pillH)
                canvas.drawRoundRect(pr, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(42, Color.red(tc), Color.green(tc), Color.blue(tc)) })
                canvas.drawRoundRect(pr, pillH / 2f, pillH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.9f * d; color = Color.argb(90, Color.red(tc), Color.green(tc), Color.blue(tc)) })
                val pP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = subTc; textAlign = Paint.Align.CENTER; textSize = 9.5f * d * sRatio }
                val pfm = pP.fontMetrics
                canvas.drawText(dateStr, cx, pr.centerY() - (pfm.ascent + pfm.descent) / 2f, pP)
            }

            HomeWidgetKind.PILL -> {
                val capW = cardSide * 0.82f; val capH = cardSide * 0.44f
                val capR = RectF(cx - capW / 2f, cardRect.top + cardSide * 0.20f, cx + capW / 2f, cardRect.top + cardSide * 0.20f + capH)
                canvas.drawRoundRect(capR, capH / 2f, capH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(38, Color.red(tc), Color.green(tc), Color.blue(tc)) })
                canvas.drawRoundRect(capR, capH / 2f, capH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.1f * d; color = Color.argb(90, Color.red(tc), Color.green(tc), Color.blue(tc)) })

                val mainPx = (st.textSizeSp * 1.05f * d * sRatio).coerceIn(18f * d, cardSide * 0.25f)
                val mainP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(tf, Typeface.BOLD); color = tc; textAlign = Paint.Align.CENTER; textSize = mainPx; fontFeatureSettings = "tnum" }
                val fm = mainP.fontMetrics
                canvas.drawText(curStr, cx, capR.centerY() - (fm.ascent + fm.descent) / 2f, mainP)
                canvas.drawText(dateStr, cx, cardRect.bottom - cardSide * 0.16f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = tf; color = subTc; textAlign = Paint.Align.CENTER; textSize = 11f * d * sRatio
                })
            }

            HomeWidgetKind.MINI -> {
                val mainPx = (st.textSizeSp * 1.12f * d * sRatio).coerceIn(20f * d, cardSide * 0.28f)
                val mainP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(tf, Typeface.BOLD); color = tc; textAlign = Paint.Align.CENTER; textSize = mainPx; fontFeatureSettings = "tnum" }
                val fm = mainP.fontMetrics
                canvas.drawText(curStr, cx, cy - (fm.ascent + fm.descent) / 2f - cardSide * 0.08f, mainP)

                val badgeW = cardSide * 0.68f; val badgeH = 22f * d * sRatio
                val br = RectF(cx - badgeW / 2f, cardRect.bottom - cardSide * 0.28f, cx + badgeW / 2f, cardRect.bottom - cardSide * 0.28f + badgeH)
                canvas.drawRoundRect(br, badgeH / 2f, badgeH / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(56, 30, 155, 247) })
                val dP = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(tf, Typeface.BOLD); color = tc; textAlign = Paint.Align.CENTER; textSize = 10f * d * sRatio }
                val dfm = dP.fontMetrics
                canvas.drawText(dateStr, cx, br.centerY() - (dfm.ascent + dfm.descent) / 2f, dP)
            }
        }

        // Optional Widget Name Label underneath (iOS style)
        if (st.showWidgetName) {
            val lbl = WidgfyPrefs.resolveWidgetDisplayName(context, kind, st).take(18)
            val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(tf, Typeface.BOLD)
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                textSize = 12f * d
                setShadowLayer(2.5f * d, 0f, 1f * d, 0xCC000000.toInt())
            }
            val ly = (cardRect.bottom + 17f * d).coerceAtMost(canvasH - 4f * d)
            canvas.drawText(lbl, canvasW / 2f, ly, lblPaint)
        }

        return bmp
    }

    fun updateAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        var anyActive = false
        listOf(
            HomeWidgetKind.CLOCK to GlassClockWidgetProvider::class.java,
            HomeWidgetKind.ROLLER to TimeRollWidgetProvider::class.java,
            HomeWidgetKind.PILL to GlassPillWidgetProvider::class.java,
            HomeWidgetKind.MINI to MiniGlassWidgetProvider::class.java
        ).forEach { (kind, cls) ->
            val ids = mgr.getAppWidgetIds(ComponentName(context, cls))
            if (ids.isNotEmpty()) {
                anyActive = true
                updateIds(context, mgr, kind, ids)
            }
        }
        scheduleNextMinuteTick(context, anyActive)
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

    fun scheduleNextMinuteTick(context: Context, hasActive: Boolean? = null) {
        val active = hasActive ?: run {
            val mgr = AppWidgetManager.getInstance(context)
            listOf(GlassClockWidgetProvider::class.java, TimeRollWidgetProvider::class.java, GlassPillWidgetProvider::class.java, MiniGlassWidgetProvider::class.java)
                .any { mgr.getAppWidgetIds(ComponentName(context, it)).isNotEmpty() }
        }
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = PendingIntent.getBroadcast(
            context, 8201,
            Intent(context, GlassClockWidgetProvider::class.java).apply { action = ACTION_HOME_WIDGET_TICK },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (!active) { am.cancel(pi); return }
        val now = System.currentTimeMillis()
        val nextMin = ((now / 60_000L) + 1L) * 60_000L + 250L
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) am.setAndAllowWhileIdle(AlarmManager.RTC, nextMin, pi)
            else am.setExactAndAllowWhileIdle(AlarmManager.RTC, nextMin, pi)
        }
    }

    fun updateIds(context: Context, mgr: AppWidgetManager, kind: HomeWidgetKind, ids: IntArray) {
        val st = WidgfyPrefs.getHomeStyle(context, kind)
        val bmp = renderSquareWidgetBitmap(context, kind, st)
        ids.forEach { id ->
            val v = RemoteViews(context.packageName, R.layout.widget_home_canvas)
            v.setImageViewBitmap(R.id.hw_canvas, bmp)
            buildTapPendingIntent(context, id, kind, st.tapAction)?.let { v.setOnClickPendingIntent(R.id.hw_root, it) }
            mgr.updateAppWidget(id, v)
        }
        scheduleNextMinuteTick(context, true)
    }
}

abstract class BaseHomeWidgetProvider(private val kind: HomeWidgetKind) : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = HomeWidgetUpdater.updateIds(c, m, kind, ids)
    override fun onDeleted(c: Context, ids: IntArray) { super.onDeleted(c, ids); HomeWidgetUpdater.scheduleNextMinuteTick(c) }
    override fun onReceive(c: Context, i: Intent) {
        super.onReceive(c, i)
        if (i.action in listOf(HomeWidgetUpdater.ACTION_HOME_WIDGET_TICK, Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_BOOT_COMPLETED)) {
            HomeWidgetUpdater.updateAll(c)
        }
    }
}

class GlassClockWidgetProvider : BaseHomeWidgetProvider(HomeWidgetKind.CLOCK)
class TimeRollWidgetProvider : BaseHomeWidgetProvider(HomeWidgetKind.ROLLER)
class GlassPillWidgetProvider : BaseHomeWidgetProvider(HomeWidgetKind.PILL)
class MiniGlassWidgetProvider : BaseHomeWidgetProvider(HomeWidgetKind.MINI)
