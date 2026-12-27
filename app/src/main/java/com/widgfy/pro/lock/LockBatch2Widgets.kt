package com.widgfy.pro.lock

import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.widget.RemoteViews
import com.widgfy.pro.R
import com.widgfy.pro.core.PrayerCalculator
import com.widgfy.pro.core.WidgfyPrefs
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.time.LocalTime
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.*

data class WeatherSnapshot(
    val temp: Int, val high: Int, val low: Int, val code: Int,
    val windKmh: Int, val windDirDeg: Int, val rainPct: Int, val aqi: Int,
    val sunrise: String, val sunset: String, val hasData: Boolean
)

object LockWeatherRepo {
    private const val PREF = "widgfy_weather_cache"
    private const val CACHE_TTL_MS = 20 * 60 * 1000L

    fun cached(c: Context): WeatherSnapshot {
        val p = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val times = PrayerCalculator.calculate(WidgfyPrefs.getLat(c), WidgfyPrefs.getLon(c))
        val sr = PrayerCalculator.format(times.sunrise, WidgfyPrefs.isUse24h(c), false)
        val ss = PrayerCalculator.format(times.maghrib, WidgfyPrefs.isUse24h(c), false)
        return WeatherSnapshot(
            p.getInt("temp", 22), p.getInt("high", 26), p.getInt("low", 15), p.getInt("code", 0),
            p.getInt("wind", 12), p.getInt("wind_dir", 0), p.getInt("rain", 0), p.getInt("aqi", 35),
            p.getString("sunrise", sr) ?: sr, p.getString("sunset", ss) ?: ss, p.getBoolean("has_data", false)
        )
    }

    fun fetchIfStale(c: Context, force: Boolean = false): WeatherSnapshot {
        val p = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!force && p.getBoolean("has_data", false) && (now - p.getLong("ts", 0L)) < CACHE_TTL_MS) return cached(c)
        val lat = WidgfyPrefs.getLat(c); val lon = WidgfyPrefs.getLon(c); val ed = p.edit(); var updated = false
        runCatching {
            val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code,wind_speed_10m,wind_direction_10m,precipitation_probability" +
                "&daily=temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max&timezone=auto&forecast_days=1"
            val json = JSONObject(httpGet(url) ?: return@runCatching)
            val cur = json.optJSONObject("current"); val daily = json.optJSONObject("daily")
            if (cur != null) {
                ed.putInt("temp", cur.optDouble("temperature_2m", 22.0).roundToInt())
                ed.putInt("code", cur.optInt("weather_code", 0))
                ed.putInt("wind", cur.optDouble("wind_speed_10m", 10.0).roundToInt())
                ed.putInt("wind_dir", cur.optDouble("wind_direction_10m", 0.0).roundToInt())
                val cr = cur.optInt("precipitation_probability", -1); if (cr >= 0) ed.putInt("rain", cr.coerceIn(0, 100))
                updated = true
            }
            if (daily != null) {
                daily.optJSONArray("temperature_2m_max")?.optDouble(0)?.let { if (!it.isNaN()) ed.putInt("high", it.roundToInt()) }
                daily.optJSONArray("temperature_2m_min")?.optDouble(0)?.let { if (!it.isNaN()) ed.putInt("low", it.roundToInt()) }
                if (cur?.optInt("precipitation_probability", -1) == -1) daily.optJSONArray("precipitation_probability_max")?.optInt(0)?.let { ed.putInt("rain", it.coerceIn(0, 100)) }
                daily.optJSONArray("sunrise")?.optString(0)?.substringAfter("T")?.take(5)?.let { ed.putString("sunrise", it) }
                daily.optJSONArray("sunset")?.optString(0)?.substringAfter("T")?.take(5)?.let { ed.putString("sunset", it) }
            }
        }
        runCatching {
            val aqi = JSONObject(httpGet("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon&current=us_aqi") ?: return@runCatching).optJSONObject("current")?.optInt("us_aqi", -1) ?: -1
            if (aqi >= 0) ed.putInt("aqi", aqi.coerceIn(0, 500))
        }
        if (updated) ed.putBoolean("has_data", true).putLong("ts", now).apply()
        return cached(c)
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply { connectTimeout = 8_000; readTimeout = 10_000; requestMethod = "GET" }
            if (conn.responseCode in 200..299) conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() } else null
        } catch (_: Exception) { null } finally { conn?.disconnect() }
    }

    fun weatherLabelAr(code: Int): Pair<String, String> = when (code) {
        0 -> "☀" to "صافي"; in 1..2 -> "⛅" to "غائم جزئياً"; 3 -> "☁" to "غائم"
        in 45..48 -> "🌫" to "ضباب"; in 51..67 -> "🌧" to "مطر"; in 71..77 -> "❄" to "ثلج"
        in 80..82 -> "🌦" to "زخات مطر"; in 95..99 -> "⛈" to "عاصفة"; else -> "☀" to "معتدل"
    }

    fun windDirAr(deg: Int): String = arrayOf("ش", "ش.شر", "شر", "ج.شر", "ج", "ج.غ", "غ", "ش.غ")[((deg % 360 + 360) % 360 + 22) / 45 % 8]
}

object LockBatch2Renderer {
    private fun baseColor(c: Context): Int = if (WidgfyPrefs.isLockFollowClockColor(c)) Color.WHITE else WidgfyPrefs.getLockTextColor(c)
    private fun dimColor(col: Int, alpha: Int = 110): Int = Color.argb(alpha, Color.red(col), Color.green(col), Color.blue(col))
    private fun fmtNum(c: Context, s: String): String = if (WidgfyPrefs.isArabicDigits(c)) WidgfyPrefs.toArabicDigits(s) else s

    private fun drawArcGauge(cv: Canvas, s: Int, d: Float, col: Int, progress: Float, centerText: String, bottomText: String, centerSp: Float = 14f) {
        val stroke = 3.8f * d; val pad = stroke + 1.5f * d; val oval = RectF(pad, pad, s - pad, s - pad)
        cv.drawArc(oval, 135f, 270f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND; color = dimColor(col, 85) })
        cv.drawArc(oval, 135f, 270f * progress.coerceIn(0.03f, 1f), false, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND; color = col })
        val angRad = Math.toRadians(135.0 + 270.0 * progress.coerceIn(0.03f, 1f)); val r = (s - pad * 2f) / 2f
        cv.drawCircle(s / 2f + (r * cos(angRad)).toFloat(), s / 2f + (r * sin(angRad)).toFloat(), stroke * 0.62f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
        val cx = s / 2f
        cv.drawText(centerText, cx, s * 0.56f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif-medium", Typeface.BOLD); color = col; textAlign = Paint.Align.CENTER; textSize = centerSp * d; fontFeatureSettings = "tnum" })
        cv.drawText(bottomText, cx, s * 0.87f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); color = dimColor(col, 220); textAlign = Paint.Align.CENTER; textSize = 8.2f * d; fontFeatureSettings = "tnum" })
    }

    fun renderWeatherCondition(c: Context, w: WeatherSnapshot): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f)
        val bw = (124f * d).toInt(); val bh = (52f * d).toInt(); val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888); val cv = Canvas(bmp)
        val col = baseColor(c); val tf = WidgfyPrefs.loadTypeface(c); val (icon, desc) = LockWeatherRepo.weatherLabelAr(w.code)
        cv.drawText("$icon ${fmtNum(c, "${w.temp}°")}", bw - 6f * d, bh * 0.44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(tf, Typeface.BOLD); color = col; textAlign = Paint.Align.RIGHT; textSize = 15.5f * d; fontFeatureSettings = "tnum" })
        cv.drawText(desc, 6f * d, bh * 0.42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = col; textAlign = Paint.Align.LEFT; textSize = 10.5f * d })
        cv.drawText(fmtNum(c, "ع:${w.high}°  ص:${w.low}°"), bw - 6f * d, bh * 0.80f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = dimColor(col, 210); textAlign = Paint.Align.RIGHT; textSize = 9.5f * d; fontFeatureSettings = "tnum" })
        cv.drawText(WidgfyPrefs.getCity(c).take(12), 6f * d, bh * 0.80f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = dimColor(col, 190); textAlign = Paint.Align.LEFT; textSize = 9.5f * d })
        return bmp
    }

    fun renderTempGauge(c: Context, w: WeatherSnapshot): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f); val s = (52f * d).toInt(); val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val prog = if (w.high > w.low) ((w.temp - w.low).toFloat() / (w.high - w.low)).coerceIn(0f, 1f) else 0.5f
        drawArcGauge(Canvas(bmp), s, d, baseColor(c), prog, fmtNum(c, "${w.temp}°"), fmtNum(c, "${w.low}°-${w.high}°"), 13.5f)
        return bmp
    }

    fun renderSunEvents(c: Context, w: WeatherSnapshot): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f); val s = (52f * d).toInt(); val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp); val col = baseColor(c); val tf = WidgfyPrefs.loadTypeface(c)
        val isSunsetNext = LocalTime.now().hour in 6..18; val cx = s / 2f; val hy = s * 0.44f
        cv.drawLine(s * 0.16f, hy, s * 0.84f, hy, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dimColor(col, 140); strokeWidth = 1.4f * d; strokeCap = Paint.Cap.ROUND })
        cv.drawArc(RectF(cx - 10f * d, hy - 10f * d, cx + 10f * d, hy + 10f * d), 180f, 180f, false, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.2f * d; color = col })
        cv.drawText(if (isSunsetNext) "↓" else "↑", cx, hy - 11f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col; textAlign = Paint.Align.CENTER; textSize = 9f * d })
        cv.drawText(fmtNum(c, if (isSunsetNext) w.sunset else w.sunrise), cx, s * 0.72f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(tf, Typeface.BOLD); color = col; textAlign = Paint.Align.CENTER; textSize = 11.5f * d; fontFeatureSettings = "tnum" })
        cv.drawText(if (isSunsetNext) "غروب" else "شروق", cx, s * 0.90f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = dimColor(col, 200); textAlign = Paint.Align.CENTER; textSize = 8.5f * d })
        return bmp
    }

    fun renderMoonPhase(c: Context): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f); val bw = (124f * d).toInt(); val bh = (52f * d).toInt()
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888); val cv = Canvas(bmp); val col = baseColor(c); val tf = WidgfyPrefs.loadTypeface(c)
        val synodic = 29.53058867; val phase = ((((System.currentTimeMillis() / 86_400_000.0) - 10962.76) % synodic) + synodic) % synodic / synodic
        val illum = ((1.0 - cos(2.0 * PI * phase)) / 2.0 * 100.0).roundToInt().coerceIn(0, 100)
        val phaseName = when { phase < 0.03 || phase >= 0.97 -> "محاق"; phase < 0.22 -> "هلال متزايد"; phase < 0.28 -> "تربيع أول"; phase < 0.47 -> "أحدب متزايد"; phase < 0.53 -> "بدر مكتمل"; phase < 0.72 -> "أحدب متناقص"; phase < 0.78 -> "تربيع أخير"; else -> "هلال متناقص" }
        val r = 15f * d; val mx = 22f * d; val my = bh / 2f
        cv.drawCircle(mx, my, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dimColor(col, 65) })
        val litRect = RectF(mx - r, my - r, mx + r, my + r); val litP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col }
        if (phase < 0.5) cv.drawArc(litRect, -90f, 180f, true, litP) else cv.drawArc(litRect, 90f, 180f, true, litP)
        val rx = abs(cos(2.0 * PI * phase)).toFloat() * r
        cv.drawOval(RectF(mx - rx, my - r, mx + rx, my + r), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (phase in 0.25..0.75) col else dimColor(col, 50) })
        cv.drawCircle(mx, my, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f * d; color = dimColor(col, 180) })
        cv.drawText(phaseName, bw - 6f * d, bh * 0.44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(tf, Typeface.BOLD); color = col; textAlign = Paint.Align.RIGHT; textSize = 12f * d })
        cv.drawText(fmtNum(c, "إضاءة $illum%"), bw - 6f * d, bh * 0.76f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = dimColor(col, 210); textAlign = Paint.Align.RIGHT; textSize = 10f * d; fontFeatureSettings = "tnum" })
        return bmp
    }

    fun renderWindGauge(c: Context, w: WeatherSnapshot): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f); val s = (52f * d).toInt(); val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        drawArcGauge(Canvas(bmp), s, d, baseColor(c), (w.windKmh / 60f).coerceIn(0.05f, 1f), fmtNum(c, "${w.windKmh}"), "${LockWeatherRepo.windDirAr(w.windDirDeg)} كم/س", 13.5f)
        return bmp
    }

    fun renderRainGauge(c: Context, w: WeatherSnapshot): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f); val s = (52f * d).toInt(); val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        drawArcGauge(Canvas(bmp), s, d, baseColor(c), w.rainPct / 100f, fmtNum(c, "${w.rainPct}%"), "💧 مطر", 12.5f)
        return bmp
    }

    fun renderAqiGauge(c: Context, w: WeatherSnapshot): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f); val s = (52f * d).toInt(); val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        drawArcGauge(Canvas(bmp), s, d, baseColor(c), (w.aqi / 200f).coerceIn(0.05f, 1f), fmtNum(c, "${w.aqi}"), "AQI", 13.5f)
        return bmp
    }

    fun renderNextAlarm(c: Context): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f); val bw = (124f * d).toInt(); val bh = (52f * d).toInt()
        val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888); val cv = Canvas(bmp); val col = baseColor(c); val tf = WidgfyPrefs.loadTypeface(c)
        val next = (c.getSystemService(Context.ALARM_SERVICE) as AlarmManager).nextAlarmClock
        val title: String; val timeText: String
        if (next != null) {
            val dt = Date(next.triggerTime)
            title = "⏰ المنبّه • ${SimpleDateFormat("EEE", Locale("ar")).format(dt)}"
            timeText = fmtNum(c, SimpleDateFormat(if (WidgfyPrefs.isUse24h(c)) "HH:mm" else "hh:mm a", Locale.ENGLISH).format(dt))
        } else { title = "⏰ المنبّه التالي"; timeText = "لا يوجد منبّه" }
        cv.drawText(title, bw - 6f * d, bh * 0.40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; color = dimColor(col, 215); textAlign = Paint.Align.RIGHT; textSize = 10f * d })
        cv.drawText(timeText, bw - 6f * d, bh * 0.78f, Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create(tf, Typeface.BOLD); color = col; textAlign = Paint.Align.RIGHT; textSize = 14.5f * d; fontFeatureSettings = "tnum" })
        return bmp
    }
}

object LockBatch2Updater {
    fun refreshAll(c: Context, forceWeather: Boolean = false) {
        val appCtx = c.applicationContext
        thread {
            val snap = LockWeatherRepo.fetchIfStale(appCtx, forceWeather)
            val m = AppWidgetManager.getInstance(appCtx)
            fun upd(cls: Class<*>, fn: (Context, AppWidgetManager, IntArray, WeatherSnapshot) -> Unit) {
                val ids = m.getAppWidgetIds(ComponentName(appCtx, cls)); if (ids.isNotEmpty()) fn(appCtx, m, ids, snap)
            }
            upd(WeatherConditionLockWidgetProvider::class.java, WeatherConditionLockWidgetProvider::update)
            upd(WeatherTempGaugeLockWidgetProvider::class.java, WeatherTempGaugeLockWidgetProvider::update)
            upd(SunEventsLockWidgetProvider::class.java, SunEventsLockWidgetProvider::update)
            upd(WindGaugeLockWidgetProvider::class.java, WindGaugeLockWidgetProvider::update)
            upd(RainGaugeLockWidgetProvider::class.java, RainGaugeLockWidgetProvider::update)
            upd(AqiGaugeLockWidgetProvider::class.java, AqiGaugeLockWidgetProvider::update)
            MoonPhaseLockWidgetProvider.refresh(appCtx, m)
            AnalogClockLockWidgetProvider.refresh(appCtx, m)
            NextAlarmLockWidgetProvider.refresh(appCtx, m)
        }
    }
}

private fun pushBmp(c: Context, m: AppWidgetManager, ids: IntArray, is2x1: Boolean, bmp: Bitmap, req: Int) {
    val layout = if (is2x1) R.layout.widget_lock_slot_2x1 else R.layout.widget_lock_slot_1x1
    val rootId = if (is2x1) R.id.ls2_root else R.id.ls1_root; val imgId = if (is2x1) R.id.ls2_img else R.id.ls1_img
    val pi = LockPrayerScheduler.openLockSettingsPi(c, req)
    ids.forEach { id -> val v = RemoteViews(c.packageName, layout); v.setImageViewBitmap(imgId, bmp); v.setOnClickPendingIntent(rootId, pi); m.updateAppWidget(id, v) }
}

private fun asyncWeatherUpdate(provider: AppWidgetProvider, c: Context, m: AppWidgetManager, ids: IntArray, fn: (Context, AppWidgetManager, IntArray, WeatherSnapshot) -> Unit) {
    val pending: BroadcastReceiver.PendingResult = provider.goAsync(); val appCtx = c.applicationContext
    thread { try { fn(appCtx, m, ids, LockWeatherRepo.fetchIfStale(appCtx)) } finally { pending.finish() } }
}

class WeatherConditionLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = asyncWeatherUpdate(this, c, m, ids, ::update)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray, w: WeatherSnapshot) = pushBmp(c, m, ids, true, LockBatch2Renderer.renderWeatherCondition(c, w), 8301) }
}
class WeatherTempGaugeLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = asyncWeatherUpdate(this, c, m, ids, ::update)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray, w: WeatherSnapshot) = pushBmp(c, m, ids, false, LockBatch2Renderer.renderTempGauge(c, w), 8302) }
}
class SunEventsLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = asyncWeatherUpdate(this, c, m, ids, ::update)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray, w: WeatherSnapshot) = pushBmp(c, m, ids, false, LockBatch2Renderer.renderSunEvents(c, w), 8303) }
}
class WindGaugeLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = asyncWeatherUpdate(this, c, m, ids, ::update)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray, w: WeatherSnapshot) = pushBmp(c, m, ids, false, LockBatch2Renderer.renderWindGauge(c, w), 8304) }
}
class RainGaugeLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = asyncWeatherUpdate(this, c, m, ids, ::update)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray, w: WeatherSnapshot) = pushBmp(c, m, ids, false, LockBatch2Renderer.renderRainGauge(c, w), 8305) }
}
class AqiGaugeLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = asyncWeatherUpdate(this, c, m, ids, ::update)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray, w: WeatherSnapshot) = pushBmp(c, m, ids, false, LockBatch2Renderer.renderAqiGauge(c, w), 8306) }
}
class MoonPhaseLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = pushBmp(c, m, ids, true, LockBatch2Renderer.renderMoonPhase(c), 8307)
    companion object { fun refresh(c: Context, m: AppWidgetManager) { val ids = m.getAppWidgetIds(ComponentName(c, MoonPhaseLockWidgetProvider::class.java)); if (ids.isNotEmpty()) pushBmp(c, m, ids, true, LockBatch2Renderer.renderMoonPhase(c), 8307) } }
}
class AnalogClockLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c, m, ids)
    companion object {
        fun update(c: Context, m: AppWidgetManager, ids: IntArray) {
            val pi = LockPrayerScheduler.openLockSettingsPi(c, 8308)
            ids.forEach { id -> val v = RemoteViews(c.packageName, R.layout.widget_lock_analog_clock); v.setOnClickPendingIntent(R.id.lac_root, pi); m.updateAppWidget(id, v) }
        }
        fun refresh(c: Context, m: AppWidgetManager) { val ids = m.getAppWidgetIds(ComponentName(c, AnalogClockLockWidgetProvider::class.java)); if (ids.isNotEmpty()) update(c, m, ids) }
    }
}
class NextAlarmLockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = pushBmp(c, m, ids, true, LockBatch2Renderer.renderNextAlarm(c), 8309)
    override fun onReceive(c: Context, i: Intent) { super.onReceive(c, i); if (i.action == AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED) refresh(c, AppWidgetManager.getInstance(c)) }
    companion object { fun refresh(c: Context, m: AppWidgetManager) { val ids = m.getAppWidgetIds(ComponentName(c, NextAlarmLockWidgetProvider::class.java)); if (ids.isNotEmpty()) pushBmp(c, m, ids, true, LockBatch2Renderer.renderNextAlarm(c), 8309) } }
}
