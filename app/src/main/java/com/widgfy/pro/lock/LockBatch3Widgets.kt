package com.widgfy.pro.lock

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.RemoteViews
import com.widgfy.pro.R
import com.widgfy.pro.core.LockShortcutKind
import com.widgfy.pro.core.WidgfyPrefs
import com.widgfy.pro.ui.MainActivity

class LockShortcutActivity : Activity() {
    companion object { const val EXTRA_SLOT = "extra_shortcut_slot" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val slot = intent.getIntExtra(EXTRA_SLOT, 1)
        val kind = WidgfyPrefs.getLockShortcut(this, slot)
        launchShortcut(kind)
        finish()
    }

    private fun tryPackages(pkgs: List<String>, fallbackUrl: String? = null) {
        for (pkg in pkgs) {
            val li = packageManager.getLaunchIntentForPackage(pkg)
            if (li != null) {
                li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { startActivity(li); return }
            }
        }
        if (fallbackUrl != null) {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    private fun launchShortcut(kind: LockShortcutKind) {
        when (kind) {
            LockShortcutKind.GEMINI -> tryPackages(listOf("com.google.android.apps.bard", "com.google.android.apps.googleassistant"), "https://gemini.google.com")
            LockShortcutKind.LENS -> tryPackages(listOf("com.google.ar.lens", "com.google.android.googlequicksearchbox"), "https://lens.google.com")
            LockShortcutKind.GOOGLE -> tryPackages(listOf("com.google.android.googlequicksearchbox"), "https://www.google.com")
            LockShortcutKind.CHROME -> tryPackages(listOf("com.android.chrome", "com.sec.android.app.sbrowser"), "https://www.google.com")
            LockShortcutKind.MAPS -> tryPackages(listOf("com.google.android.apps.maps"), "https://maps.google.com")
            LockShortcutKind.MUSIC -> tryPackages(listOf("com.google.android.apps.youtube.music", "com.spotify.music", "com.sec.android.app.music"), "https://music.youtube.com")
            LockShortcutKind.INSTAGRAM -> tryPackages(listOf("com.instagram.android"), "https://www.instagram.com")
            LockShortcutKind.TIKTOK -> tryPackages(listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"), "https://www.tiktok.com")
            LockShortcutKind.CAMERA -> runCatching { startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            LockShortcutKind.SETTINGS -> runCatching { startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}

object LockBatch3Renderer {
    fun renderShortcut(c: Context, kind: LockShortcutKind): Bitmap {
        val d = c.resources.displayMetrics.density.coerceIn(2.5f, 3.25f)
        val s = (52f * d).toInt()
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val col = if (WidgfyPrefs.isLockFollowClockColor(c)) Color.WHITE else WidgfyPrefs.getLockTextColor(c)
        val cx = s / 2f; val cy = s / 2f; val r = s * 0.44f

        cv.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 1.6f * d
            color = Color.argb(120, Color.red(col), Color.green(col), Color.blue(col))
        })

        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col; style = Paint.Style.FILL }
        val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col; style = Paint.Style.STROKE; strokeWidth = 2.1f * d; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

        when (kind) {
            LockShortcutKind.GEMINI -> {
                val p = Path().apply {
                    val o = 12.5f * d; val k = 3.2f * d
                    moveTo(cx, cy - o); quadTo(cx + k, cy - k, cx + o, cy)
                    quadTo(cx + k, cy + k, cx, cy + o); quadTo(cx - k, cy + k, cx - o, cy)
                    quadTo(cx - k, cy - k, cx, cy - o); close()
                }
                cv.drawPath(p, fillP)
            }
            LockShortcutKind.LENS -> {
                val b = 9.5f * d
                cv.drawRoundRect(cx - b, cy - b, cx + b, cy + b, 4.5f * d, 4.5f * d, strokeP)
                cv.drawCircle(cx, cy, 3.6f * d, fillP)
                cv.drawCircle(cx + 5.5f * d, cy + 5.5f * d, 1.8f * d, fillP)
            }
            LockShortcutKind.GOOGLE -> {
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.create("sans-serif", Typeface.BOLD); color = col; textAlign = Paint.Align.CENTER; textSize = 21f * d }
                val fm = tp.fontMetrics
                cv.drawText("G", cx, cy - (fm.ascent + fm.descent) / 2f, tp)
            }
            LockShortcutKind.CHROME -> {
                cv.drawCircle(cx, cy, 10.5f * d, strokeP)
                cv.drawCircle(cx, cy, 4.2f * d, fillP)
            }
            LockShortcutKind.MAPS -> {
                val p = Path().apply {
                    moveTo(cx, cy + 11f * d)
                    cubicTo(cx - 10f * d, cy + 2f * d, cx - 9f * d, cy - 10f * d, cx, cy - 10f * d)
                    cubicTo(cx + 9f * d, cy - 10f * d, cx + 10f * d, cy + 2f * d, cx, cy + 11f * d)
                    close()
                }
                cv.drawPath(p, strokeP)
                cv.drawCircle(cx, cy - 2.5f * d, 2.8f * d, fillP)
            }
            LockShortcutKind.MUSIC -> {
                cv.drawLine(cx - 3f * d, cy + 6f * d, cx - 3f * d, cy - 8f * d, strokeP)
                cv.drawLine(cx + 7f * d, cy + 4f * d, cx + 7f * d, cy - 10f * d, strokeP)
                cv.drawLine(cx - 3f * d, cy - 8f * d, cx + 7f * d, cy - 10f * d, strokeP)
                cv.drawCircle(cx - 5.5f * d, cy + 6.5f * d, 3.2f * d, fillP)
                cv.drawCircle(cx + 4.5f * d, cy + 4.5f * d, 3.2f * d, fillP)
            }
            LockShortcutKind.INSTAGRAM -> {
                val b = 9.5f * d
                cv.drawRoundRect(cx - b, cy - b, cx + b, cy + b, 5f * d, 5f * d, strokeP)
                cv.drawCircle(cx, cy, 4.2f * d, strokeP)
                cv.drawCircle(cx + 5.5f * d, cy - 5.5f * d, 1.3f * d, fillP)
            }
            LockShortcutKind.TIKTOK -> {
                cv.drawLine(cx + 2f * d, cy - 9f * d, cx + 2f * d, cy + 5f * d, strokeP)
                cv.drawArc(RectF(cx + 2f * d, cy - 12f * d, cx + 12f * d, cy - 2f * d), 90f, 90f, false, strokeP)
                cv.drawCircle(cx - 2.5f * d, cy + 5.5f * d, 4.2f * d, strokeP)
            }
            LockShortcutKind.CAMERA -> {
                cv.drawRoundRect(cx - 10.5f * d, cy - 7f * d, cx + 10.5f * d, cy + 8.5f * d, 3.5f * d, 3.5f * d, strokeP)
                cv.drawCircle(cx, cy + 1f * d, 3.8f * d, strokeP)
            }
            LockShortcutKind.SETTINGS -> {
                val g = 2.2f * d; val cell = 7.5f * d
                listOf(
                    RectF(cx - cell - g / 2f, cy - cell - g / 2f, cx - g / 2f, cy - g / 2f),
                    RectF(cx + g / 2f, cy - cell - g / 2f, cx + cell + g / 2f, cy - g / 2f),
                    RectF(cx - cell - g / 2f, cy + g / 2f, cx - g / 2f, cy + cell + g / 2f),
                    RectF(cx + g / 2f, cy + g / 2f, cx + cell + g / 2f, cy + cell + g / 2f)
                ).forEach { cv.drawRoundRect(it, 2f * d, 2f * d, fillP) }
            }
        }
        return bmp
    }
}

object LockBatch3Updater {
    fun refreshAll(c: Context) {
        val m = AppWidgetManager.getInstance(c)
        val i1 = m.getAppWidgetIds(ComponentName(c, QuickShortcut1LockWidgetProvider::class.java))
        if (i1.isNotEmpty()) QuickShortcut1LockWidgetProvider.update(c, m, i1)
        val i2 = m.getAppWidgetIds(ComponentName(c, QuickShortcut2LockWidgetProvider::class.java))
        if (i2.isNotEmpty()) QuickShortcut2LockWidgetProvider.update(c, m, i2)
    }

    internal fun pushShortcut(c: Context, m: AppWidgetManager, ids: IntArray, slot: Int) {
        val kind = WidgfyPrefs.getLockShortcut(c, slot)
        val bmp = LockBatch3Renderer.renderShortcut(c, kind)
        val pi = PendingIntent.getActivity(
            c, 8400 + slot,
            Intent(c, LockShortcutActivity::class.java).apply {
                putExtra(LockShortcutActivity.EXTRA_SLOT, slot)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        ids.forEach { id ->
            val v = RemoteViews(c.packageName, R.layout.widget_lock_slot_1x1)
            v.setImageViewBitmap(R.id.ls1_img, bmp)
            v.setOnClickPendingIntent(R.id.ls1_root, pi)
            m.updateAppWidget(id, v)
        }
    }
}

class QuickShortcut1LockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c, m, ids)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray) = LockBatch3Updater.pushShortcut(c, m, ids, 1) }
}

class QuickShortcut2LockWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c, m, ids)
    companion object { fun update(c: Context, m: AppWidgetManager, ids: IntArray) = LockBatch3Updater.pushShortcut(c, m, ids, 2) }
}
