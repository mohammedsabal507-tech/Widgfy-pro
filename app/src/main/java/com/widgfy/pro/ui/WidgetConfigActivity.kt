package com.widgfy.pro.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.widgfy.pro.core.HomeWidgetKind
import com.widgfy.pro.core.WidgfyPrefs
import com.widgfy.pro.home.HomeWidgetUpdater
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WidgetConfigActivity : ComponentActivity() {
    companion object { const val EXTRA_WIDGET_KIND = "extra_widget_kind" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = AndroidColor.TRANSPARENT; window.navigationBarColor = AndroidColor.TRANSPARENT

        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val kind = resolveKind(appWidgetId, intent.getStringExtra(EXTRA_WIDGET_KIND))
        val isDark = WidgfyPrefs.isDark(this); val isArabic = WidgfyPrefs.isArabic(this)
        WindowInsetsControllerCompat(window, window.decorView).apply { isAppearanceLightStatusBars = !isDark; isAppearanceLightNavigationBars = !isDark }

        setContent {
            val p = remember(isDark) { buildGlassPalette(isDark) }
            var style by remember { mutableStateOf(WidgfyPrefs.getHomeStyle(this, kind)) }
            val sizeRange = when (kind) { HomeWidgetKind.CLOCK -> 26f..56f; HomeWidgetKind.ROLLER -> 24f..52f; HomeWidgetKind.PILL -> 12f..26f; HomeWidgetKind.MINI -> 10f..22f }
            val now = remember { Date() }
            val use24 = remember { WidgfyPrefs.isUse24h(this@WidgetConfigActivity) }
            val tStr = remember(use24) { SimpleDateFormat(if (use24) "HH:mm" else "hh:mm", Locale.ENGLISH).format(now) }
            val dStr = remember { SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(now) }

            MaterialTheme(colorScheme = if (isDark) darkColorScheme(primary = GLASS_PRIMARY, secondary = GLASS_SECONDARY) else lightColorScheme(primary = GLASS_PRIMARY, secondary = GLASS_SECONDARY)) {
                CompositionLocalProvider(LocalLayoutDirection provides if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                    GlassBackground(p) {
                        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (isArabic) "إعدادات من الخارج" else "Widget Settings", color = p.textMain, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(4.dp))
                                    Text(if (isArabic) kind.titleAr else kind.titleEn, color = if (p.isDark) GLASS_SECONDARY else GLASS_PRIMARY, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                                val tintC = Color(style.tintColor); val textC = Color(style.textColor)
                                val previewShape = RoundedCornerShape(style.cornerRadiusDp.coerceAtMost(28f).dp)
                                Box(Modifier.width(156.dp).height(92.dp).clip(previewShape).background(tintC.copy(alpha = style.glassOpacity)).border(1.2.dp, Color.White.copy(alpha = style.borderOpacity), previewShape).padding(8.dp), Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        if (kind == HomeWidgetKind.CLOCK) Text(dStr, color = textC.copy(alpha = 0.8f), fontSize = 10.sp)
                                        Text(tStr, color = textC, fontSize = (style.textSizeSp * 0.65f).coerceIn(13f, 32f).sp, fontWeight = FontWeight.Bold)
                                        if (kind == HomeWidgetKind.PILL || kind == HomeWidgetKind.MINI) Text(dStr, color = textC.copy(alpha = 0.8f), fontSize = 9.5.sp)
                                    }
                                }
                            }
                            GlassCard(p, Modifier.weight(1f).fillMaxWidth(), radius = 26) {
                                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                                    GlassStepperSlider(p, if (isArabic) "حجم النص" else "Text Size", "${style.textSizeSp.toInt()} sp", style.textSizeSp, sizeRange, 1f) { style = style.copy(textSizeSp = it) }
                                    GlassStepperSlider(p, if (isArabic) "شفافية الزجاج" else "Glass Opacity", "${(style.glassOpacity * 100).toInt()}%", style.glassOpacity, 0.05f..0.90f, 0.05f) { style = style.copy(glassOpacity = it) }
                                    GlassStepperSlider(p, if (isArabic) "استدارة الحواف" else "Corner Radius", "${style.cornerRadiusDp.toInt()} dp", style.cornerRadiusDp, 4f..38f, 2f) { style = style.copy(cornerRadiusDp = it) }
                                    GlassStepperSlider(p, if (isArabic) "وضوح الإطار الزجاجي" else "Glass Border", "${(style.borderOpacity * 100).toInt()}%", style.borderOpacity, 0f..0.95f, 0.05f) { style = style.copy(borderOpacity = it) }

                                    Spacer(Modifier.height(8.dp))
                                    Text(if (isArabic) "لون الزجاج" else "Glass Tint", color = p.textMain, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        listOf(0xFF1A2636.toInt(), 0xFF0F172A.toInt(), 0xFF1E3A5F.toInt(), 0xFF2D1B4E.toInt(), 0xFFFFFFFF.toInt()).forEach { c ->
                                            val sel = style.tintColor == c
                                            Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c)).border(if (sel) 2.5.dp else 1.dp, if (sel) GLASS_PRIMARY else p.chipBorder, CircleShape).clickable { style = style.copy(tintColor = c) })
                                        }
                                    }
                                    Spacer(Modifier.height(14.dp))
                                    Text(if (isArabic) "لون النص" else "Text Color", color = p.textMain, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        listOf(0xFFFFFFFF.toInt(), 0xFF121826.toInt(), 0xFF9ED4FF.toInt(), 0xFFF5D89B.toInt(), 0xFFD8E0EC.toInt()).forEach { c ->
                                            val sel = style.textColor == c
                                            Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c)).border(if (sel) 2.5.dp else 1.dp, if (sel) GLASS_PRIMARY else p.chipBorder, CircleShape).clickable { style = style.copy(textColor = c) })
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    WidgfyPrefs.saveHomeStyle(this@WidgetConfigActivity, kind, style)
                                    HomeWidgetUpdater.updateAll(this@WidgetConfigActivity)
                                    if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                                    Toast.makeText(this@WidgetConfigActivity, if (isArabic) "تم الحفظ وتحديث الويدجت" else "Saved & updated", Toast.LENGTH_SHORT).show()
                                    finish()
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(24.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = GLASS_PRIMARY)
                            ) { Text(if (isArabic) "حفظ وتطبيق" else "Save & Apply", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }

    private fun resolveKind(appWidgetId: Int, extraId: String?): HomeWidgetKind {
        if (extraId != null) HomeWidgetKind.values().firstOrNull { it.id == extraId }?.let { return it }
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val cn = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className ?: ""
            return when { cn.contains("TimeRoll") -> HomeWidgetKind.ROLLER; cn.contains("GlassPill") -> HomeWidgetKind.PILL; cn.contains("MiniGlass") -> HomeWidgetKind.MINI; else -> HomeWidgetKind.CLOCK }
        }
        return HomeWidgetKind.CLOCK
    }
}
