package com.widgfy.pro.core

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class HomeWidgetKind(val id: String, val titleAr: String, val titleEn: String, val defaultTextSp: Float, val defaultRadiusDp: Float) {
    CLOCK("clock", "ساعة جلاس", "Glass Clock", 36f, 28f),
    ROLLER("roller", "Time Roll", "Time Roll", 28f, 28f),
    PILL("pill", "كبسولة الوقت", "Glass Pill", 28f, 28f),
    MINI("mini", "ميني جلاس", "Mini Glass", 30f, 28f)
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
    val widgetScale: Float = 1.0f, // 0.70f..1.40f (100% normal, >100% enlarges)
    val glassOpacity: Float = 0.49f,
    val cornerRadiusDp: Float = 28f,
    val textColor: Int = 0xFFFFFFFF.toInt(),
    val tintColor: Int = 0xFF0B0E14.toInt(),
    val fontChoice: String = "sans-medium",
    val tapAction: String = WidgetTapAction.EDIT.id,
    val widgetLang: String = "auto",   // "auto", "ar", "en"
    val arabicDigits: Boolean = false, // false = 12:30, true = ١٢:٣٠
    val timeFormat: String = "auto",   // "auto", "12", "24"
    val showWidgetName: Boolean = false,
    val customWidgetName: String = ""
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

    private val AR_DAYS = arrayOf("الأحد", "الإثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
    private val AR_MONTHS = arrayOf("يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر")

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

    fun getLockShortcut(c: Context, slot: Int): LockShortcutKind {
        val def = if (slot == 1) LockShortcutKind.GEMINI.id else LockShortcutKind.LENS.id
        val id = p(c).getString("lock_shortcut_$slot", def) ?: def
        return LockShortcutKind.values().firstOrNull { it.id == id } ?: LockShortcutKind.GEMINI
    }
    fun setLockShortcut(c: Context, slot: Int, kind: LockShortcutKind) =
        p(c).edit().putString("lock_shortcut_$slot", kind.id).apply()

    // Extract live colors from current device wallpaper (no storage permission needed)
    fun extractWallpaperColors(c: Context): List<Int> {
        val out = LinkedHashSet<Int>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            runCatching {
                val wm = WallpaperManager.getInstance(c)
                val wc = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                wc?.primaryColor?.toArgb()?.let { out.add(0xFF000000.toInt() or it) }
                wc?.secondaryColor?.toArgb()?.let { out.add(0xFF000000.toInt() or it) }
                wc?.tertiaryColor?.toArgb()?.let { out.add(0xFF000000.toInt() or it) }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            listOf(
                android.R.color.system_accent1_500,
                android.R.color.system_accent1_200,
                android.R.color.system_accent2_500,
                android.R.color.system_accent3_500,
                android.R.color.system_neutral1_800,
                android.R.color.system_neutral1_100
            ).forEach { resId ->
                runCatching { out.add(0xFF000000.toInt() or c.getColor(resId)) }
            }
        }
        out.firstOrNull()?.let { base ->
            val hsv = FloatArray(3)
            AndroidColor.colorToHSV(base, hsv)
            out.add(AndroidColor.HSVToColor(floatArrayOf(hsv[0], (hsv[1] * 0.85f).coerceIn(0f, 1f), (hsv[2] * 0.45f).coerceIn(0.12f, 0.9f))))
            out.add(AndroidColor.HSVToColor(floatArrayOf(hsv[0], (hsv[1] * 0.5f).coerceIn(0f, 1f), (hsv[2] * 1.25f).coerceIn(0.55f, 1f))))
        }
        return out.toList().take(9)
    }

    // Home Widget Style (per widget kind)
    fun getHomeStyle(c: Context, kind: HomeWidgetKind): HomeWidgetStyle {
        val k = "hw_${kind.id}_"
        return HomeWidgetStyle(
            themePreset = p(c).getString("${k}preset", WidgetThemePreset.GLASS_DARK.id) ?: WidgetThemePreset.GLASS_DARK.id,
            motionGlassEdge = p(c).getBoolean("${k}motion", true),
            glassEdgeGlow = p(c).getFloat("${k}glow", 0.45f).coerceIn(0f, 1f),
            textSizeSp = p(c).getFloat("${k}sz", kind.defaultTextSp),
            widgetScale = p(c).getFloat("${k}scale", 1.0f).coerceIn(0.70f, 1.40f),
            glassOpacity = p(c).getFloat("${k}op", 0.49f).coerceIn(0f, 1f),
            cornerRadiusDp = p(c).getFloat("${k}rad", kind.defaultRadiusDp).coerceIn(4f, 40f),
            textColor = p(c).getInt("${k}tc", 0xFFFFFFFF.toInt()),
            tintColor = p(c).getInt("${k}bg", 0xFF0B0E14.toInt()),
            fontChoice = p(c).getString("${k}font", "sans-medium") ?: "sans-medium",
            tapAction = p(c).getString("${k}tap", WidgetTapAction.EDIT.id) ?: WidgetTapAction.EDIT.id,
            widgetLang = p(c).getString("${k}lang", "auto") ?: "auto",
            arabicDigits = p(c).getBoolean("${k}ardig", false),
            timeFormat = p(c).getString("${k}tfmt", "auto") ?: "auto",
            showWidgetName = p(c).getBoolean("${k}showlbl", false),
            customWidgetName = p(c).getString("${k}clbl", "") ?: ""
        )
    }

    fun saveHomeStyle(c: Context, kind: HomeWidgetKind, st: HomeWidgetStyle) {
        val k = "hw_${kind.id}_"
        p(c).edit()
            .putString("${k}preset", st.themePreset).putBoolean("${k}motion", st.motionGlassEdge)
            .putFloat("${k}glow", st.glassEdgeGlow.coerceIn(0f, 1f)).putFloat("${k}sz", st.textSizeSp)
            .putFloat("${k}scale", st.widgetScale.coerceIn(0.70f, 1.40f))
            .putFloat("${k}op", st.glassOpacity.coerceIn(0f, 1f)).putFloat("${k}rad", st.cornerRadiusDp.coerceIn(4f, 40f))
            .putInt("${k}tc", st.textColor).putInt("${k}bg", st.tintColor)
            .putString("${k}font", st.fontChoice).putString("${k}tap", st.tapAction)
            .putString("${k}lang", st.widgetLang).putBoolean("${k}ardig", st.arabicDigits)
            .putString("${k}tfmt", st.timeFormat).putBoolean("${k}showlbl", st.showWidgetName)
            .putString("${k}clbl", st.customWidgetName).apply()
    }

    fun copyStyleToClipboard(c: Context, st: HomeWidgetStyle) {
        p(c).edit()
            .putBoolean("clip_has", true).putString("clip_preset", st.themePreset)
            .putBoolean("clip_motion", st.motionGlassEdge).putFloat("clip_glow", st.glassEdgeGlow)
            .putFloat("clip_scale", st.widgetScale)
            .putFloat("clip_op", st.glassOpacity).putFloat("clip_rad", st.cornerRadiusDp)
            .putInt("clip_tc", st.textColor).putInt("clip_bg", st.tintColor)
            .putString("clip_font", st.fontChoice).putString("clip_tap", st.tapAction)
            .putString("clip_lang", st.widgetLang).putBoolean("clip_ardig", st.arabicDigits)
            .putString("clip_tfmt", st.timeFormat).putBoolean("clip_showlbl", st.showWidgetName).apply()
    }

    fun pasteStyleFromClipboard(c: Context, current: HomeWidgetStyle): HomeWidgetStyle? {
        if (!p(c).getBoolean("clip_has", false)) return null
        return current.copy(
            themePreset = p(c).getString("clip_preset", current.themePreset) ?: current.themePreset,
            motionGlassEdge = p(c).getBoolean("clip_motion", current.motionGlassEdge),
            glassEdgeGlow = p(c).getFloat("clip_glow", current.glassEdgeGlow),
            widgetScale = p(c).getFloat("clip_scale", current.widgetScale),
            glassOpacity = p(c).getFloat("clip_op", current.glassOpacity),
            cornerRadiusDp = p(c).getFloat("clip_rad", current.cornerRadiusDp),
            textColor = p(c).getInt("clip_tc", current.textColor),
            tintColor = p(c).getInt("clip_bg", current.tintColor),
            fontChoice = p(c).getString("clip_font", current.fontChoice) ?: current.fontChoice,
            tapAction = p(c).getString("clip_tap", current.tapAction) ?: current.tapAction,
            widgetLang = p(c).getString("clip_lang", current.widgetLang) ?: current.widgetLang,
            arabicDigits = p(c).getBoolean("clip_ardig", current.arabicDigits),
            timeFormat = p(c).getString("clip_tfmt", current.timeFormat) ?: current.timeFormat,
            showWidgetName = p(c).getBoolean("clip_showlbl", current.showWidgetName)
        )
    }

    fun applyThemePreset(current: HomeWidgetStyle, preset: WidgetThemePreset): HomeWidgetStyle = when (preset) {
        WidgetThemePreset.DARK -> current.copy(themePreset = preset.id, tintColor = 0xFF0B0E14.toInt(), glassOpacity = 0.92f, textColor = 0xFFFFFFFF.toInt(), glassEdgeGlow = 0.25f)
        WidgetThemePreset.LIGHT -> current.copy(themePreset = preset.id, tintColor = 0xFFFFFFFF.toInt(), glassOpacity = 0.92f, textColor = 0xFF101826.toInt(), glassEdgeGlow = 0.20f)
        WidgetThemePreset.GLASS_LIGHT -> current.copy(themePreset = preset.id, tintColor = 0xFFFFFFFF.toInt(), glassOpacity = 0.34f, textColor = 0xFFFFFFFF.toInt(), glassEdgeGlow = 0.65f)
        WidgetThemePreset.GLASS_DARK -> current.copy(themePreset = preset.id, tintColor = 0xFF0B0E14.toInt(), glassOpacity = 0.49f, textColor = 0xFFFFFFFF.toInt(), glassEdgeGlow = 0.55f)
    }

    fun resolveWidgetIsArabic(c: Context, st: HomeWidgetStyle): Boolean = when (st.widgetLang) {
        "ar" -> true
        "en" -> false
        else -> isArabic(c)
    }

    fun resolveWidgetUse24h(c: Context, st: HomeWidgetStyle): Boolean = when (st.timeFormat) {
        "24" -> true
        "12" -> false
        else -> isUse24h(c)
    }

    fun resolveWidgetDisplayName(c: Context, kind: HomeWidgetKind, st: HomeWidgetStyle): String {
        val custom = st.customWidgetName.trim()
        if (custom.isNotEmpty()) return custom
        return if (resolveWidgetIsArabic(c, st)) kind.titleAr else kind.titleEn
    }

    fun formatWidgetTime(date: Date, use24h: Boolean, arabicDigits: Boolean): String {
        val raw = SimpleDateFormat(if (use24h) "HH:mm" else "hh:mm", Locale.ENGLISH).format(date)
        return if (arabicDigits) toArabicDigits(raw) else raw
    }

    fun formatWidgetPeriod(date: Date, use24h: Boolean, isAr: Boolean, arabicDigits: Boolean): String {
        if (use24h) return if (arabicDigits) toArabicDigits("24H") else "24H"
        val cal = Calendar.getInstance().apply { time = date }
        val isAm = cal.get(Calendar.AM_PM) == Calendar.AM
        return if (isAr) (if (isAm) "صباحاً" else "مساءً") else (if (isAm) "AM" else "PM")
    }

    fun formatWidgetDate(date: Date, isAr: Boolean, arabicDigits: Boolean): String {
        val raw = if (isAr) {
            val cal = Calendar.getInstance().apply { time = date }
            "${AR_DAYS.getOrElse(cal.get(Calendar.DAY_OF_WEEK) - 1) { "" }}، ${cal.get(Calendar.DAY_OF_MONTH)} ${AR_MONTHS.getOrElse(cal.get(Calendar.MONTH)) { "" }}"
        } else {
            SimpleDateFormat("EEE, MMM d", Locale.ENGLISH).format(date)
        }
        return if (arabicDigits) toArabicDigits(raw) else raw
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
