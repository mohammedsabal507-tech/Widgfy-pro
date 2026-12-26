package com.widgfy.pro.core

import android.content.Context
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.*

object PrayerCalculator {
    data class Times(val fajr: Int, val sunrise: Int, val dhuhr: Int, val asr: Int, val maghrib: Int, val isha: Int)
    private val HIJRI_MONTHS_AR = arrayOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")

    fun calculate(lat: Double, lon: Double, date: LocalDate = LocalDate.now(), method: Int = 0, hanafiAsr: Boolean = false): Times {
        val jd = date.toEpochDay() + 2440587.5; val d = jd - 2451545.0
        val g = norm(357.529 + 0.98560028 * d).toRad(); val q = norm(280.459 + 0.98564736 * d)
        val l = norm(q + 1.915 * sin(g) + 0.020 * sin(2.0 * g)).toRad(); val e = (23.439 - 0.00000036 * d).toRad()
        val ra = atan2(cos(e) * sin(l), cos(l)).toDeg() / 15.0
        var eqt = q / 15.0 - ra; eqt -= 24.0 * floor((eqt + 12.0) / 24.0)
        val decl = asin((sin(e) * sin(l)).coerceIn(-1.0, 1.0)).toDeg()
        val tz = ZoneId.systemDefault().rules.getOffset(Instant.now()).totalSeconds / 3600.0
        val noon = 12.0 + tz - lon / 15.0 - eqt
        val fajrA: Double; val ishaA: Double; val ishaOff: Double?
        when (method) {
            1 -> { fajrA = 18.5; ishaA = 0.0; ishaOff = 90.0 }
            2 -> { fajrA = 18.0; ishaA = 17.0; ishaOff = null }
            3 -> { fajrA = 15.0; ishaA = 15.0; ishaOff = null }
            else -> { fajrA = 19.5; ishaA = 17.5; ishaOff = null }
        }
        val shadow = if (hanafiAsr) 2.0 else 1.0
        val fajr = noon - sunOff(fajrA, lat, decl); val sunrise = noon - sunOff(0.833, lat, decl)
        val asrAlt = atan(1.0 / (shadow + tan(abs(lat - decl).toRad()))).toDeg()
        val asr = noon + sunOff(-asrAlt, lat, decl); val maghrib = noon + sunOff(0.833, lat, decl)
        val isha = if (ishaOff != null) maghrib + ishaOff / 60.0 else noon + sunOff(ishaA, lat, decl)
        fun toMin(h: Double) = (h * 60.0).roundToInt().mod(1440)
        return Times(toMin(fajr), toMin(sunrise), toMin(noon), toMin(asr), toMin(maghrib), toMin(isha))
    }

    private fun sunOff(dep: Double, lat: Double, decl: Double): Double {
        val num = -sin(dep.toRad()) - sin(lat.toRad()) * sin(decl.toRad())
        val den = cos(lat.toRad()) * cos(decl.toRad())
        if (abs(den) < 1e-6) return 0.0
        return acos((num / den).coerceIn(-1.0, 1.0)).toDeg() / 15.0
    }

    fun format(minute: Int, use24h: Boolean, arabicDigits: Boolean): String {
        val m = minute.mod(1440); val h24 = m / 60; val min = m % 60
        val h = if (use24h) h24 else when { h24 == 0 -> 12; h24 > 12 -> h24 - 12; else -> h24 }
        val raw = String.format(Locale.ENGLISH, "%02d:%02d", h, min)
        return if (arabicDigits) WidgfyPrefs.toArabicDigits(raw) else raw
    }

    fun formatHijriToday(context: Context, date: LocalDate = LocalDate.now()): String {
        val hijri = HijrahDate.from(date).plus(WidgfyPrefs.getHijriOffset(context).toLong(), ChronoUnit.DAYS)
        val day = hijri.get(ChronoField.DAY_OF_MONTH)
        val mIdx = (hijri.get(ChronoField.MONTH_OF_YEAR) - 1).coerceIn(0, 11)
        val year = hijri.get(ChronoField.YEAR_OF_ERA)
        val wd = when (date.dayOfWeek) {
            DayOfWeek.SATURDAY -> "السبت"; DayOfWeek.SUNDAY -> "الأحد"; DayOfWeek.MONDAY -> "الاثنين"
            DayOfWeek.TUESDAY -> "الثلاثاء"; DayOfWeek.WEDNESDAY -> "الأربعاء"; DayOfWeek.THURSDAY -> "الخميس"
            DayOfWeek.FRIDAY -> "الجمعة"
        }
        val raw = "$wd، $day ${HIJRI_MONTHS_AR[mIdx]} $year هـ"
        return if (WidgfyPrefs.isArabicDigits(context)) WidgfyPrefs.toArabicDigits(raw) else raw
    }

    private fun norm(a: Double): Double { val m = a % 360.0; return if (m < 0.0) m + 360.0 else m }
    private fun Double.toRad() = this * PI / 180.0
    private fun Double.toDeg() = this * 180.0 / PI
}
