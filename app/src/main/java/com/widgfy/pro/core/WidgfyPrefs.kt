package com.widgfy.pro.core

import android.content.Context
import android.graphics.Typeface
import java.io.File

enum class HomeWidgetKind(val id: String, val titleAr: String, val titleEn: String, val defaultTextSp: Float, val defaultRadiusDp: Float) {
    CLOCK("clock", "ساعة جلاس", "Glass Clock", 42f, 26f),
    ROLLER("roller", "Time Roll", "Time Roll", 30f, 26f),
    PILL("pill", "كبسولة الوقت", "Glass Pill", 18f, 22f),
    MINI("mini", "ميني جلاس", "Mini Glass", 15f, 20f)
}

enum class WidgetThemePreset(val id: String, val labelEn: String, val labelAr: String) {
    DARK("dark", "Dark", "داكن"),
    LIGHT("light", "Light", "فاتح"),
    GLASS_LIGHT("glass_light", "Glass Light", "زجاج فاتح"),
    GLASS_DARK("glass_dark", "Glass Dark", "زجاج داكن")
}

enum class WidgetTapAction(val id: String, val labelAr: String, val labelEn: String) {
    EDIT("edit", "تعديل الويدجت", "Edit Widget"),
    CLOCK_APP("clock", "فتح تطبيق الساعة", "Open Clock App"),
    OPEN_APP("app", "فتح Widgfy Pro", "Open Widgfy Pro"),
    NONE("none", "بدون إجراء", "No Action")
}

enum class LockShortcutKind(val id: String, val labelAr: String, val labelEn: String) {
    GEMINI("gemini", "Gemini", "Gemini"),
    LENS("lens", "عدسة Google", "Google Lens"),
    GOOGLE("google", "بحث Google", "Google"),
    CHROME("chrome", "Chrome", "Chrome"),
    MAPS("maps", "الخرائط", "Maps"),
    MUSIC("music", "الموسيقى", "Music"),
    INSTAGRAM("instagram", "Instagram", "Instagram"),
    TIKTOK("tiktok", "TikTok", "TikTok"),
    CAMERA("camera", "الكاميرا", "Camera"),
    SETTINGS("settings", "Widgfy Pro", "Widgfy Pro")
}

data class HomeWidgetStyle(
    val themePreset: String = WidgetThemePreset.GLASS_DARK.id,
    val motionGlassEdge: Boolean = true,
    val glassEdgeGlow: Float = 0.45f,
    val textSizeSp: Float = 30f,
    val glassOpacity: Float = 0.49f,
    val cornerRadiusDp: Float = 26f,
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val tintColor: Int = 0xFF0B0E14.toInt(),
    val fontChoice: String = "sans-medium",
    val tapAction: String = WidgetTapAction.EDIT.id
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

    val BG_SWATCHES = listOf(
        0xFF0B0E14.toInt(), 0xFFFFFFFF.toInt(), 0xFF2B303A.toInt(), 0xFF3E4652.toInt(),
        0xFF1F3B82.toInt(), 0xFF4C2D85.toInt(), 0xFF0284C7.toInt(), 0xFF0D7C66.toInt(),
        0xFF15803D.toInt(), 0xFF991B1B.toInt(), 0xFFB45309.toInt()
    )

    val TEXT_SWATCHES = listOf(
        0xFFFFFFFF.toInt(), 0xFF101826.toInt(), 0xFF9ED4FF.toInt(),
        0xFFF5D89B.toInt(), 0xFFD8E0EC.toInt(), 0xFF86EFAC.toInt(), 0xFFFDA4AF.toInt()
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

    // Lock Screen Widgets
    fun isLockFollowClockColor(c: Context) = p(c).getBoolean("lock_follow_clock", true)
    fun setLockFollowClockColor(c: Context, v: Boolean) = p(c).edit().putBoolean("lock_follow_clock", v).apply()
    fun isArabicDigits(c: Context) = p(c).getBoolean("lock_ar_digits", false)
    fun setArabicDigits(c: Context, v: Boolean) = p(c).edit().putBoolean("lock_ar_digits", v).apply()
    fun getFontChoice(c: Context) = p(c).getString("lock_font", "sans-medium") ?: "sans-medium"
    fun setFontChoice(c: Context, v: String) = p(c).edit().putString("lock_font", v).apply()
    fun getCustomFontName(c: Context) = p(c).getString("lock_custom_font_name", "") ?: ""
    fun setCustomFontName(c: Context, v: String) = p(c).edit().putString("lock_custom_font_name", v).apply()
    fun getLockTextSizeSp(c: Context) = p(c).getFloat("lock_size_sp", 11.5f).coerceIn(9f, 16f)
    fun setLockTextSizeSp(c: Context, v: Float) = p(c).edit().putFloat("lock_size_sp", v.coerceIn(9f, 16f)).apply()
    fun getLockLineGapDp(c: Context) = p(c).getFloat("lock_line_gap", 2.0f).coerceIn(0f, 6f)
    fun setLockLineGapDp(c: Context, v: Float) = p(c).edit().putFloat("lock_line_gap", v.coerceIn(0f, 6f)).apply()
    fun isLockDotEnabled(c: Context) = p(c).getBoolean("lock_dot_on", true)
    fun setLockDotEnabled(c: Context, v: Boolean) = p(c).edit().putBoolean("lock_dot_on", v).apply()
    fun getLockDotGapDp(c: Context) = p(c).getFloat("lock_dot_gap", 5.5f).coerceIn(2f, 12f)
    fun setLockDotGapDp(c: Context, v: Float) = p(c).edit().putFloat("lock_dot_gap", v.coerceIn(2f, 12f)).apply()
    fun isLockShadow(c: Context) = p(c).getBoolean("lock_shadow", true)
    fun setLockShadow(c: Context, v: Boolean) = p(c).edit().putBoolean("lock_shadow", v).apply()
    fun getLockTextColor(c: Context) = p(c).getInt("lock_color", 0xFFFFFFFF.toInt())
    fun setLockTextColor(c: Context, v: Int) = p(c).edit().putInt("lock_color", v).apply()

    // Quick Shortcuts (slot 1 & slot 2)
    fun getLockShortcut(c: Context, slot: Int): LockShortcutKind {
        val def = if (slot == 1) LockShortcutKind.GEMINI.id else LockShortcutKind.LENS.id
        val id = p(c).getString("lock_shortcut_$slot", def) ?: def
        return LockShortcutKind.values().firstOrNull { it.id == id } ?: LockShortcutKind.GEMINI
    }
    fun setLockShortcut(c: Context, slot: Int, kind: LockShortcutKind) =
        p(c).edit().putString("lock_shortcut_$slot", kind.id).apply()

    // Home Widget Style (per widget kind)
    fun getHomeStyle(c: Context, kind: HomeWidgetKind): HomeWidgetStyle {
        val k = "hw_${kind.id}_"
        return HomeWidgetStyle(
            themePreset = p(c).getString("${k}preset", WidgetThemePreset.GLASS_DARK.id) ?: WidgetThemePreset.GLASS_DARK.id,
            motionGlassEdge = p(c).getBoolean("${k}motion", true),
            glassEdgeGlow = p(c).getFloat("${k}glow", 0.45f).coerceIn(0f, 1f),
            textSizeSp = p(c).getFloat("${k}sz", kind.defaultTextSp),
            glassOpacity = p(c).getFloat("${k}op", 0.49f).coerceIn(0f, 1f),
            cornerRadiusDp = p(c).getFloat("${k}rad", kind.defaultRadiusDp).coerceIn(4f, 38f),
            textColor = p(c).getInt("${k}tc", 0xFFFFFFFF.toInt()),
            tintColor = p(c).getInt("${k}bg", 0xFF0B0E14.toInt()),
            fontChoice = p(c).getString("${k}font", "sans-medium") ?: "sans-medium",
            tapAction = p(c).getString("${k}tap", WidgetTapAction.EDIT.id) ?: WidgetTapAction.EDIT.id
        )
    }

    fun saveHomeStyle(c: Context, kind: HomeWidgetKind, st: HomeWidgetStyle) {
        val k = "hw_${kind.id}_"
        p(c).edit()
            .putString("${k}preset", st.themePreset).putBoolean("${k}motion", st.motionGlassEdge)
            .putFloat("${k}glow", st.glassEdgeGlow.coerceIn(0f, 1f)).putFloat("${k}sz", st.textSizeSp)
            .putFloat("${k}op", st.glassOpacity.coerceIn(0f, 1f)).putFloat("${k}rad", st.cornerRadiusDp.coerceIn(4f, 38f))
            .putInt("${k}tc", st.textColor).putInt("${k}bg", st.tintColor)
            .putString("${k}font", st.fontChoice).putString("${k}tap", st.tapAction).apply()
    }

    fun copyStyleToClipboard(c: Context, st: HomeWidgetStyle) {
        p(c).edit()
            .putBoolean("clip_has", true).putString("clip_preset", st.themePreset)
            .putBoolean("clip_motion", st.motionGlassEdge).putFloat("clip_glow", st.glassEdgeGlow)
            .putFloat("clip_op", st.glassOpacity).putFloat("clip_rad", st.cornerRadiusDp)
            .putInt("clip_tc", st.textColor).putInt("clip_bg", st.tintColor)
            .putString("clip_font", st.fontChoice).putString("clip_tap", st.tapAction).apply()
    }

    fun pasteStyleFromClipboard(c: Context, current: HomeWidgetStyle): HomeWidgetStyle? {
        if (!p(c).getBoolean("clip_has", false)) return null
        return current.copy(
            themePreset = p(c).getString("clip_preset", current.themePreset) ?: current.themePreset,
            motionGlassEdge = p(c).getBoolean("clip_motion", current.motionGlassEdge),
            glassEdgeGlow = p(c).getFloat("clip_glow", current.glassEdgeGlow),
            glassOpacity = p(c).getFloat("clip_op", current.glassOpacity),
            cornerRadiusDp = p(c).getFloat("clip_rad", current.cornerRadiusDp),
            textColor = p(c).getInt("clip_tc", current.textColor),
            tintColor = p(c).getInt("clip_bg", current.tintColor),
            fontChoice = p(c).getString("clip_font", current.fontChoice) ?: current.fontChoice,
            tapAction = p(c).getString("clip_tap", current.tapAction) ?: current.tapAction
        )
    }

    fun applyThemePreset(current: HomeWidgetStyle, preset: WidgetThemePreset): HomeWidgetStyle = when (preset) {
        WidgetThemePreset.DARK -> current.copy(themePreset = preset.id, tintColor = 0xFF0B0E14.toInt(), glassOpacity = 0.92f, textColor = 0xFFFFFFFF.toInt(), glassEdgeGlow = 0.25f)
        WidgetThemePreset.LIGHT -> current.copy(themePreset = preset.id, tintColor = 0xFFFFFFFF.toInt(), glassOpacity = 0.92f, textColor = 0xFF101826.toInt(), glassEdgeGlow = 0.20f)
        WidgetThemePreset.GLASS_LIGHT -> current.copy(themePreset = preset.id, tintColor = 0xFFFFFFFF.toInt(), glassOpacity = 0.34f, textColor = 0xFFFFFFFF.toInt(), glassEdgeGlow = 0.65f)
        WidgetThemePreset.GLASS_DARK -> current.copy(themePreset = preset.id, tintColor = 0xFF0B0E14.toInt(), glassOpacity = 0.49f, textColor = 0xFFFFFFFF.toInt(), glassEdgeGlow = 0.55f)
    }

    fun loadTypeface(c: Context, choice: String = getFontChoice(c)): Typeface = when (choice) {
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
