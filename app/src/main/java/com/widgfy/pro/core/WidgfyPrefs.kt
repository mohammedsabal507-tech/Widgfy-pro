package com.widgfy.pro.core

import android.content.Context
import android.graphics.Typeface
import java.io.File

enum class HomeWidgetKind(val id: String, val titleAr: String, val titleEn: String, val defaultTextSp: Float, val defaultRadiusDp: Float) {
    CLOCK("clock", "ساعة جلاس", "Glass Clock", 42f, 26f),
    ROLLER("roller", "ساعة رولر", "Time Roll", 38f, 24f),
    PILL("pill", "كبسولة الوقت", "Glass Pill", 18f, 22f),
    MINI("mini", "ميني جلاس", "Mini Glass", 15f, 20f)
}

data class HomeWidgetStyle(
    val textSizeSp: Float,
    val glassOpacity: Float,
    val cornerRadiusDp: Float,
    val borderOpacity: Float,
    val textColor: Int,
    val tintColor: Int
)

object WidgfyPrefs {
    private const val PREF_NAME = "widgfy_pro_prefs"
    const val CUSTOM_FONT_FILE = "widgfy_custom_font.ttf"

    val FONT_OPTIONS = listOf(
        "sans-medium" to "Sans Medium", "sans-bold" to "Sans Bold",
        "sans-regular" to "Sans Regular", "sans-light" to "Sans Light",
        "condensed" to "Condensed", "monospace" to "Monospace",
        "serif" to "Serif", "custom" to "خط مخصص (.ttf/.otf)"
    )

    val METHOD_OPTIONS = listOf(
        0 to "الهيئة المصرية العامة للمساحة",
        1 to "أم القرى (مكة المكرمة)",
        2 to "رابطة العالم الإسلامي (MWL)",
        3 to "ISNA (أمريكا الشمالية)"
    )

    private fun p(c: Context) = c.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    fun customFontFile(c: Context): File = File(c.filesDir, CUSTOM_FONT_FILE)

    fun isArabic(c: Context) = p(c).getBoolean("is_arabic", true)
    fun setArabic(c: Context, v: Boolean) = p(c).edit().putBoolean("is_arabic", v).apply()
    fun isDark(c: Context) = p(c).getBoolean("is_dark", true)
    fun setDark(c: Context, v: Boolean) = p(c).edit().putBoolean("is_dark", v).apply()
    fun isUse24h(c: Context) = p(c).getBoolean("use_24h", true)
    fun setUse24h(c: Context, v: Boolean) = p(c).edit().putBoolean("use_24h", v).apply()

    fun getCity(c: Context) = p(c).getString("city", "القاهرة") ?: "القاهرة"
    fun getLat(c: Context) = p(c).getFloat("lat", 30.0444f).toDouble()
    fun getLon(c: Context) = p(c).getFloat("lon", 31.2357f).toDouble()
    fun setLocation(c: Context, city: String, lat: Double, lon: Double) {
        p(c).edit().putString("city", city).putFloat("lat", lat.toFloat()).putFloat("lon", lon.toFloat()).apply()
    }
    fun getCalcMethod(c: Context) = p(c).getInt("calc_method", 0).coerceIn(0, 3)
    fun setCalcMethod(c: Context, v: Int) = p(c).edit().putInt("calc_method", v.coerceIn(0, 3)).apply()
    fun isAsrHanafi(c: Context) = p(c).getBoolean("asr_hanafi", false)
    fun setAsrHanafi(c: Context, v: Boolean) = p(c).edit().putBoolean("asr_hanafi", v).apply()
    fun getHijriOffset(c: Context) = p(c).getInt("hijri_offset", 0).coerceIn(-2, 2)
    fun setHijriOffset(c: Context, v: Int) = p(c).edit().putInt("hijri_offset", v.coerceIn(-2, 2)).apply()

    fun isArabicDigits(c: Context) = p(c).getBoolean("lock_ar_digits", false)
    fun setArabicDigits(c: Context, v: Boolean) = p(c).edit().putBoolean("lock_ar_digits", v).apply()
    fun getFontChoice(c: Context) = p(c).getString("lock_font", "sans-medium") ?: "sans-medium"
    fun setFontChoice(c: Context, v: String) = p(c).edit().putString("lock_font", v).apply()
    fun getCustomFontName(c: Context) = p(c).getString("lock_custom_font_name", "") ?: ""
    fun setCustomFontName(c: Context, v: String) = p(c).edit().putString("lock_custom_font_name", v).apply()
    fun getLockTextSizeSp(c: Context) = p(c).getFloat("lock_size_sp", 12.5f).coerceIn(9f, 16f)
    fun setLockTextSizeSp(c: Context, v: Float) = p(c).edit().putFloat("lock_size_sp", v.coerceIn(9f, 16f)).apply()
    fun getLockLineGapDp(c: Context) = p(c).getFloat("lock_line_gap", 2.5f).coerceIn(0f, 6f)
    fun setLockLineGapDp(c: Context, v: Float) = p(c).edit().putFloat("lock_line_gap", v.coerceIn(0f, 6f)).apply()
    fun isLockDotEnabled(c: Context) = p(c).getBoolean("lock_dot_on", true)
    fun setLockDotEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("lock_dot_on", v).apply()
    fun getLockDotGapDp(c: Context) = p(c).getFloat("lock_dot_gap", 5.5f).coerceIn(2f, 12f)
    fun setLockDotGapDp(c: Context, v: Float) = p(c).edit().putFloat("lock_dot_gap", v.coerceIn(2f, 12f)).apply()
    fun isLockShadow(c: Context) = p(c).getBoolean("lock_shadow", true)
    fun setLockShadow(c: Context, v: Boolean) = p(c).edit().putBoolean("lock_shadow", v).apply()
    fun getLockTextColor(c: Context) = p(c).getInt("lock_color", 0xFFFFFFFF.toInt())
    fun setLockTextColor(c: Context, v: Int) = p(c).edit().putInt("lock_color", v).apply()

    fun getHomeStyle(c: Context, kind: HomeWidgetKind): HomeWidgetStyle {
        val k = "hw_${kind.id}_"
        return HomeWidgetStyle(
            textSizeSp = p(c).getFloat("${k}sz", kind.defaultTextSp),
            glassOpacity = p(c).getFloat("${k}op", 0.36f).coerceIn(0.05f, 0.90f),
            cornerRadiusDp = p(c).getFloat("${k}rad", kind.defaultRadiusDp).coerceIn(4f, 38f),
            borderOpacity = p(c).getFloat("${k}brd", 0.35f).coerceIn(0f, 0.95f),
            textColor = p(c).getInt("${k}tc", 0xFFFFFFFF.toInt()),
            tintColor = p(c).getInt("${k}bg", 0xFF1A2636.toInt())
        )
    }

    fun saveHomeStyle(c: Context, kind: HomeWidgetKind, st: HomeWidgetStyle) {
        val k = "hw_${kind.id}_"
        p(c).edit()
            .putFloat("${k}sz", st.textSizeSp).putFloat("${k}op", st.glassOpacity.coerceIn(0.05f, 0.90f))
            .putFloat("${k}rad", st.cornerRadiusDp.coerceIn(4f, 38f)).putFloat("${k}brd", st.borderOpacity.coerceIn(0f, 0.95f))
            .putInt("${k}tc", st.textColor).putInt("${k}bg", st.tintColor).apply()
    }

    fun loadTypeface(c: Context): Typeface = when (getFontChoice(c)) {
        "custom" -> {
            val f = customFontFile(c)
            if (f.exists() && f.length() > 0L) runCatching { Typeface.createFromFile(f) }.getOrNull() ?: Typeface.create("sans-serif-medium", Typeface.NORMAL)
            else Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        "sans-bold" -> Typeface.create("sans-serif", Typeface.BOLD)
        "sans-regular" -> Typeface.create("sans-serif", Typeface.NORMAL)
        "sans-light" -> Typeface.create("sans-serif-light", Typeface.NORMAL)
        "condensed" -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
        "monospace" -> Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        "serif" -> Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        else -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    fun toArabicDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) { if (ch in '0'..'9') sb.append(('\u0660'.code + (ch - '0')).toChar()) else sb.append(ch) }
        return sb.toString()
    }
}
