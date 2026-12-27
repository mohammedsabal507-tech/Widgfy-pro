package com.widgfy.pro.ui

import android.content.Context
import android.graphics.Color as AndroidColor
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
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.widgfy.pro.core.*
import com.widgfy.pro.home.HomeWidgetUpdater
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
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
    val wallpaperColors = remember { WidgfyPrefs.extractWallpaperColors(context) }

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
        HomeWidgetKind.CLOCK -> 22f..48f
        HomeWidgetKind.ROLLER -> 18f..38f
        HomeWidgetKind.PILL -> 18f..38f
        HomeWidgetKind.MINI -> 20f..40f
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
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(sheetBg)
                .border(1.dp, sheetBorder, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(remember { MutableInteractionSource() }, null) {}
                .navigationBarsPadding()
        ) {
            Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp), Alignment.Center) {
                Box(Modifier.width(42.dp).height(4.dp).clip(CircleShape).background(p.textMuted.copy(alpha = 0.55f)))
            }

            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(
                    if (isArabic) "إلغاء" else "Cancel",
                    color = p.textSub, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onDismiss() }.padding(horizontal = 8.dp, vertical = 6.dp)
                )
                Text(if (isArabic) "تعديل ${kind.titleAr}" else "Edit ${kind.titleEn}", color = p.textMain, fontSize = 17.sp, fontWeight = FontWeight.Bold)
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
                ) { Text(if (isArabic) "حفظ" else "Save", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            }

            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 10.dp)) {
                EditorLivePreviewStage(kind, style, tiltAngle, isArabic)

                Spacer(Modifier.height(14.dp))

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(16.dp)).background(p.chipBg).border(0.9.dp, p.chipBorder, RoundedCornerShape(16.dp))
                            .clickable { WidgfyPrefs.copyStyleToClipboard(context, style); Toast.makeText(context, if (isArabic) "تم نسخ الإعدادات" else "Copied", Toast.LENGTH_SHORT).show() },
                        Alignment.Center
                    ) { Text(if (isArabic) "نسخ الإعدادات" else "Copy Settings", color = p.textMain, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }

                    Box(
                        Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(16.dp)).background(GLASS_PRIMARY.copy(alpha = if (p.isDark) 0.18f else 0.12f)).border(0.9.dp, GLASS_PRIMARY.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                            .clickable {
                                val pasted = WidgfyPrefs.pasteStyleFromClipboard(context, style)
                                if (pasted != null) { style = pasted; Toast.makeText(context, if (isArabic) "تم لصق الإعدادات" else "Pasted", Toast.LENGTH_SHORT).show() }
                                else Toast.makeText(context, if (isArabic) "انسخ إعدادات ويدجت أولاً" else "Copy first", Toast.LENGTH_SHORT).show()
                            },
                        Alignment.Center
                    ) { Text(if (isArabic) "لصق الإعدادات" else "Paste Settings", color = if (p.isDark) GLASS_SECONDARY else GLASS_PRIMARY, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                }

                Spacer(Modifier.height(18.dp))

                Text(if (isArabic) "ثيم جاهز" else "Theme Preset", color = p.textMain, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetThemePreset.values().forEach { preset ->
                        val active = style.themePreset == preset.id
                        Box(
                            Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(15.dp)).background(if (active) GLASS_PRIMARY else p.chipBg).border(0.9.dp, if (active) GLASS_PRIMARY else p.chipBorder, RoundedCornerShape(15.dp))
                                .clickable { style = WidgfyPrefs.applyThemePreset(style, preset) },
                            Alignment.Center
                        ) { Text(if (isArabic) preset.labelAr else preset.labelEn, color = if (active) Color.White else p.textSub, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(GLASS_PRIMARY.copy(alpha = if (style.motionGlassEdge) 0.16f else 0.06f))
                        .border(1.dp, if (style.motionGlassEdge) GLASS_PRIMARY.copy(alpha = 0.65f) else p.chipBorder, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (isArabic) "حافة زجاجية متحركة" else "Motion Glass Edge", color = p.textMain, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                            Text(if (isArabic) "تتفاعل ديناميكياً عند إمالة الهاتف" else "Reacts dynamically as you tilt phone", color = p.textSub, fontSize = 11.5.sp)
                        }
                        Switch(checked = style.motionGlassEdge, onCheckedChange = { style = style.copy(motionGlassEdge = it) })
                    }
                }

                Spacer(Modifier.height(10.dp))
                GlassStepperSlider(p, if (isArabic) "توهّج الحافة الزجاجية" else "Glass Edge Glow", "${(style.glassEdgeGlow * 100).toInt()}%", style.glassEdgeGlow, 0f..1f, 0.05f) {
                    style = style.copy(glassEdgeGlow = it)
                }

                Spacer(Modifier.height(12.dp))
                ColorPickerSection(
                    p = p,
                    title = if (isArabic) "لون خلفية الويدجت" else "Background Color",
                    isArabic = isArabic,
                    selectedColor = style.tintColor,
                    wallpaperColors = wallpaperColors,
                    swatches = WidgfyPrefs.BG_SWATCHES,
                    onColorChange = { style = style.copy(tintColor = it) }
                )

                Spacer(Modifier.height(10.dp))
                GlassStepperSlider(p, if (isArabic) "الشفافية" else "Opacity", "${(style.glassOpacity * 100).toInt()}%", style.glassOpacity, 0f..1f, 0.05f) {
                    style = style.copy(glassOpacity = it)
                }

                Spacer(Modifier.height(12.dp))
                ColorPickerSection(
                    p = p,
                    title = if (isArabic) "لون النص" else "Text Color",
                    isArabic = isArabic,
                    selectedColor = style.textColor,
                    wallpaperColors = wallpaperColors,
                    swatches = WidgfyPrefs.TEXT_SWATCHES,
                    onColorChange = { style = style.copy(textColor = it) }
                )

                Spacer(Modifier.height(14.dp))
                GlassCard(p, Modifier.fillMaxWidth(), radius = 22) {
                    Column(Modifier.padding(14.dp)) {
                        GlassStepperSlider(
                            p = p,
                            label = if (isArabic) "حجم الويدجت (100% طبيعي)" else "Widget Size (100% normal)",
                            valueText = "${(style.widgetScale * 100).roundToInt()}%",
                            value = style.widgetScale,
                            range = 0.70f..1.40f,
                            step = 0.05f
                        ) { style = style.copy(widgetScale = it) }

                        GlassStepperSlider(p, if (isArabic) "حجم النص" else "Text Size", "${style.textSizeSp.toInt()} sp", style.textSizeSp, sizeRange, 1f) {
                            style = style.copy(textSizeSp = it)
                        }

                        GlassStepperSlider(p, if (isArabic) "استدارة الحواف" else "Corner Radius", "${style.cornerRadiusDp.toInt()} dp", style.cornerRadiusDp, 4f..40f, 2f) {
                            style = style.copy(cornerRadiusDp = it)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                GlassCard(p, Modifier.fillMaxWidth(), radius = 22) {
                    Column(Modifier.padding(14.dp)) {
                        Text(if (isArabic) "اللغة والأرقام والتوقيت" else "Language, Digits & Time", color = p.textMain, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))

                        Text(if (isArabic) "لغة الويدجت" else "Widget Language", color = p.textSub, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("auto" to (if (isArabic) "تلقائي" else "Auto"), "ar" to "عربي", "en" to "English").forEach { (id, lbl) ->
                                val active = style.widgetLang == id
                                Box(
                                    Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(14.dp)).background(if (active) GLASS_PRIMARY else p.chipBg)
                                        .border(0.85.dp, if (active) GLASS_PRIMARY else p.chipBorder, RoundedCornerShape(14.dp))
                                        .clickable { style = style.copy(widgetLang = id) },
                                    Alignment.Center
                                ) { Text(lbl, color = if (active) Color.White else p.textMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Text(if (isArabic) "شكل الأرقام" else "Numerals", color = p.textSub, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(false to (if (isArabic) "إنجليزي (12:30)" else "English (12:30)"), true to (if (isArabic) "عربي (١٢:٣٠)" else "Arabic (١٢:٣٠)")).forEach { (isArDig, lbl) ->
                                val active = style.arabicDigits == isArDig
                                Box(
                                    Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(14.dp)).background(if (active) GLASS_PRIMARY else p.chipBg)
                                        .border(0.85.dp, if (active) GLASS_PRIMARY else p.chipBorder, RoundedCornerShape(14.dp))
                                        .clickable { style = style.copy(arabicDigits = isArDig) },
                                    Alignment.Center
                                ) { Text(lbl, color = if (active) Color.White else p.textMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Text(if (isArabic) "نظام التوقيت" else "Time Format", color = p.textSub, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("auto" to (if (isArabic) "تلقائي" else "Auto"), "12" to (if (isArabic) "12 ساعة" else "12H"), "24" to (if (isArabic) "24 ساعة" else "24H")).forEach { (id, lbl) ->
                                val active = style.timeFormat == id
                                Box(
                                    Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(14.dp)).background(if (active) GLASS_PRIMARY else p.chipBg)
                                        .border(0.85.dp, if (active) GLASS_PRIMARY else p.chipBorder, RoundedCornerShape(14.dp))
                                        .clickable { style = style.copy(timeFormat = id) },
                                    Alignment.Center
                                ) { Text(lbl, color = if (active) Color.White else p.textMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                GlassCard(p, Modifier.fillMaxWidth(), radius = 22) {
                    Column(Modifier.padding(14.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(if (isArabic) "إظهار اسم الويدجت" else "Show Widget Name", color = p.textMain, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                                Text(if (isArabic) "يظهر أسفل الويدجت مثل iOS" else "Displayed under the square widget", color = p.textSub, fontSize = 11.5.sp)
                            }
                            Switch(checked = style.showWidgetName, onCheckedChange = { style = style.copy(showWidgetName = it) })
                        }
                        if (style.showWidgetName) {
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = style.customWidgetName,
                                onValueChange = { style = style.copy(customWidgetName = it.take(20)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                placeholder = {
                                    val defLbl = if (WidgfyPrefs.resolveWidgetIsArabic(context, style)) kind.titleAr else kind.titleEn
                                    Text(if (isArabic) "الاسم العادي: $defLbl (أو اكتب اسماً مخصصاً)" else "Default: $defLbl (or type custom)", color = p.textMuted, fontSize = 12.5.sp)
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = p.textMain,
                                    unfocusedTextColor = p.textMain,
                                    focusedBorderColor = GLASS_PRIMARY,
                                    unfocusedBorderColor = p.chipBorder
                                )
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(if (isArabic) "الخط" else "Font", color = p.textMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgfyPrefs.FONT_OPTIONS.forEach { (id, lbl) ->
                        val sel = style.fontChoice == id
                        Box(
                            Modifier.clip(RoundedCornerShape(14.dp)).background(if (sel) GLASS_PRIMARY else p.chipBg)
                                .border(0.85.dp, if (sel) GLASS_PRIMARY else p.chipBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    if (id == "custom" && !WidgfyPrefs.customFontFile(context).exists()) fontPicker.launch(arrayOf("*/*"))
                                    else style = style.copy(fontChoice = id)
                                }.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) { Text(lbl, color = if (sel) Color.White else p.textMain, fontSize = 12.sp) }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(if (isArabic) "إجراء عند النقر على الويدجت" else "Tap Action", color = p.textMain, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetTapAction.values().forEach { act ->
                        val sel = style.tapAction == act.id
                        Box(
                            Modifier.clip(RoundedCornerShape(14.dp)).background(if (sel) GLASS_PRIMARY else p.chipBg)
                                .border(0.85.dp, if (sel) GLASS_PRIMARY else p.chipBorder, RoundedCornerShape(14.dp))
                                .clickable { style = style.copy(tapAction = act.id) }.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) { Text(if (isArabic) act.labelAr else act.labelEn, color = if (sel) Color.White else p.textMain, fontSize = 12.sp) }
                    }
                }
                Spacer(Modifier.height(26.dp))
            }
        }
    }
}

@Composable
private fun ColorPickerSection(
    p: GlassPalette,
    title: String,
    isArabic: Boolean,
    selectedColor: Int,
    wallpaperColors: List<Int>,
    swatches: List<Int>,
    onColorChange: (Int) -> Unit
) {
    val hsvInit = remember(selectedColor) { FloatArray(3).also { AndroidColor.colorToHSV(selectedColor, it) } }
    var hue by remember { mutableFloatStateOf(hsvInit[0]) }
    var sat by remember { mutableFloatStateOf(if (hsvInit[1] < 0.05f) 0.75f else hsvInit[1]) }
    var value by remember { mutableFloatStateOf(hsvInit[2]) }

    LaunchedEffect(selectedColor) {
        val arr = FloatArray(3)
        AndroidColor.colorToHSV(selectedColor, arr)
        if (arr[1] > 0.04f) { hue = arr[0]; sat = arr[1] }
        value = arr[2]
    }

    GlassCard(p, Modifier.fillMaxWidth(), radius = 22) {
        Column(Modifier.padding(14.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(title, color = p.textMain, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(22.dp).clip(CircleShape).background(Color(selectedColor)).border(1.2.dp, p.textMain, CircleShape))
                    Text(String.format(Locale.ENGLISH, "#%06X", 0xFFFFFF and selectedColor), color = p.textSub, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                }
            }

            if (wallpaperColors.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(if (isArabic) "ألوان الخلفية (تلقائي من خلفية جهازك)" else "From Wallpaper", color = if (p.isDark) GLASS_SECONDARY else GLASS_PRIMARY, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    wallpaperColors.forEach { c ->
                        val sel = (selectedColor and 0xFFFFFF) == (c and 0xFFFFFF)
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(Color(c))
                                .border(if (sel) 2.6.dp else 1.2.dp, if (sel) p.textMain else p.chipBorder, CircleShape)
                                .clickable { onColorChange(c) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                swatches.forEach { c ->
                    val sel = (selectedColor and 0xFFFFFF) == (c and 0xFFFFFF)
                    Box(
                        Modifier.size(32.dp).clip(CircleShape).background(Color(c))
                            .border(if (sel) 2.6.dp else 1.2.dp, if (sel) GLASS_SECONDARY else p.chipBorder, CircleShape)
                            .clickable { onColorChange(c) }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(if (isArabic) "شريط الألوان الحر" else "Color Spectrum Bar", color = p.textSub, fontSize = 11.5.sp)
            Spacer(Modifier.height(6.dp))
            RainbowHueBar(p = p, hue = hue) { newHue ->
                hue = newHue
                val sUse = sat.coerceAtLeast(0.55f)
                val vUse = value.coerceAtLeast(0.45f)
                sat = sUse; value = vUse
                onColorChange(AndroidColor.HSVToColor(floatArrayOf(hue, sUse, vUse)))
            }

            Spacer(Modifier.height(6.dp))
            GlassStepperSlider(
                p = p,
                label = if (isArabic) "درجة السطوع / التغميق" else "Brightness",
                valueText = "${(value * 100).roundToInt()}%",
                value = value,
                range = 0.05f..1f,
                step = 0.05f
            ) { newV ->
                value = newV
                onColorChange(AndroidColor.HSVToColor(floatArrayOf(hue, sat, value)))
            }
        }
    }
}

@Composable
private fun RainbowHueBar(p: GlassPalette, hue: Float, onHueChange: (Float) -> Unit) {
    val rainbow = remember {
        listOf(
            Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00),
            Color(0xFF00FFFF), Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000)
        )
    }
    var barWidthPx by remember { mutableFloatStateOf(1f) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(p.chipBg).border(0.8.dp, p.chipBorder, CircleShape)
                    .clickable { onHueChange(((hue - 10f) + 360f) % 360f) },
                Alignment.Center
            ) { Text("−", color = p.textMain, fontSize = 16.sp, fontWeight = FontWeight.Bold) }

            Box(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .height(26.dp)
                    .onSizeChanged { barWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(Unit) {
                        detectTapGestures { pos -> onHueChange(((pos.x / barWidthPx).coerceIn(0f, 1f)) * 360f) }
                    }
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            onHueChange(((change.position.x / barWidthPx).coerceIn(0f, 1f)) * 360f)
                        }
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(rainbow))
                        .border(0.8.dp, p.chipBorder, CircleShape)
                )
                Canvas(Modifier.fillMaxSize()) {
                    val frac = (hue / 360f).coerceIn(0f, 1f)
                    val cx = frac * size.width
                    val thumbColor = Color(AndroidColor.HSVToColor(floatArrayOf(hue, 0.9f, 1f)))
                    drawCircle(Color.White, radius = 11.dp.toPx(), center = Offset(cx, size.height / 2f))
                    drawCircle(thumbColor, radius = 8.dp.toPx(), center = Offset(cx, size.height / 2f))
                }
            }

            Box(
                Modifier.size(30.dp).clip(CircleShape).background(p.chipBg).border(0.8.dp, p.chipBorder, CircleShape)
                    .clickable { onHueChange((hue + 10f) % 360f) },
                Alignment.Center
            ) { Text("+", color = p.textMain, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun EditorLivePreviewStage(kind: HomeWidgetKind, style: HomeWidgetStyle, tiltAngle: Float, isArabic: Boolean) {
    val context = LocalContext.current
    val wIsAr = WidgfyPrefs.resolveWidgetIsArabic(context, style)
    val wUse24 = WidgfyPrefs.resolveWidgetUse24h(context, style)
    val arDig = style.arabicDigits
    val cal = remember { Calendar.getInstance() }
    val curStr = WidgfyPrefs.formatWidgetTime(cal.time, wUse24, arDig)
    val prevStr = WidgfyPrefs.formatWidgetTime((cal.clone() as Calendar).apply { add(Calendar.MINUTE, -1) }.time, wUse24, arDig)
    val nextStr = WidgfyPrefs.formatWidgetTime((cal.clone() as Calendar).apply { add(Calendar.MINUTE, 1) }.time, wUse24, arDig)
    val dateStr = WidgfyPrefs.formatWidgetDate(cal.time, wIsAr, arDig)
    val periodStr = WidgfyPrefs.formatWidgetPeriod(cal.time, wUse24, wIsAr, arDig)
    val displayName = WidgfyPrefs.resolveWidgetDisplayName(context, kind, style)

    val stageShape = RoundedCornerShape(24.dp)
    val sideDp = (128f * style.widgetScale).coerceIn(92f, 174f).dp
    val cornerDp = (style.cornerRadiusDp * style.widgetScale.coerceIn(0.85f, 1.2f)).coerceAtMost(36f).dp
    val widgetShape = RoundedCornerShape(cornerDp)
    val bgC = Color(style.tintColor).copy(alpha = style.glassOpacity)
    val tc = Color(style.textColor)
    val sF = style.widgetScale

    Box(
        Modifier
            .fillMaxWidth()
            .height(228.dp)
            .clip(stageShape)
            .background(Brush.verticalGradient(listOf(Color(0xFF6A94B5), Color(0xFF3E6A6B), Color(0xFF1F3B36))))
            .border(0.8.dp, Color(0x38FFFFFF), stageShape),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(sideDp).clip(widgetShape).background(bgC), contentAlignment = Alignment.Center) {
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
                            cornerRadius = CornerRadius(cornerDp.toPx()),
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }
                }

                when (kind) {
                    HomeWidgetKind.ROLLER -> {
                        Column(Modifier.fillMaxSize().padding(vertical = 8.dp, horizontal = 6.dp), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
                            Text(if (wIsAr) "الوقت" else "Time", color = tc.copy(alpha = 0.72f), fontSize = (9.5f * sF).coerceIn(8f, 13f).sp)
                            Text(prevStr, color = tc.copy(alpha = 0.45f), fontSize = (style.textSizeSp * 0.52f * sF).coerceIn(11f, 22f).sp)
                            Text(curStr, color = tc, fontSize = (style.textSizeSp * 0.78f * sF).coerceIn(16f, 32f).sp, fontWeight = FontWeight.Bold)
                            Text(nextStr, color = tc.copy(alpha = 0.45f), fontSize = (style.textSizeSp * 0.52f * sF).coerceIn(11f, 22f).sp)
                            Box(Modifier.clip(CircleShape).background(tc.copy(alpha = 0.16f)).border(0.7.dp, tc.copy(alpha = 0.35f), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp)) {
                                Text(dateStr, color = tc.copy(alpha = 0.9f), fontSize = (8.5f * sF).coerceIn(7.5f, 12f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    HomeWidgetKind.CLOCK -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(8.dp)) {
                            Text(dateStr, color = tc.copy(alpha = 0.8f), fontSize = (10f * sF).coerceIn(8f, 14f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(curStr, color = tc, fontSize = (style.textSizeSp * 0.72f * sF).coerceIn(18f, 36f).sp, fontWeight = FontWeight.Bold)
                            Text(periodStr, color = GLASS_SECONDARY, fontSize = (10f * sF).coerceIn(8f, 14f).sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    HomeWidgetKind.PILL -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.padding(8.dp)) {
                            Box(Modifier.clip(CircleShape).background(tc.copy(alpha = 0.15f)).border(0.8.dp, tc.copy(alpha = 0.35f), CircleShape).padding(horizontal = 14.dp, vertical = 6.dp)) {
                                Text(curStr, color = tc, fontSize = (style.textSizeSp * 0.70f * sF).coerceIn(14f, 28f).sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(dateStr, color = tc.copy(alpha = 0.82f), fontSize = (9.5f * sF).coerceIn(8f, 13f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    HomeWidgetKind.MINI -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.padding(8.dp)) {
                            Text(curStr, color = tc, fontSize = (style.textSizeSp * 0.74f * sF).coerceIn(16f, 30f).sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Box(Modifier.clip(CircleShape).background(GLASS_PRIMARY.copy(alpha = 0.32f)).padding(horizontal = 10.dp, vertical = 3.dp)) {
                                Text(dateStr, color = tc, fontSize = (9f * sF).coerceIn(7.5f, 12.5f).sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            if (style.showWidgetName) {
                Spacer(Modifier.height(5.dp))
                Text(displayName, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (style.motionGlassEdge) {
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).clip(CircleShape).background(Color(0x66000000)).padding(horizontal = 12.dp, vertical = 3.dp)) {
                Text(if (isArabic) "ميّل الموبايل لتجربة الحافة الزجاجية" else "Tilt phone to test glass rim", color = Color(0xE8FFFFFF), fontSize = 10.sp)
            }
        }
    }
}
