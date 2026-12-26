package com.widgfy.pro.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

val GLASS_PRIMARY = Color(0xFF1E9BF7)
val GLASS_SECONDARY = Color(0xFF38BDF8)

data class GlassPalette(
    val isDark: Boolean, val bg: Color, val orb1: Color, val orb2: Color, val orb3: Color,
    val textMain: Color, val textSub: Color, val textMuted: Color,
    val cardBg: List<Color>, val cardBorder: List<Color>,
    val chipBg: Color, val chipBorder: Color,
    val navBg: List<Color>, val navBorder: List<Color>,
    val navInactive: Color, val shadow: Color
)

fun buildGlassPalette(dark: Boolean): GlassPalette = if (dark) GlassPalette(
    true, Color(0xFF0A111A), Color(0x441E9BF7), Color(0x2E0EA5E9), Color(0x242563EB),
    Color.White, Color(0xFF9EB0C4), Color(0xFF6C8096),
    listOf(Color(0x66223042), Color(0x5215202D), Color(0x5E1B2838)), listOf(Color(0x4DFFFFFF), Color(0x16FFFFFF), Color(0x30FFFFFF)),
    Color(0x22FFFFFF), Color(0x34FFFFFF),
    listOf(Color(0xE0253445), Color(0xD21B2735), Color(0xDF16202C)), listOf(Color(0x6CFFFFFF), Color(0x20FFFFFF), Color(0x44FFFFFF)),
    Color(0xDCE2ECF7), Color(0xB8000000)
) else GlassPalette(
    false, Color(0xFFEEF4FA), Color(0x3038BDF8), Color(0x2460A5FA), Color(0x1E818CF8),
    Color(0xFF101826), Color(0xFF526074), Color(0xFF7B899C),
    listOf(Color(0xE6FFFFFF), Color(0xCCF5F9FE), Color(0xDBFFFFFF)), listOf(Color(0xFFFFFFFF), Color(0x408A9BB2), Color(0xDCFFFFFF)),
    Color(0x14121826), Color(0x24121826),
    listOf(Color(0xE8FFFFFF), Color(0xD8F2F7FC), Color(0xE0EBF1F8)), listOf(Color(0xFFFFFFFF), Color(0x32121826), Color(0xCCFFFFFF)),
    Color(0xCC1E293B), Color(0x301B2A46)
)

@Composable
fun GlassBackground(p: GlassPalette, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(p.bg)) {
        Box(Modifier.size(320.dp).align(Alignment.TopStart).offset(x = (-60).dp, y = (-40).dp).background(Brush.radialGradient(listOf(p.orb1, Color.Transparent))))
        Box(Modifier.size(280.dp).align(Alignment.CenterEnd).offset(x = 60.dp).background(Brush.radialGradient(listOf(p.orb2, Color.Transparent))))
        Box(Modifier.size(320.dp).align(Alignment.BottomCenter).offset(y = 70.dp).background(Brush.radialGradient(listOf(p.orb3, Color.Transparent))))
        content()
    }
}

@Composable
fun GlassCard(p: GlassPalette, modifier: Modifier = Modifier, radius: Int = 24, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(radius.dp)
    Box(modifier.shadow(if (p.isDark) 0.dp else 8.dp, shape, ambientColor = p.shadow, spotColor = p.shadow).clip(shape).background(Brush.linearGradient(p.cardBg)).border(0.85.dp, Brush.linearGradient(p.cardBorder), shape)) { content() }
}

@Composable
fun GlassSegmentedPill(p: GlassPalette, firstLabel: String, secondLabel: String, firstSelected: Boolean, onSelectFirst: (Boolean) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(20.dp)).background(p.chipBg).border(0.85.dp, p.chipBorder, RoundedCornerShape(20.dp)).padding(3.dp)) {
        listOf(true to firstLabel, false to secondLabel).forEach { (isFirst, lbl) ->
            val active = firstSelected == isFirst
            Box(Modifier.clip(RoundedCornerShape(17.dp)).background(if (active) GLASS_PRIMARY else Color.Transparent).clickable { onSelectFirst(isFirst) }.padding(horizontal = 13.dp, vertical = 6.dp)) {
                Text(lbl, color = if (active) Color.White else p.textSub, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun GlassArrowButton(p: GlassPalette, onClick: () -> Unit) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(Modifier.size(34.dp).clip(CircleShape).background(p.chipBg).border(0.85.dp, p.chipBorder, CircleShape).clickable { onClick() }, Alignment.Center) {
        Text(if (isRtl) "‹" else "›", color = p.textMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun GlassStepperSlider(p: GlassPalette, label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, step: Float, onValueChange: (Float) -> Unit) {
    fun snap(v: Float): Float {
        val clamped = v.coerceIn(range.start, range.endInclusive)
        return (range.start + ((clamped - range.start) / step).roundToInt() * step).coerceIn(range.start, range.endInclusive)
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(label, color = p.textMain, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(p.chipBg).border(0.75.dp, p.chipBorder, RoundedCornerShape(10.dp)).padding(horizontal = 9.dp, vertical = 3.dp)) {
                Text(valueText, color = if (p.isDark) GLASS_SECONDARY else GLASS_PRIMARY, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(4.dp))
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(p.chipBg).border(0.85.dp, p.chipBorder, CircleShape).clickable { onValueChange(snap(value - step)) }, Alignment.Center) {
                    Text("−", color = p.textMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = value.coerceIn(range.start, range.endInclusive),
                    onValueChange = { onValueChange(snap(it)) },
                    valueRange = range,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = GLASS_PRIMARY, inactiveTrackColor = p.chipBg)
                )
                Box(Modifier.size(34.dp).clip(CircleShape).background(p.chipBg).border(0.85.dp, p.chipBorder, CircleShape).clickable { onValueChange(snap(value + step)) }, Alignment.Center) {
                    Text("+", color = p.textMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun GlassSubHeader(p: GlassPalette, title: String, onBack: () -> Unit) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(p.chipBg).border(0.85.dp, p.chipBorder, CircleShape).clickable { onBack() }, Alignment.Center) {
            Text(if (isRtl) "→" else "←", color = p.textMain, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Text(title, color = p.textMain, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

enum class BottomTab(val titleAr: String, val titleEn: String) {
    SETTINGS("إعدادات", "Settings"),
    WALLS("خلفيات", "Walls"),
    WIDGETS("ويدجت", "Widgets")
}

@Composable
fun FloatingGlassNavBar(selected: Int, isArabic: Boolean, p: GlassPalette, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val tabs = BottomTab.values(); val barShape = RoundedCornerShape(34.dp)
    val animFrac by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), label = "pill")
    val pillFill = if (p.isDark) GLASS_PRIMARY.copy(alpha = 0.28f) else GLASS_PRIMARY.copy(alpha = 0.16f)
    val pillBorder = if (p.isDark) Color(0x55FFFFFF) else GLASS_PRIMARY.copy(alpha = 0.35f)
    Box(modifier.widthIn(max = 318.dp).fillMaxWidth().height(68.dp).shadow(if (p.isDark) 20.dp else 12.dp, barShape, ambientColor = p.shadow, spotColor = p.shadow).clip(barShape).background(Brush.verticalGradient(p.navBg)).border(0.9.dp, Brush.linearGradient(p.navBorder), barShape)) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 5.dp)) {
            val slotW = maxWidth / tabs.size
            Box(Modifier.offset(x = slotW * animFrac).width(slotW).fillMaxHeight().padding(horizontal = 2.dp, vertical = 1.dp).clip(RoundedCornerShape(30.dp)).background(pillFill).border(0.8.dp, pillBorder, RoundedCornerShape(30.dp)))
            Row(Modifier.fillMaxSize()) {
                tabs.forEachIndexed { idx, tab ->
                    val active = idx == selected
                    val sc by animateFloatAsState(if (active) 1.08f else 1f, spring(dampingRatio = 0.65f), label = "sc")
                    val tint by animateColorAsState(if (active) (if (p.isDark) Color.White else GLASS_PRIMARY) else p.navInactive, tween(180), label = "t")
                    Box(Modifier.weight(1f).fillMaxHeight().clickable(remember { MutableInteractionSource() }, null) { onSelect(idx) }, Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Box(Modifier.scale(sc)) {
                                when (tab) {
                                    BottomTab.SETTINGS -> GearIcon(tint, active)
                                    BottomTab.WALLS -> GalleryIcon(tint, active)
                                    BottomTab.WIDGETS -> WidgetsIcon(tint, active)
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(if (isArabic) tab.titleAr else tab.titleEn, color = tint, fontSize = 10.5.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetsIcon(color: Color, filled: Boolean) {
    Canvas(Modifier.size(20.dp)) {
        val gap = 3.dp.toPx(); val cell = (size.width - gap) / 2f; val cr = CornerRadius(3.dp.toPx()); val st = Stroke(1.7.dp.toPx())
        listOf(Offset(0f, 0f), Offset(cell + gap, 0f), Offset(0f, cell + gap), Offset(cell + gap, cell + gap)).forEach { pos ->
            if (filled) drawRoundRect(color, pos, Size(cell, cell), cr) else drawRoundRect(color, pos, Size(cell, cell), cr, style = st)
        }
    }
}

@Composable
private fun GalleryIcon(color: Color, filled: Boolean) {
    Canvas(Modifier.size(20.dp)) {
        val st = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round); val cr = CornerRadius(4.dp.toPx())
        if (filled) drawRoundRect(color.copy(alpha = 0.22f), size = size, cornerRadius = cr)
        drawRoundRect(color, size = size, cornerRadius = cr, style = st)
        drawCircle(color, 1.8.dp.toPx(), Offset(size.width * 0.32f, size.height * 0.32f))
        val m = Path().apply { moveTo(size.width * 0.14f, size.height * 0.80f); lineTo(size.width * 0.42f, size.height * 0.50f); lineTo(size.width * 0.62f, size.height * 0.68f); lineTo(size.width * 0.78f, size.height * 0.52f); lineTo(size.width * 0.88f, size.height * 0.80f) }
        drawPath(m, color, style = st)
    }
}

@Composable
private fun GearIcon(color: Color, filled: Boolean) {
    Canvas(Modifier.size(20.dp)) {
        val c = Offset(size.width / 2f, size.height / 2f); val outR = size.width * 0.46f; val inR = size.width * 0.28f; val st = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round)
        if (filled) drawCircle(color.copy(alpha = 0.22f), inR, c)
        drawCircle(color, inR, c, style = st); drawCircle(color, size.width * 0.10f, c, style = st)
        for (i in 0 until 8) {
            val rad = Math.toRadians((i * 45).toDouble())
            drawLine(color, Offset(c.x + (inR * 1.05f * cos(rad)).toFloat(), c.y + (inR * 1.05f * sin(rad)).toFloat()), Offset(c.x + (outR * cos(rad)).toFloat(), c.y + (outR * sin(rad)).toFloat()), 1.9.dp.toPx(), cap = StrokeCap.Round)
        }
    }
}
