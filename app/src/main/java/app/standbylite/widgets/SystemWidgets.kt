package app.standbylite.widgets

import android.content.Context
import android.os.BatteryManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
            precise = BatteryMath.precise(ctx, s, b.percent)
            watts = if (b.charging) BatteryMath.watts(ctx, b.voltageMv) else 0f
        }

        val low = b.percent <= 15 && !b.charging
        val bgTop = if (low) Color(0xFF6B2323) else Color(0xFF1D6B45)
        val bgBottom = if (low) Color(0xFF4A1818) else Color(0xFF16503A)
        val waveTop = if (low) Color(0xFFB87474) else Color(0xFF66A87E)
        val waveBottom = if (low) Color(0xFF5A2222) else Color(0xFF1A5A3C)

        val text = "%.2f".format(Locale.US, precise)
        val whole = text.substringBefore('.')
        val dec = text.substringAfter('.')
        val temp = if (s.fahrenheit.value) "%.0f°F".format(b.tempC * 9f / 5f + 32f) else "%.0f°C".format(b.tempC)
        val power = if (watts >= 10f) "%.0f W".format(watts) else "%.1f W".format(watts)

        BoxWithConstraints(modifier) {
            // everything is sized from the smaller side, so it also fits in 3 and 4 widget layouts
            val u = minOf(maxWidth.value, maxHeight.value)
            val pad = (u * 0.07f).coerceIn(8f, 26f).dp
            val bigSp = minOf(u * 0.30f, maxWidth.value * 0.27f).coerceIn(22f, 110f)
            val labelSp = (u * 0.08f).coerceIn(11f, 22f)
            val chipSp = (u * 0.07f).coerceIn(10f, 17f)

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
                drawPath(line, Color(0xFFD7F5E3), style = Stroke(width = 2.5.dp.toPx()))
            }

            Column(Modifier.fillMaxSize().padding(pad), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (b.charging) Icons.Rounded.FlashOn else Icons.Rounded.BatteryStd,
                        contentDescription = null, tint = Color(0xFFC8F2DA), modifier = Modifier.size((labelSp * 1.3f).dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (b.charging) "Charging" else "On battery",
                        color = Color(0xFFC8F2DA), fontSize = labelSp.sp, maxLines = 1
                    )
                }
                Column {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(whole, color = Color.White, fontSize = bigSp.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            ".$dec%", color = Color(0xCCFFFFFF), fontSize = (bigSp * 0.42f).sp,
                            fontWeight = FontWeight.SemiBold, maxLines = 1,
                            modifier = Modifier.padding(bottom = (bigSp * 0.08f).dp)
                        )
                    }
                    Spacer(Modifier.height((u * 0.03f).coerceIn(4f, 12f).dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (b.charging && watts > 0f) Chip(power, chipSp)
                        Chip(temp, chipSp)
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
            .padding(horizontal = (sp * 0.9f).dp, vertical = (sp * 0.45f).dp)
    ) { Text(text, color = Color(0xEEFFFFFF), fontSize = sp.sp, maxLines = 1) }
}
