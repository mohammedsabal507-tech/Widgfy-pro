package com.widgfy.pro.ui

import android.content.Context
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.widgfy.pro.core.*
import com.widgfy.pro.home.HomeWidgetUpdater
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WidgetEditorSheet(
    kind: HomeWidgetKind,
    p: GlassPalette,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    var style by remember(kind) { mutableStateOf(WidgfyPrefs.getHomeStyle(context, kind)) }
    var tiltAngle by remember { mutableFloatStateOf(35f) }

    DisposableEffect(style.motionGlassEdge) {
        if (!style.motionGlassEdge) {
            tiltAngle = 35f
            onDispose { }
        } else {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            val sensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val listener = object : SensorEventListener {
                override fun onSensorChanged(ev: SensorEvent) {
                    val deg = Math.toDegrees(atan2(ev.values[1].toDouble(), ev.values[0].toDouble())).toFloat()
                    tiltAngle = tiltAngle * 0.80f + deg * 0.20f
                }
                override fun onAccuracyChanged(s: Sensor?, a: Int) {}
            }
            if (sensor != null) sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            onDispose { sm.unregisterListener(listener) }
        }
    }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "custom.ttf"
        val dest = WidgfyPrefs.customFontFile(context); val tmp = File(context.filesDir, "tmp_hw_font.ttf")
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { i -> FileOutputStream(tmp).use { o -> i.copyTo(o) } } ?: error("err")
            Typeface.createFromFile(tmp)
            if (dest.exists()) dest.delete(); if (!tmp.renameTo(dest)) { tmp.copyTo(dest, true); tmp.delete() }
            WidgfyPrefs.setCustomFontName(context, name)
            style = style.copy(fontChoice = "custom")
            Toast.makeText(context, "تم تطبيق الخط: $name", Toast.LENGTH_SHORT).show()
        }.onFailure { if (tmp.exists()) tmp.delete(); Toast.makeText(context, "ملف الخط غير صالح", Toast.LENGTH_LONG).show() }
    }

    val sheetBg = if (p.isDark) Color(0xF5111824) else Color(0xF8F5F8FD)
    val sheetBorder = if (p.isDark) Color(0x36FFFFFF) else Color(0x28121826)
    val sizeRange = when (kind) {
        HomeWidgetKind.CLOCK -> 26f..56f
        HomeWidgetKind.ROLLER -> 20f..40f
        HomeWidgetKind.PILL -> 12f..26f
        HomeWidgetKind.MINI -> 10f..22f
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x8A000000))
            .clickable(remember { MutableInteractionSource() }, null) { onDismiss() },
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(sheetBg)
                .border(1.dp, sheetBorder, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(remember { MutableInteractionSource() }, null) {}
                .navigationBarsPadding()
        ) {
            // Drag Handle
            Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), Alignment.Center) {
                Box(Modifier.width(42.dp).height(4.dp).clip(CircleShape).background(p.textMuted.copy(alpha = 0.55f)))
            }

            // Header: Cancel | Edit [Widget] | Save
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
                Arrangement.SpaceBetween,
                Alignment.CenterVertically
            ) {
                Text(
                    if (isArabic) "إلغاء" else "Cancel",
                    color = p.textSub, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onDismiss() }.padding(horizontal = 8.dp, vertical = 6.dp)
                )
                Text(
                    if (isArabic) "تعديل ${kind.titleAr}" else "Edit ${kind.titleEn}",
                    color = p.textMain, fontSize = 17.sp, fontWeight = FontWeight.Bold
                )
                Button(
                    onClick = {
                        WidgfyPrefs.saveHomeStyle(context, kind, style)
                        HomeWidgetUpdater.updateAll(context)
                        Toast.makeText(context, if (isArabic) "تم الحفظ وتحديث الويدجت" else "Saved & updated", Toast.LENGTH_SHORT).show()
                        onSaved()
                    },
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = GLASS_PRIMARY)
                ) {
                    Text(if (isArabic) "حفظ" else "Save", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Scrollable Editor Body
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                EditorLivePreviewStage(kind, style, tiltAngle, isArabic)

                Spacer(Modifier.height(14.dp))

                // Copy Settings | Paste Settings
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier
                            .weight(1f).height(44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(p.chipBg)
                            .border(0.9.dp, p.chipBorder, RoundedCornerShape(16.dp))
                            .clickable {
                                WidgfyPrefs.copyStyleToClipboard(context, style)
                                Toast.makeText(context, if (isArabic) "تم نسخ الإعدادات" else "Settings copied", Toast.LENGTH_SHORT).show()
                            },
                        Alignment.Center
                    ) {
                        Text(if (isArabic) "نسخ الإعدادات" else "Copy Settings", color = p.textMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        Modifier
                            .weight(1f).height(44.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(GLASS_PRIMARY.copy(alpha = if (p.isDark) 0.18f else 0.12f))
                            .border(0.9.dp, GLASS_PRIMARY.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                            .clickable {
                                val pasted = WidgfyPrefs.pasteStyleFromClipboard(context, style)
                                if (pasted != null) {
                                    style = pasted
                                    Toast.makeText(context, if (isArabic) "تم لصق الإعدادات" else "Settings pasted", Toast.LENGTH_SHORT).show()
                                } else {
                                    Toast.makeText(context, if (isArabic) "انسخ إعدادات ويدجت أولاً" else "Copy a widget first", Toast.LENGTH_SHORT).show()
                                }
                            },
                        Alignment.Center
                    ) {
                        Text(if (isArabic) "لصق الإعدادات" else "Paste Settings", color = if (p.isDark) GLASS_SECONDARY else GLASS_PRIMARY, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Theme Preset (Dark | Light | Glass Light | Glass Dark)
                Text(if (isArabic) "ثيم جاهز" else "Theme Preset", color = p.textMain, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetThemePreset.values().forEach { preset ->
                        val active = style.themePreset == preset.id
                        Box(
                            Modifier
                                .weight(1f).height(42.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(if (active) GLASS_PRIMARY else p.chipBg)
                                .border(0.9.dp, if (active) GLASS_PRIMARY else p.chipBorder, RoundedCornerShape(15.dp))
                                .clickable { style = WidgfyPrefs.applyThemePreset(style, preset) },
                            Alignment.Center
                        ) {
                            Text(if (isArabic) preset.labelAr else preset.labelEn, color = if (active) Color.White else p.textSub, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Motion Glass Edge Card
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(GLASS_PRIMARY.copy(alpha = if (style.motionGlassEdge) 0.16f else 0.06f))
                        .border(1.dp, if (style.motionGlassEdge) GLASS_PRIMARY.copy(alpha = 0.65f) else p.chipBorder, RoundedCornerShape(18.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (isArabic) "حافة زجاجية متحركة" else "Motion Glass Edge", color = p.textMain, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(if (isArabic) "تتفاعل ديناميكياً عند إمالة الهاتف" else "Reacts dynamically as you tilt phone", color = p.textSub, fontSize = 11.5.sp)
                        }
                        Switch(checked = style.motionGlassEdge, onCheckedChange = { style = style.copy(motionGlassEdge = it) })
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Glass Edge Glow with - / + stepper
                GlassStepperSlider(
                    p = p,
                    label = if (isArabic) "توهّج الحافة الزجاجية" else "Glass Edge Glow",
                    valueText = "${(style.glassEdgeGlow * 100).toInt()}%",
                    value = style.glassEdgeGlow,
                    range = 0f..1f,
                    step = 0.05f
                ) { style = style.copy(glassEdgeGlow = it) }

                // Background Color Swatches
                Spacer(Modifier.height(8.dp))
                Text(if (isArabic) "لون الخلفية" else "Background Color", color = p.textMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WidgfyPrefs.BG_SWATCHES.forEach { c ->
                        val sel = style.tintColor == c
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(if (sel) 2.8.dp else 1.2.dp, if (sel) GLASS_SECONDARY else p.chipBorder, CircleShape)
                                .clickable { style = style.copy(tintColor = c) }
                        )
                    }
                }

                // Opacity with - / + stepper
                Spacer(Modifier.height(10.dp))
                GlassStepperSlider(
                    p = p,
                    label = if (isArabic) "الشفافية" else "Opacity",
                    valueText = "${(style.glassOpacity * 100).toInt()}%",
                    value = style.glassOpacity,
                    range = 0f..1f,
                    step = 0.05f
                ) { style = style.copy(glassOpacity = it) }

                // Text Color Swatches
                Spacer(Modifier.height(8.dp))
                Text(if (isArabic) "لون النص" else "Text Color", color = p.textMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WidgfyPrefs.TEXT_SWATCHES.forEach { c ->
                        val sel = style.textColor == c
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(if (sel) 2.6.dp else 1.2.dp, if (sel) GLASS_SECONDARY else p.chipBorder, CircleShape)
                                .clickable { style = style.copy(textColor = c) }
                        )
                    }
                }

                // Text Size & Corner Radius with - / + steppers
                Spacer(Modifier.height(10.dp))
                GlassStepperSlider(
                    p = p,
                    label = if (isArabic) "حجم النص" else "Text Size",
                    valueText = "${style.textSizeSp.toInt()} sp",
                    value = style.textSizeSp,
                    range = sizeRange,
                    step = 1f
                ) { style = style.copy(textSizeSp = it) }

                GlassStepperSlider(
                    p = p,
                    label = if (isArabic) "استدارة الحواف" else "Corner Radius",
                    valueText = "${style.cornerRadiusDp.toInt()} dp",
                    value = style.cornerRadiusDp,
                    range = 4f..38f,
                    step = 2f
                ) { style = style.copy(cornerRadiusDp = it) }

                // Font Selector + Import .ttf/.otf
                Spacer(Modifier.height(10.dp))
                Text(if (isArabic) "الخط" else "Font", color = p.textMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgfyPrefs.FONT_OPTIONS.forEach { (id, lbl) ->
                        val sel = style.fontChoice == id
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (sel) GLASS_PRIMARY else p.chipBg)
                                .border(0.85.dp, if (sel) GLASS_PRIMARY else p.chipBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    if (id == "custom" && !WidgfyPrefs.customFontFile(context).exists()) fontPicker.launch(arrayOf("*/*"))
                                    else style = style.copy(fontChoice = id)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) { Text(lbl, color = if (sel) Color.White else p.textMain, fontSize = 12.sp) }
                    }
                }

                // Tap Action
                Spacer(Modifier.height(14.dp))
                Text(if (isArabic) "إجراء عند النقر على الويدجت" else "Tap Action", color = p.textMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetTapAction.values().forEach { act ->
                        val sel = style.tapAction == act.id
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (sel) GLASS_PRIMARY else p.chipBg)
                                .border(0.85.dp, if (sel) GLASS_PRIMARY else p.chipBorder, RoundedCornerShape(14.dp))
                                .clickable { style = style.copy(tapAction = act.id) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) { Text(if (isArabic) act.labelAr else act.labelEn, color = if (sel) Color.White else p.textMain, fontSize = 12.sp) }
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
        }
    }
}

@Composable
private fun EditorLivePreviewStage(kind: HomeWidgetKind, style: HomeWidgetStyle, tiltAngle: Float, isArabic: Boolean) {
    val context = LocalContext.current
    val use24 = remember { WidgfyPrefs.isUse24h(context) }
    val fmt = remember(use24) { SimpleDateFormat(if (use24) "HH:mm" else "hh:mm", Locale.ENGLISH) }
    val cal = remember { Calendar.getInstance() }
    val curStr = remember(use24) { fmt.format(cal.time) }
    val prevStr = remember(use24) { fmt.format((cal.clone() as Calendar).apply { add(Calendar.MINUTE, -1) }.time) }
    val nextStr = remember(use24) { fmt.format((cal.clone() as Calendar).apply { add(Calendar.MINUTE, 1) }.time) }
    val dateStr = remember { SimpleDateFormat("EEE, MMM d", Locale.ENGLISH).format(cal.time) }

    val stageShape = RoundedCornerShape(24.dp)
    val widgetShape = RoundedCornerShape(style.cornerRadiusDp.coerceAtMost(32f).dp)
    val bgC = Color(style.tintColor).copy(alpha = style.glassOpacity)
    val tc = Color(style.textColor)
    val wDp = when (kind) { HomeWidgetKind.CLOCK -> 210.dp; HomeWidgetKind.ROLLER -> 148.dp; HomeWidgetKind.PILL -> 188.dp; HomeWidgetKind.MINI -> 108.dp }
    val hDp = when (kind) { HomeWidgetKind.CLOCK -> 124.dp; HomeWidgetKind.ROLLER -> 148.dp; HomeWidgetKind.PILL -> 68.dp; HomeWidgetKind.MINI -> 108.dp }

    Box(
        Modifier
            .fillMaxWidth()
            .height(198.dp)
            .clip(stageShape)
            .background(Brush.verticalGradient(listOf(Color(0xFF6A94B5), Color(0xFF3E6A6B), Color(0xFF1F3B36))))
            .border(0.8.dp, Color(0x38FFFFFF), stageShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(wDp, hDp)
                .clip(widgetShape)
                .background(bgC),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val glow = style.glassEdgeGlow
                if (glow > 0.01f) {
                    val rad = Math.toRadians(tiltAngle.toDouble())
                    val cx = size.width / 2f; val cy = size.height / 2f
                    val dx = (cos(rad) * size.width * 0.55f).toFloat()
                    val dy = (sin(rad) * size.height * 0.55f).toFloat()
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = glow), Color.White.copy(alpha = glow * 0.14f), Color.White.copy(alpha = glow * 0.55f)),
                            start = Offset(cx - dx, cy - dy),
                            end = Offset(cx + dx, cy + dy)
                        ),
                        cornerRadius = CornerRadius(style.cornerRadiusDp.coerceAtMost(32f).dp.toPx()),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
            }

            when (kind) {
                HomeWidgetKind.ROLLER -> {
                    Column(Modifier.fillMaxSize().padding(vertical = 10.dp, horizontal = 8.dp), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
                        Text("Time", color = tc.copy(alpha = 0.72f), fontSize = 10.sp)
                        Text(prevStr, color = tc.copy(alpha = 0.45f), fontSize = (style.textSizeSp * 0.62f).coerceIn(13f, 22f).sp)
                        Text(curStr, color = tc, fontSize = (style.textSizeSp * 0.90f).coerceIn(18f, 32f).sp, fontWeight = FontWeight.Bold)
                        Text(nextStr, color = tc.copy(alpha = 0.45f), fontSize = (style.textSizeSp * 0.62f).coerceIn(13f, 22f).sp)
                        Box(Modifier.clip(CircleShape).background(tc.copy(alpha = 0.16f)).border(0.7.dp, tc.copy(alpha = 0.35f), CircleShape).padding(horizontal = 10.dp, vertical = 2.dp)) {
                            Text(dateStr, color = tc.copy(alpha = 0.9f), fontSize = 9.sp)
                        }
                    }
                }
                HomeWidgetKind.CLOCK -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(dateStr, color = tc.copy(alpha = 0.8f), fontSize = 11.sp)
                        Text(curStr, color = tc, fontSize = (style.textSizeSp * 0.78f).coerceIn(20f, 40f).sp, fontWeight = FontWeight.Bold)
                        Text(if (use24) "24H" else SimpleDateFormat("a", Locale.ENGLISH).format(cal.time), color = GLASS_SECONDARY, fontSize = 10.5.sp)
                    }
                }
                else -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(curStr, color = tc, fontSize = (style.textSizeSp * 0.95f).coerceIn(13f, 24f).sp, fontWeight = FontWeight.Bold)
                        Text(dateStr, color = tc.copy(alpha = 0.8f), fontSize = 10.sp)
                    }
                }
            }
        }

        if (style.motionGlassEdge) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
                    .clip(CircleShape)
                    .background(Color(0x66000000))
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(if (isArabic) "ميّل الموبايل لتجربة الحافة الزجاجية" else "Tilt phone to test glass rim", color = Color(0xE8FFFFFF), fontSize = 10.5.sp)
            }
        }
    }
}
