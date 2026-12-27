package com.widgfy.pro.ui

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.widgfy.pro.core.HomeWidgetKind
import com.widgfy.pro.core.WidgfyPrefs

class WidgetConfigActivity : ComponentActivity() {
    companion object { const val EXTRA_WIDGET_KIND = "extra_widget_kind" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = AndroidColor.TRANSPARENT
        window.navigationBarColor = AndroidColor.TRANSPARENT

        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val kind = resolveKind(appWidgetId, intent.getStringExtra(EXTRA_WIDGET_KIND))
        val isDark = WidgfyPrefs.isDark(this)
        val isArabic = WidgfyPrefs.isArabic(this)

        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }

        setContent {
            val p = remember(isDark) { buildGlassPalette(isDark) }
            MaterialTheme(colorScheme = if (isDark) darkColorScheme(primary = GLASS_PRIMARY, secondary = GLASS_SECONDARY) else lightColorScheme(primary = GLASS_PRIMARY, secondary = GLASS_SECONDARY)) {
                CompositionLocalProvider(LocalLayoutDirection provides if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                    WidgetEditorSheet(
                        kind = kind,
                        p = p,
                        isArabic = isArabic,
                        onDismiss = { finish() },
                        onSaved = {
                            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                                setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
                            }
                            finish()
                        }
                    )
                }
            }
        }
    }

    private fun resolveKind(appWidgetId: Int, extraId: String?): HomeWidgetKind {
        if (extraId != null) HomeWidgetKind.values().firstOrNull { it.id == extraId }?.let { return it }
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            val cn = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className ?: ""
            return when {
                cn.contains("TimeRoll") -> HomeWidgetKind.ROLLER
                cn.contains("GlassPill") -> HomeWidgetKind.PILL
                cn.contains("MiniGlass") -> HomeWidgetKind.MINI
                else -> HomeWidgetKind.CLOCK
            }
        }
        return HomeWidgetKind.CLOCK
    }
}
