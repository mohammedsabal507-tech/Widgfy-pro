package com.widgfy.pro.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlarmManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.OpenableColumns
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.widgfy.pro.core.HomeWidgetKind
import com.widgfy.pro.core.LockShortcutKind
import com.widgfy.pro.core.PrayerCalculator
import com.widgfy.pro.core.WidgfyPrefs
import com.widgfy.pro.home.*
import com.widgfy.pro.lock.LockPrayerRenderer
import com.widgfy.pro.lock.LockPrayerScheduler
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.*
import kotlin.concurrent.thread
import kotlin.math.roundToInt

private const val DEV_NAME = "محمد جميل سبل"
private const val DEV_CHANNEL_URL = "https://t.me/BASHATECHS"
private enum class SettingsSubPage { NONE, PRAYER, HIJRI, PERMISSIONS, LOCK_WIDGETS, DEVELOPER }

class MainActivity : ComponentActivity() {
    companion object { const val EXTRA_OPEN_PAGE = "extra_open_page" }
    private var resumeTick by mutableIntStateOf(0)
    private var requestedPage by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedPage = intent?.getStringExtra(EXTRA_OPEN_PAGE)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = AndroidColor.TRANSPARENT; window.navigationBarColor = AndroidColor.TRANSPARENT
        setContent { WidgfyProRoot(resumeTick, requestedPage) { requestedPage = null } }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); requestedPage = intent.getStringExtra(EXTRA_OPEN_PAGE) }
    override fun onResume() { super.onResume(); resumeTick++ }
}

@Composable
private fun WidgfyProRoot(resumeTick: Int, requestedPage: String?, onConsumePage: () -> Unit) {
    val context = LocalContext.current
    var activeTab by remember { mutableIntStateOf(2) }
    var subPage by remember { mutableStateOf(SettingsSubPage.NONE) }
    var editingKind by remember { mutableStateOf<HomeWidgetKind?>(null) }
    var editorSavedTick by remember { mutableIntStateOf(0) }
    var isArabic by remember { mutableStateOf(WidgfyPrefs.isArabic(context)) }
    var isDark by remember { mutableStateOf(WidgfyPrefs.isDark(context)) }
    var use24h by remember { mutableStateOf(WidgfyPrefs.isUse24h(context)) }

    LaunchedEffect(requestedPage) {
        if (requestedPage == "lock_settings") { activeTab = 0; subPage = SettingsSubPage.LOCK_WIDGETS; onConsumePage() }
    }
    BackHandler(enabled = editingKind != null || subPage != SettingsSubPage.NONE) {
        if (editingKind != null) editingKind = null else subPage = SettingsSubPage.NONE
    }

    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val win = (view.context as? Activity)?.window ?: return@SideEffect
        val ctrl = WindowInsetsControllerCompat(win, view)
        ctrl.isAppearanceLightStatusBars = !isDark; ctrl.isAppearanceLightNavigationBars = !isDark
    }

    val p = remember(isDark) { buildGlassPalette(isDark) }
    MaterialTheme(colorScheme = if (isDark) darkColorScheme(primary = GLASS_PRIMARY, secondary = GLASS_SECONDARY) else lightColorScheme(primary = GLASS_PRIMARY, secondary = GLASS_SECONDARY)) {
        CompositionLocalProvider(LocalLayoutDirection provides if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            GlassBackground(p) {
                if (subPage != SettingsSubPage.NONE) {
                    when (subPage) {
                        SettingsSubPage.PRAYER -> PrayerSettingsPage(p, isArabic) { subPage = SettingsSubPage.NONE }
                        SettingsSubPage.HIJRI -> HijriSettingsPage(p, isArabic) { subPage = SettingsSubPage.NONE }
                        SettingsSubPage.PERMISSIONS -> PermissionsPage(p, isArabic, resumeTick) { subPage = SettingsSubPage.NONE }
                        SettingsSubPage.LOCK_WIDGETS -> LockWidgetsSettingsPage(p, isArabic) { subPage = SettingsSubPage.NONE }
                        SettingsSubPage.DEVELOPER -> DeveloperPage(p, isArabic) { subPage = SettingsSubPage.NONE }
                        SettingsSubPage.NONE -> Unit
                    }
                } else {
                    Crossfade(activeTab, animationSpec = tween(200), label = "mainTabs") { tab ->
                        when (tab) {
                            0 -> SettingsMainTab(
                                p, isArabic, isDark, use24h,
                                onArabic = { isArabic = it; WidgfyPrefs.setArabic(context, it); HomeWidgetUpdater.updateAll(context) },
                                onDark = { isDark = it; WidgfyPrefs.setDark(context, it) },
                                onUse24h = { use24h = it; WidgfyPrefs.setUse24h(context, it); HomeWidgetUpdater.updateAll(context); LockPrayerScheduler.refreshAll(context) },
                                onOpenSub = { subPage = it }
                            )
                            1 -> EmptyWallpapersTab(p, isArabic)
                            else -> HomeWidgetsGridTab(p, isArabic, resumeTick + editorSavedTick) { editingKind = it }
                        }
                    }
                    FloatingGlassNavBar(activeTab, isArabic, p, { activeTab = it }, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp))
                }

                editingKind?.let { kind ->
                    WidgetEditorSheet(kind, p, isArabic, { editingKind = null }) { editingKind = null; editorSavedTick++ }
                }
            }
        }
    }
}

@Composable
private fun HomeWidgetsGridTab(p: GlassPalette, isArabic: Boolean, refreshTick: Int, onEditWidget: (HomeWidgetKind) -> Unit) {
    val context = LocalContext.current
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { nowMs = System.currentTimeMillis(); delay(5000L) } }
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }

    val cards = listOf(
        Triple(HomeWidgetKind.CLOCK, GlassClockWidgetProvider::class.java, 1),
        Triple(HomeWidgetKind.ROLLER, TimeRollWidgetProvider::class.java, 2),
        Triple(HomeWidgetKind.PILL, GlassPillWidgetProvider::class.java, 3),
        Triple(HomeWidgetKind.MINI, MiniGlassWidgetProvider::class.java, 4)
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 18.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Widgfy Pro", color = p.textMain, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(if (isArabic) "اضغط على المعاينة للتخصيص أو إضافة للشاشة الرئيسية" else "Tap preview to customize or Add to home screen", color = p.textSub, fontSize = 12.5.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))

        for (rowStart in listOf(0, 2)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                for (idx in rowStart until rowStart + 2) {
                    val (kind, cls, num) = cards[idx]
                    val st = remember(refreshTick, kind) { WidgfyPrefs.getHomeStyle(context, kind) }
                    val wIsAr = WidgfyPrefs.resolveWidgetIsArabic(context, st)
                    val wUse24 = WidgfyPrefs.resolveWidgetUse24h(context, st)
                    val tStr = WidgfyPrefs.formatWidgetTime(cal.time, wUse24, st.arabicDigits)
                    val prevStr = WidgfyPrefs.formatWidgetTime((cal.clone() as Calendar).apply { add(Calendar.MINUTE, -1) }.time, wUse24, st.arabicDigits)
                    val nextStr = WidgfyPrefs.formatWidgetTime((cal.clone() as Calendar).apply { add(Calendar.MINUTE, 1) }.time, wUse24, st.arabicDigits)
                    val dStr = WidgfyPrefs.formatWidgetDate(cal.time, wIsAr, st.arabicDigits)
                    val lblStr = WidgfyPrefs.resolveWidgetDisplayName(context, kind, st)

                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        GlassCard(p, Modifier.fillMaxWidth().aspectRatio(1f).clickable { onEditWidget(kind) }, radius = 24) {
                            Column(Modifier.fillMaxSize().padding(10.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                                val tintC = Color(st.tintColor); val textC = Color(st.textColor)
                                val shape = RoundedCornerShape(st.cornerRadiusDp.coerceAtMost(24f).dp)
                                Box(
                                    Modifier
                                        .size(if (st.showWidgetName) 104.dp else 118.dp)
                                        .clip(shape)
                                        .background(tintC.copy(alpha = st.glassOpacity))
                                        .border(1.dp, Color.White.copy(alpha = st.glassEdgeGlow.coerceAtLeast(0.15f)), shape)
                                        .padding(6.dp),
                                    Alignment.Center
                                ) {
                                    when (kind) {
                                        HomeWidgetKind.ROLLER -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(if (wIsAr) "الوقت" else "Time", color = textC.copy(alpha = 0.65f), fontSize = 8.sp)
                                            Text(prevStr, color = textC.copy(alpha = 0.45f), fontSize = 11.sp)
                                            Text(tStr, color = textC, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                            Text(nextStr, color = textC.copy(alpha = 0.45f), fontSize = 11.sp)
                                        }
                                        HomeWidgetKind.CLOCK -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(dStr, color = textC.copy(alpha = 0.8f), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(tStr, color = textC, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                            Text(WidgfyPrefs.formatWidgetPeriod(cal.time, wUse24, wIsAr, st.arabicDigits), color = GLASS_SECONDARY, fontSize = 9.sp)
                                        }
                                        HomeWidgetKind.PILL -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(Modifier.clip(CircleShape).background(textC.copy(alpha = 0.16f)).border(0.7.dp, textC.copy(alpha = 0.35f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp)) {
                                                Text(tStr, color = textC, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            Text(dStr, color = textC.copy(alpha = 0.8f), fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        HomeWidgetKind.MINI -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(tStr, color = textC, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.height(4.dp))
                                            Box(Modifier.clip(CircleShape).background(GLASS_PRIMARY.copy(alpha = 0.3f)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                                                Text(dStr, color = textC, fontSize = 8.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                                if (st.showWidgetName) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(lblStr, color = p.textMain, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val mgr = AppWidgetManager.getInstance(context); val comp = ComponentName(context, cls)
                                if (mgr.isRequestPinAppWidgetSupported) mgr.requestPinAppWidget(comp, null, null)
                                else Toast.makeText(context, if (isArabic) "اضغط مطولاً على الشاشة الرئيسية لإضافة الويدجت" else "Long-press home screen to add widget", Toast.LENGTH_LONG).show()
                            },
                            modifier = Modifier.fillMaxWidth().height(40.dp), shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = GLASS_PRIMARY)
                        ) { Text(if (isArabic) "$num  إضافة" else "$num  Add", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
        }
        Spacer(Modifier.height(104.dp)); Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun EmptyWallpapersTab(p: GlassPalette, isArabic: Boolean) {
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        GlassCard(p, Modifier.fillMaxWidth(), radius = 26) {
            Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (isArabic) "خلفيات" else "Wallpapers", color = p.textMain, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(if (isArabic) "هذا القسم فاضي حالياً — قريباً" else "Empty for now — Coming soon", color = p.textSub, fontSize = 13.5.sp, textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun SettingsMainTab(p: GlassPalette, isArabic: Boolean, isDark: Boolean, use24h: Boolean, onArabic: (Boolean) -> Unit, onDark: (Boolean) -> Unit, onUse24h: (Boolean) -> Unit, onOpenSub: (SettingsSubPage) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 18.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        GlassCard(p, Modifier.fillMaxWidth(), radius = 24) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(54.dp).clip(RoundedCornerShape(16.dp)).background(GLASS_PRIMARY.copy(alpha = 0.25f)).border(1.dp, GLASS_PRIMARY.copy(alpha = 0.55f), RoundedCornerShape(16.dp)), Alignment.Center) {
                    Text("WP", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(DEV_NAME, color = p.textMain, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (isArabic) "مطور" else "Developer", color = p.textSub, fontSize = 12.5.sp)
                }
                Box(Modifier.clip(RoundedCornerShape(14.dp)).background(p.chipBg).border(0.85.dp, p.chipBorder, RoundedCornerShape(14.dp)).clickable { onOpenSub(SettingsSubPage.DEVELOPER) }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text("View", color = if (p.isDark) GLASS_SECONDARY else GLASS_PRIMARY, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        GlassCard(p, Modifier.fillMaxWidth(), radius = 26) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                SettingsRow(p, if (isArabic) "لغة" else "Language") { GlassSegmentedPill(p, "عربي", "إنجليزي", isArabic, onArabic) }
                RowDivider(p)
                SettingsRow(p, if (isArabic) "مظهر" else "Theme") { GlassSegmentedPill(p, if (isArabic) "دارك" else "Dark", if (isArabic) "فاتح" else "Light", isDark, onDark) }
                RowDivider(p)
                SettingsRow(p, if (isArabic) "الصلاة" else "Prayer", { onOpenSub(SettingsSubPage.PRAYER) }) { GlassArrowButton(p) { onOpenSub(SettingsSubPage.PRAYER) } }
                RowDivider(p)
                SettingsRow(p, if (isArabic) "التاريخ الهجري" else "Hijri Date", { onOpenSub(SettingsSubPage.HIJRI) }) { GlassArrowButton(p) { onOpenSub(SettingsSubPage.HIJRI) } }
                RowDivider(p)
                SettingsRow(p, if (isArabic) "نظام الوقت" else "Time Format") { GlassSegmentedPill(p, "24", "12", use24h, onUse24h) }
                RowDivider(p)
                SettingsRow(p, if (isArabic) "الأذونات" else "Permissions", { onOpenSub(SettingsSubPage.PERMISSIONS) }) { GlassArrowButton(p) { onOpenSub(SettingsSubPage.PERMISSIONS) } }
                RowDivider(p)
                SettingsRow(p, if (isArabic) "إعدادات ويدجت القفل" else "Lock Widget Settings", { onOpenSub(SettingsSubPage.LOCK_WIDGETS) }) { GlassArrowButton(p) { onOpenSub(SettingsSubPage.LOCK_WIDGETS) } }
            }
        }
        Spacer(Modifier.height(104.dp)); Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun SettingsRow(p: GlassPalette, title: String, onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().let { if (onClick != null) it.clickable { onClick() } else it }.padding(vertical = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Text(title, color = p.textMain, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        trailing()
    }
}

@Composable
private fun RowDivider(p: GlassPalette) = Box(Modifier.fillMaxWidth().height(0.7.dp).background(p.chipBorder.copy(alpha = 0.45f)))

@Composable
private fun PrayerSettingsPage(p: GlassPalette, isArabic: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    var cityText by remember { mutableStateOf("") }
    var savedCity by remember { mutableStateOf(WidgfyPrefs.getCity(context)) }
    var savedCoords by remember { mutableStateOf(String.format(Locale.ENGLISH, "%.4f, %.4f", WidgfyPrefs.getLat(context), WidgfyPrefs.getLon(context))) }
    var method by remember { mutableIntStateOf(WidgfyPrefs.getCalcMethod(context)) }
    var hanafi by remember { mutableStateOf(WidgfyPrefs.isAsrHanafi(context)) }

    fun updateLocUi() {
        savedCity = WidgfyPrefs.getCity(context)
        savedCoords = String.format(Locale.ENGLISH, "%.4f, %.4f", WidgfyPrefs.getLat(context), WidgfyPrefs.getLon(context))
        LockPrayerScheduler.refreshAll(context, forceWeather = true)
    }
    fun grabGps() {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val loc = lm.getProviders(true).asSequence().mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        if (loc != null) { WidgfyPrefs.setLocation(context, if (isArabic) "موقعي الحالي" else "Current Location", loc.latitude, loc.longitude); updateLocUi(); Toast.makeText(context, if (isArabic) "تم حفظ موقعك الحالي وتحديث الطقس والصلاة" else "Location updated", Toast.LENGTH_SHORT).show() }
        else Toast.makeText(context, if (isArabic) "شغّل GPS أو ابحث باسم المدينة" else "Enable GPS or search city", Toast.LENGTH_LONG).show()
    }
    val locPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { if (it.values.any { g -> g }) grabGps() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(18.dp)) {
        GlassSubHeader(p, if (isArabic) "إعدادات الصلاة والمكان" else "Prayer & Location", onBack)
        GlassCard(p, Modifier.fillMaxWidth(), radius = 24) {
            Column(Modifier.padding(16.dp)) {
                Text(if (isArabic) "الموقع الحالي: $savedCity" else "Current: $savedCity", color = p.textMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(savedCoords, color = p.textSub, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = cityText, onValueChange = { cityText = it }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                    placeholder = { Text(if (isArabic) "اكتب اسم المدينة (القاهرة، مكة...)" else "City name", color = p.textMuted) },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = p.textMain, unfocusedTextColor = p.textMain, focusedBorderColor = GLASS_PRIMARY, unfocusedBorderColor = p.chipBorder)
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val q = cityText.trim(); if (q.isEmpty()) return@Button
                            thread {
                                var conn: HttpURLConnection? = null
                                try {
                                    conn = (URL("https://geocoding-api.open-meteo.com/v1/search?name=" + URLEncoder.encode(q, "UTF-8") + "&count=1&language=ar&format=json").openConnection() as HttpURLConnection).apply { connectTimeout = 10_000; readTimeout = 12_000 }
                                    val first = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).optJSONArray("results")?.optJSONObject(0)
                                    (context as? Activity)?.runOnUiThread {
                                        if (first != null) { WidgfyPrefs.setLocation(context, first.optString("name", q), first.getDouble("latitude"), first.getDouble("longitude")); updateLocUi(); Toast.makeText(context, "تم الحفظ وتحديث الطقس والصلاة", Toast.LENGTH_SHORT).show() }
                                        else Toast.makeText(context, "لم يتم العثور على المدينة", Toast.LENGTH_SHORT).show()
                                    }
                                } catch (_: Exception) { (context as? Activity)?.runOnUiThread { Toast.makeText(context, "تعذّر البحث", Toast.LENGTH_SHORT).show() } }
                                finally { conn?.disconnect() }
                            }
                        },
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = GLASS_PRIMARY)
                    ) { Text(if (isArabic) "بحث وحفظ" else "Search", color = Color.White) }
                    OutlinedButton(
                        onClick = { if (context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) grabGps() else locPerm.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)) },
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)
                    ) { Text("GPS", color = p.textMain) }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        GlassCard(p, Modifier.fillMaxWidth(), radius = 24) {
            Column(Modifier.padding(16.dp)) {
                Text(if (isArabic) "طريقة الحساب" else "Calculation Method", color = p.textMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                WidgfyPrefs.METHOD_OPTIONS.forEach { (id, lbl) ->
                    val sel = method == id
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (sel) GLASS_PRIMARY.copy(alpha = 0.20f) else Color.Transparent).clickable { method = id; WidgfyPrefs.setCalcMethod(context, id); LockPrayerScheduler.refreshAll(context) }.padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Text(lbl, color = p.textMain, fontSize = 13.5.sp)
                        if (sel) Text("✓", color = GLASS_PRIMARY, fontWeight = FontWeight.Bold)
                    }
                }
                RowDivider(p)
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(if (isArabic) "المذهب الحنفي لصلاة العصر" else "Hanafi Asr", color = p.textMain, fontSize = 14.sp)
                    Switch(checked = hanafi, onCheckedChange = { hanafi = it; WidgfyPrefs.setAsrHanafi(context, it); LockPrayerScheduler.refreshAll(context) })
                }
            }
        }
    }
}

@Composable
private fun HijriSettingsPage(p: GlassPalette, isArabic: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    var offset by remember { mutableIntStateOf(WidgfyPrefs.getHijriOffset(context)) }
    val preview = remember(offset) { PrayerCalculator.formatHijriToday(context) }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(18.dp)) {
        GlassSubHeader(p, if (isArabic) "التاريخ الهجري" else "Hijri Date", onBack)
        GlassCard(p, Modifier.fillMaxWidth(), radius = 26) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(preview, color = p.textMain, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                GlassStepperSlider(p, if (isArabic) "تقديم / تأخير اليوم الهجري" else "Hijri Day Offset", if (offset > 0) "+$offset" else "$offset", offset.toFloat(), -2f..2f, 1f) {
                    offset = it.roundToInt(); WidgfyPrefs.setHijriOffset(context, offset); LockPrayerScheduler.refreshAll(context)
                }
            }
        }
    }
}

@SuppressLint("BatteryLife")
@Composable
private fun PermissionsPage(p: GlassPalette, isArabic: Boolean, resumeTick: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    var localTick by remember { mutableIntStateOf(0) }
    val locPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { localTick++ }
    val locOk = remember(resumeTick, localTick) { context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED || context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED }
    val batOk = remember(resumeTick, localTick) { (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(context.packageName) }
    val alarmOk = remember(resumeTick, localTick) { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms() else true }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(18.dp)) {
        GlassSubHeader(p, if (isArabic) "الأذونات" else "Permissions", onBack)
        GlassCard(p, Modifier.fillMaxWidth(), radius = 26) {
            Column(Modifier.padding(16.dp)) {
                PermItem(p, if (isArabic) "إذن الموقع الجغرافي" else "Location", locOk, isArabic) { locPerm.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)) }
                RowDivider(p)
                PermItem(p, if (isArabic) "استثناء توفير البطارية" else "Battery Exemption", batOk, isArabic) { runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))) }.onFailure { runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } } }
                RowDivider(p)
                PermItem(p, if (isArabic) "التحديث الدقيق عند منتصف الليل" else "Exact Midnight Alarm", alarmOk, isArabic) { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) } }
            }
        }
    }
}

@Composable
private fun PermItem(p: GlassPalette, title: String, granted: Boolean, isArabic: Boolean, onRequest: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = p.textMain, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            Text(if (granted) (if (isArabic) "مفعّل ✓" else "Granted ✓") else (if (isArabic) "غير مفعّل ✕" else "Not granted ✕"), color = if (granted) Color(0xFF4ADE80) else Color(0xFFFBBF24), fontSize = 12.sp)
        }
        Button(onClick = onRequest, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = GLASS_PRIMARY)) { Text(if (isArabic) "تفعيل" else "Allow", color = Color.White, fontSize = 12.sp) }
    }
}

@Composable
private fun LockWidgetsSettingsPage(p: GlassPalette, isArabic: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    var followClock by remember { mutableStateOf(WidgfyPrefs.isLockFollowClockColor(context)) }
    var textSize by remember { mutableFloatStateOf(WidgfyPrefs.getLockTextSizeSp(context)) }
    var lineGap by remember { mutableFloatStateOf(WidgfyPrefs.getLockLineGapDp(context)) }
    var dotGap by remember { mutableFloatStateOf(WidgfyPrefs.getLockDotGapDp(context)) }
    var dotOn by remember { mutableStateOf(WidgfyPrefs.isLockDotEnabled(context)) }
    var shadowOn by remember { mutableStateOf(WidgfyPrefs.isLockShadow(context)) }
    var arDigits by remember { mutableStateOf(WidgfyPrefs.isArabicDigits(context)) }
    var fontChoice by remember { mutableStateOf(WidgfyPrefs.getFontChoice(context)) }
    var customFontName by remember { mutableStateOf(WidgfyPrefs.getCustomFontName(context)) }
    var textColor by remember { mutableIntStateOf(WidgfyPrefs.getLockTextColor(context)) }
    var shortcut1 by remember { mutableStateOf(WidgfyPrefs.getLockShortcut(context, 1)) }
    var shortcut2 by remember { mutableStateOf(WidgfyPrefs.getLockShortcut(context, 2)) }
    var previewVer by remember { mutableIntStateOf(0) }
    fun commitUpdate(forceWeather: Boolean = false) { previewVer++; LockPrayerScheduler.refreshAll(context, forceWeather) }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val name = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "custom.ttf"
        val dest = WidgfyPrefs.customFontFile(context); val tmp = File(context.filesDir, "tmp_font.ttf")
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { i -> FileOutputStream(tmp).use { o -> i.copyTo(o) } } ?: error("err")
            Typeface.createFromFile(tmp)
            if (dest.exists()) dest.delete(); if (!tmp.renameTo(dest)) { tmp.copyTo(dest, true); tmp.delete() }
            WidgfyPrefs.setCustomFontName(context, name); WidgfyPrefs.setFontChoice(context, "custom")
            customFontName = name; fontChoice = "custom"; commitUpdate()
            Toast.makeText(context, "تم تطبيق الخط: $name", Toast.LENGTH_SHORT).show()
        }.onFailure { if (tmp.exists()) tmp.delete(); Toast.makeText(context, "ملف الخط غير صالح", Toast.LENGTH_LONG).show() }
    }

    val morningBmp = remember(previewVer) { LockPrayerRenderer.render(context, LockPrayerRenderer.morningRows(context)).asImageBitmap() }
    val eveningBmp = remember(previewVer) { LockPrayerRenderer.render(context, LockPrayerRenderer.eveningRows(context)).asImageBitmap() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(18.dp)) {
        GlassSubHeader(p, if (isArabic) "إعدادات ويدجت القفل" else "Lock Widget Settings", onBack)

        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(GLASS_PRIMARY.copy(alpha = if (followClock) 0.18f else 0.07f)).border(1.dp, if (followClock) GLASS_PRIMARY.copy(alpha = 0.65f) else p.chipBorder, RoundedCornerShape(22.dp)).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (isArabic) "تغيير اللون تلقائياً مع ساعة القفل" else "Sync Color with Lock Clock", color = p.textMain, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                    Text(if (isArabic) "يتبع لون الساعة تلقائياً في One UI" else "Adapts automatically to One UI clock color", color = p.textSub, fontSize = 11.5.sp)
                }
                Switch(checked = followClock, onCheckedChange = { followClock = it; WidgfyPrefs.setLockFollowClockColor(context, it); commitUpdate() })
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard(p, Modifier.fillMaxWidth(), radius = 24) {
            Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (isArabic) "معاينة مباشرة (نص شفاف — الشيب من One UI)" else "Live transparent preview", color = p.textSub, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFF141B26)).padding(horizontal = 8.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(28.dp)).background(Color(0x28FFFFFF)).padding(4.dp), Alignment.Center) { Image(eveningBmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                    Box(Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(28.dp)).background(Color(0x28FFFFFF)).padding(4.dp), Alignment.Center) { Image(morningBmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard(p, Modifier.fillMaxWidth(), radius = 24) {
            Column(Modifier.padding(16.dp)) {
                Text(if (isArabic) "الاختصارات السريعة لشاشة القفل (1×1)" else "Lock Quick Shortcuts (1x1)", color = p.textMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Text(if (isArabic) "اختصار سريع 1" else "Quick Shortcut 1", color = p.textSub, fontSize = 12.5.sp)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LockShortcutKind.values().forEach { sc ->
                        val sel = shortcut1 == sc
                        Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (sel) GLASS_PRIMARY else p.chipBg).border(0.85.dp, if (sel) GLASS_PRIMARY else p.chipBorder, RoundedCornerShape(14.dp)).clickable { shortcut1 = sc; WidgfyPrefs.setLockShortcut(context, 1, sc); commitUpdate() }.padding(horizontal = 12.dp, vertical = 7.dp)) {
                            Text(if (isArabic) sc.labelAr else sc.labelEn, color = if (sel) Color.White else p.textMain, fontSize = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(if (isArabic) "اختصار سريع 2" else "Quick Shortcut 2", color = p.textSub, fontSize = 12.5.sp)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LockShortcutKind.values().forEach { sc ->
                        val sel = shortcut2 == sc
                        Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (sel) GLASS_PRIMARY else p.chipBg).border(0.85.dp, if (sel) GLASS_PRIMARY else p.chipBorder, RoundedCornerShape(14.dp)).clickable { shortcut2 = sc; WidgfyPrefs.setLockShortcut(context, 2, sc); commitUpdate() }.padding(horizontal = 12.dp, vertical = 7.dp)) {
                            Text(if (isArabic) sc.labelAr else sc.labelEn, color = if (sel) Color.White else p.textMain, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard(p, Modifier.fillMaxWidth(), radius = 24) {
            Column(Modifier.padding(16.dp)) {
                GlassStepperSlider(p, if (isArabic) "حجم الخط" else "Font Size", String.format(Locale.ENGLISH, "%.1f sp", textSize), textSize, 9f..16f, 0.5f) { textSize = it; WidgfyPrefs.setLockTextSizeSp(context, it); commitUpdate() }
                GlassStepperSlider(p, if (isArabic) "المسافة بين السطور" else "Line Spacing", String.format(Locale.ENGLISH, "%.1f dp", lineGap), lineGap, 0f..6f, 0.5f) { lineGap = it; WidgfyPrefs.setLockLineGapDp(context, it); commitUpdate() }
                GlassStepperSlider(p, if (isArabic) "المسافة حول النقطة" else "Dot Spacing", String.format(Locale.ENGLISH, "%.1f dp", dotGap), dotGap, 2f..12f, 0.5f) { dotGap = it; WidgfyPrefs.setLockDotGapDp(context, it); commitUpdate() }
                RowDivider(p)
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(if (isArabic) "إظهار النقطة الفاصلة ( • )" else "Show Bullet Dot", color = p.textMain, fontSize = 14.sp); Switch(checked = dotOn, onCheckedChange = { dotOn = it; WidgfyPrefs.setLockDotEnabled(context, it); commitUpdate() }) }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(if (isArabic) "أرقام عربية (٠٤:٣٥)" else "Arabic Digits", color = p.textMain, fontSize = 14.sp); Switch(checked = arDigits, onCheckedChange = { arDigits = it; WidgfyPrefs.setArabicDigits(context, it); commitUpdate() }) }
                if (!followClock) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text(if (isArabic) "ظل خفيف للنص" else "Text Shadow", color = p.textMain, fontSize = 14.sp); Switch(checked = shadowOn, onCheckedChange = { shadowOn = it; WidgfyPrefs.setLockShadow(context, it); commitUpdate() }) }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        GlassCard(p, Modifier.fillMaxWidth(), radius = 24) {
            Column(Modifier.padding(16.dp)) {
                Text(if (isArabic) "الخط" else "Font", color = p.textMain, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgfyPrefs.FONT_OPTIONS.forEach { (id, lbl) ->
                        val sel = fontChoice == id
                        Box(Modifier.clip(RoundedCornerShape(14.dp)).background(if (sel) GLASS_PRIMARY else p.chipBg).border(0.85.dp, if (sel) GLASS_PRIMARY else p.chipBorder, RoundedCornerShape(14.dp)).clickable {
                            if (id == "custom" && !WidgfyPrefs.customFontFile(context).exists()) fontPicker.launch(arrayOf("*/*"))
                            else { fontChoice = id; WidgfyPrefs.setFontChoice(context, id); commitUpdate() }
                        }.padding(horizontal = 12.dp, vertical = 8.dp)) { Text(lbl, color = if (sel) Color.White else p.textMain, fontSize = 12.sp) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { fontPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Text(if (customFontName.isNotEmpty()) "${if (isArabic) "تغيير الخط المخصص:" else "Custom font:"} $customFontName" else if (isArabic) "استيراد ملف خط (.ttf / .otf)" else "Import font (.ttf / .otf)", color = p.textMain, fontSize = 12.5.sp)
                }
                if (!followClock) {
                    Spacer(Modifier.height(14.dp))
                    Text(if (isArabic) "لون النص اليدوي" else "Manual Text Color", color = p.textMain, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WidgfyPrefs.TEXT_SWATCHES.forEach { c ->
                            val sel = textColor == c
                            Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c)).border(if (sel) 2.5.dp else 1.dp, if (sel) GLASS_PRIMARY else p.chipBorder, CircleShape).clickable { textColor = c; WidgfyPrefs.setLockTextColor(context, c); commitUpdate() })
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(onClick = { commitUpdate(forceWeather = true); Toast.makeText(context, if (isArabic) "تم تحديث كل ويدجتات شاشة القفل والطقس" else "Refreshed all lock widgets", Toast.LENGTH_SHORT).show() }, modifier = Modifier.fillMaxWidth().height(46.dp), shape = RoundedCornerShape(18.dp), colors = ButtonDefaults.buttonColors(containerColor = GLASS_PRIMARY)) {
                    Text(if (isArabic) "تحديث كل ويدجتات القفل والطقس الآن" else "Refresh All Lock Widgets & Weather", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DeveloperPage(p: GlassPalette, isArabic: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(18.dp)) {
        GlassSubHeader(p, if (isArabic) "بيانات المطور" else "Developer", onBack)
        GlassCard(p, Modifier.fillMaxWidth(), radius = 26) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(84.dp).clip(CircleShape).background(GLASS_PRIMARY.copy(alpha = 0.28f)).border(2.dp, GLASS_PRIMARY, CircleShape), Alignment.Center) { Text("WP", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(12.dp))
                Text(DEV_NAME, color = p.textMain, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("Widgfy Pro • Basha tech", color = if (p.isDark) GLASS_SECONDARY else GLASS_PRIMARY, fontSize = 13.sp)
                Spacer(Modifier.height(18.dp))
                Button(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DEV_CHANNEL_URL))) } }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(22.dp), colors = ButtonDefaults.buttonColors(containerColor = GLASS_PRIMARY)) {
                    Text(if (isArabic) "فتح قناة التيليجرام ↗" else "Open Telegram Channel ↗", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
