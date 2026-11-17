package app.standbylite.widgets

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.AppSettings
import app.standbylite.core.LocalSettings
import app.standbylite.core.StandbyWidget
import app.standbylite.core.rememberBattery
import app.standbylite.core.rememberMinuteTick
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private object BatteryMath {
    /** Percent with decimals, estimated from the charge counter (falls back to the whole number). */
    fun precise(ctx: Context, s: AppSettings, level: Int): Float {
        if (level <= 0) return level.toFloat()
        val bm = ctx.getSystemService(BatteryManager::class.java) ?: return level.toFloat()
        val counter = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER).toDouble()
        if (counter <= 0.0) return level.toFloat()
        val est = counter * 100.0 / level
        var n = s.getLong("bat_n", 0L)
        var mean = s.getString("bat_full").toDoubleOrNull() ?: est
        if (level >= 10 && (n == 0L || abs(est - mean) / mean < 0.2)) {
            n = minOf(n + 1, 400L)
            mean += (est - mean) / n
            s.putLong("bat_n", n)
            s.putString("bat_full", mean.toString())
        }
        val pct = counter / mean * 100.0
        return pct.coerceIn(level - 0.5, level + 0.5).toFloat()
    }

    /** Charging power in watts from the current now x voltage. */
    fun watts(ctx: Context, voltageMv: Int): Float {
        val bm = ctx.getSystemService(BatteryManager::class.java) ?: return 0f
        val raw = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        if (raw == Long.MIN_VALUE || raw == 0L) return 0f
        var cur = abs(raw).toDouble()
        if (cur < 20_000) cur *= 1000.0          // some phones report mA instead of uA
        return (cur / 1_000_000.0 * voltageMv / 1000.0).toFloat()
    }
}

// ------------------------------------------------------------------- Battery
/** Text size (sp) that lets `chars` characters fit into `maxW` dp and one line into `maxH` dp. */
private fun fitSp(chars: Int, maxW: Float, maxH: Float, lo: Float, hi: Float): Float =
    minOf(maxH * 0.8f, maxW / (chars.coerceAtLeast(1) * 0.58f)).coerceIn(lo, hi)

object BatteryWidget : StandbyWidget {
    override val id = "battery"
    override val title = "Battery"
    override val category = "Utility"

    @Composable
    override fun Content(modifier: Modifier) {
        val s = LocalSettings.current
        val ctx = LocalContext.current
        val b by rememberBattery()
        val tick by rememberMinuteTick()
        var precise by remember { mutableFloatStateOf(b.percent.toFloat()) }
        var watts by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(b, tick) {
            // the decimals are only needed (and only calculated) while charging
            if (b.charging) {
                precise = BatteryMath.precise(ctx, s, b.percent)
                watts = BatteryMath.watts(ctx, b.voltageMv)
            } else {
                precise = b.percent.toFloat()
                watts = 0f
            }
        }

        val low = b.percent <= 15 && !b.charging
        val bgTop = if (low) Color(0xFF6B2323) else Color(0xFF1D6B45)
        val bgBottom = if (low) Color(0xFF4A1818) else Color(0xFF16503A)
        val waveTop = if (low) Color(0xFFB87474) else Color(0xFF66A87E)
        val waveBottom = if (low) Color(0xFF5A2222) else Color(0xFF1A5A3C)

        val text = "%.2f".format(Locale.US, precise)
        // charging: 50.23%   not charging: 50%
        val whole = if (b.charging) text.substringBefore('.') else b.percent.toString()
        val dec: String? = if (b.charging) text.substringAfter('.') else null
        val temp = if (s.fahrenheit.value) "%.0f°F".format(b.tempC * 9f / 5f + 32f) else "%.0f°C".format(b.tempC)
        val power = if (watts >= 10f) "%.0f W".format(watts) else "%.1f W".format(watts)
        val state = if (b.charging) "Charging" else "On battery"

        BoxWithConstraints(modifier) {
            // everything is measured from the real size of the slot, so it fits 1, 2, 3 and 4 slot layouts
            val w = maxWidth.value
            val h = maxHeight.value
            val u = minOf(w, h)
            val pad = (u * 0.08f).coerceIn(5f, 22f)
            val innerW = (w - 2 * pad).coerceAtLeast(10f)
            val innerH = (h - 2 * pad).coerceAtLeast(10f)
            val chipSp = (u * 0.075f).coerceIn(9f, 15f)
            // short or wide slot: one single row
            val oneRow = innerH < 95f || w > h * 2.4f

            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.verticalGradient(listOf(bgTop, bgBottom)))
                val frac = (precise / 100f).coerceIn(0f, 1f)
                val baseY = size.height * (1f - frac)
                val amp = size.height * 0.025f
                val steps = 48
                val body = Path().apply {
                    moveTo(0f, baseY)
                    for (i in 1..steps) {
                        lineTo(size.width * i / steps, baseY + amp * sin(i * 2f * PI.toFloat() / steps))
                    }
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(body, Brush.verticalGradient(listOf(waveTop, waveBottom), startY = baseY, endY = size.height))
                val line = Path().apply {
                    moveTo(0f, baseY)
                    for (i in 1..steps) {
                        lineTo(size.width * i / steps, baseY + amp * sin(i * 2f * PI.toFloat() / steps))
                    }
                }
                drawPath(line, Color(0xFFD7F5E3), style = Stroke(width = 2.dp.toPx()))
            }

            if (oneRow) {
                // [icon] [ 50.23% ]  [ W ] [ temp ]
                val bigSp = fitSp(if (b.charging) 7 else 4, innerW * 0.62f, innerH, 14f, 56f)
                Row(
                    Modifier.fillMaxSize().padding(horizontal = pad.dp, vertical = (pad * 0.5f).dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (b.charging) Icons.Rounded.FlashOn else Icons.Rounded.BatteryStd,
                        contentDescription = null, tint = Color(0xFFC8F2DA),
                        modifier = Modifier.size((bigSp * 0.8f).coerceAtMost(innerH).dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(whole, color = Color.White, fontSize = bigSp.sp, fontWeight = fw(FontWeight.Bold), fontFamily = ff(FontWeight.Bold), maxLines = 1, softWrap = false)
                        Text(
                            (if (dec != null) ".$dec%" else "%"), color = Color(0xCCFFFFFF), fontSize = (bigSp * 0.45f).sp,
                            fontWeight = fw(FontWeight.SemiBold), fontFamily = ff(FontWeight.SemiBold), maxLines = 1, softWrap = false,
                            modifier = Modifier.padding(bottom = (bigSp * 0.08f).dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        if (b.charging && watts > 0f) Chip(power, chipSp)
                        Chip(temp, chipSp)
                    }
                }
            } else {
                val labelSp = (u * 0.085f).coerceIn(10f, 20f)
                val bigSp = fitSp(if (b.charging) 5 else 4, innerW, innerH * 0.5f, 18f, 100f)
                Column(Modifier.fillMaxSize().padding(pad.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (b.charging) Icons.Rounded.FlashOn else Icons.Rounded.BatteryStd,
                            contentDescription = null, tint = Color(0xFFC8F2DA), modifier = Modifier.size((labelSp * 1.3f).dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(state, color = Color(0xFFC8F2DA), fontSize = labelSp.sp, maxLines = 1, softWrap = false)
                    }
                    Column {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(whole, color = Color.White, fontSize = bigSp.sp, fontWeight = fw(FontWeight.Bold), fontFamily = ff(FontWeight.Bold), maxLines = 1, softWrap = false)
                            Text(
                                (if (dec != null) ".$dec%" else "%"), color = Color(0xCCFFFFFF), fontSize = (bigSp * 0.42f).sp,
                                fontWeight = fw(FontWeight.SemiBold), fontFamily = ff(FontWeight.SemiBold), maxLines = 1, softWrap = false,
                                modifier = Modifier.padding(bottom = (bigSp * 0.08f).dp)
                            )
                        }
                        Spacer(Modifier.height((u * 0.03f).coerceIn(3f, 10f).dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (b.charging && watts > 0f) Chip(power, chipSp)
                            Chip(temp, chipSp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String, sp: Float) {
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(Color(0x33FFFFFF))
            .padding(horizontal = (sp * 0.8f).dp, vertical = (sp * 0.3f).dp)
    ) { Text(text, color = Color(0xEEFFFFFF), fontSize = sp.sp, maxLines = 1, softWrap = false) }
}

// ------------------------------------------------------------------- RAM and storage
private class MemInfo(val total: Long, val used: Long)

private fun readRam(ctx: Context): MemInfo {
    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return MemInfo(0, 0)
    val mi = ActivityManager.MemoryInfo()
    am.getMemoryInfo(mi)
    return MemInfo(mi.totalMem, (mi.totalMem - mi.availMem).coerceAtLeast(0))
}

private fun readStorage(): MemInfo = try {
    val st = StatFs(Environment.getDataDirectory().path)
    val total = st.totalBytes
    MemInfo(total, (total - st.availableBytes).coerceAtLeast(0))
} catch (_: Throwable) { MemInfo(0, 0) }

private fun gb(bytes: Long): String {
    val g = bytes / 1_073_741_824.0
    return if (g >= 100) "%.0f".format(Locale.US, g) else "%.1f".format(Locale.US, g)
}

/** How much RAM and storage (ROM) is used and free. Two compact bars, so it also fits a 4 slot layout. */
object RamStorageWidget : StandbyWidget {
    override val id = "ram_storage"
    override val title = "RAM & Storage"
    override val category = "Utility"

    @Composable
    override fun Content(modifier: Modifier) {
        val ctx = LocalContext.current
        val tick by rememberMinuteTick()
        var ram by remember { mutableStateOf(MemInfo(0, 0)) }
        var rom by remember { mutableStateOf(MemInfo(0, 0)) }
        LaunchedEffect(tick) {
            ram = readRam(ctx)
            rom = readStorage()
        }
        BoxWithConstraints(modifier) {
            val pad = (minOf(maxWidth.value, maxHeight.value) * 0.07f).coerceIn(6f, 16f)
            val innerH = (maxHeight.value - 2 * pad).coerceAtLeast(20f)
            val rowH = innerH / 2f
            // roomy rows get a third line with the free amount, tight rows put it next to the name
            val roomy = rowH >= 62f
            val sp = (rowH * if (roomy) 0.2f else 0.3f).coerceIn(9f, 17f)
            Column(
                Modifier.fillMaxSize().padding(pad.dp),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                MemRow("RAM", Icons.Rounded.Memory, ram, sp, roomy)
                MemRow("Storage", Icons.Rounded.Storage, rom, sp, roomy)
            }
        }
    }
}

@Composable
private fun MemRow(name: String, icon: androidx.compose.ui.graphics.vector.ImageVector, m: MemInfo, sp: Float, roomy: Boolean) {
    val frac = if (m.total > 0) (m.used.toFloat() / m.total).coerceIn(0f, 1f) else 0f
    val fill = when {
        frac > 0.9f -> Color(0xFFE57373)
        frac > 0.75f -> Color(0xFFFFB74D)
        else -> Accent
    }
    val track = Dim.copy(alpha = 0.25f)
    val free = (m.total - m.used).coerceAtLeast(0)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy((sp * 0.3f).dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Fg, modifier = Modifier.size((sp * 1.25f).dp))
            Spacer(Modifier.width(5.dp))
            Text(name, color = Fg, fontSize = sp.sp, fontWeight = fw(FontWeight.Bold), fontFamily = ff(FontWeight.Bold), maxLines = 1, softWrap = false)
            if (!roomy) {
                Text("  " + gb(free) + " free", color = Dim, fontSize = (sp * 0.85f).sp, maxLines = 1, softWrap = false)
            }
            Spacer(Modifier.weight(1f))
            Text(gb(m.used) + " / " + gb(m.total) + " GB", color = Fg, fontSize = sp.sp, maxLines = 1, softWrap = false)
        }
        Canvas(Modifier.fillMaxWidth().height((sp * 0.7f).coerceAtLeast(6f).dp)) {
            val r = CornerRadius(size.height / 2f)
            drawRoundRect(track, size = size, cornerRadius = r)
            if (frac > 0f) drawRoundRect(fill, size = Size((size.width * frac).coerceAtLeast(size.height), size.height), cornerRadius = r)
        }
        if (roomy) {
            Row(Modifier.fillMaxWidth()) {
                Text(gb(free) + " GB free", color = Dim, fontSize = (sp * 0.9f).sp, maxLines = 1, softWrap = false)
                Spacer(Modifier.weight(1f))
                Text("${(frac * 100).toInt()}% used", color = Dim, fontSize = (sp * 0.9f).sp, maxLines = 1, softWrap = false)
            }
        }
    }
}
