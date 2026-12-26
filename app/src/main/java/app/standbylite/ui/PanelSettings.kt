package app.standbylite.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.standbylite.PanelService
import app.standbylite.panelPrefs
import app.standbylite.widgets.Fg

@Composable
fun PanelSettings() {
    val ctx = LocalContext.current
    val p = remember { panelPrefs(ctx) }
    var on by remember { mutableStateOf(p.getBoolean("on", false)) }
    var float by remember { mutableStateOf(p.getBoolean("float", false)) }
    var size by remember { mutableFloatStateOf(p.getFloat("size", 1f)) }
    var alpha by remember { mutableFloatStateOf(p.getFloat("alpha", 0.8f)) }
    var fg by remember { mutableIntStateOf(p.getInt("fg", -1)) }
    var bg by remember { mutableIntStateOf(p.getInt("bg", 0xFF141414.toInt())) }
    var font by remember { mutableStateOf(p.getString("font", "").orEmpty()) }
    val fonts = remember { listOf("") + ctx.assets.list("fonts").orEmpty() }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { PanelService.refresh(ctx) }

    fun apply() {
        p.edit().putBoolean("on", on).putBoolean("float", float).putFloat("size", size)
            .putFloat("alpha", alpha).putInt("fg", fg).putInt("bg", bg).putString("font", font).apply()
        PanelService.refresh(ctx)
    }

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Notification panel", Modifier.weight(1f), color = Fg)
        Switch(on, {
            on = it; apply()
            if (it && Build.VERSION.SDK_INT >= 33) ask.launch("android.permission.POST_NOTIFICATIONS")
        })
    }
    if (!on) return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Floating timer", Modifier.weight(1f), color = Fg)
        Switch(float, {
            float = it; apply()
            if (it && !Settings.canDrawOverlays(ctx))
                ctx.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
        })
    }
    if (!float) return
    Text("Floating size", color = Fg)
    Slider(size, { size = it }, valueRange = 0.7f..1.3f, onValueChangeFinished = { apply() })
    Text("Floating background opacity", color = Fg)
    Slider(alpha, { alpha = it }, valueRange = 0.1f..1f, onValueChangeFinished = { apply() })
    Text("Text and icon color", color = Fg)
    Palette(listOf(0xFFFFFF, 0x000000, 0xFF5252, 0xFF9800, 0xFFEB3B, 0x69F0AE, 0x18FFFF, 0x448AFF, 0xE040FB, 0xFF80AB), fg) { fg = it; apply() }
    Text("Background color", color = Fg)
    Palette(listOf(0x141414, 0xFFFFFF, 0x37474F, 0x0D47A1, 0x1B5E20, 0x4A148C, 0x880E4F, 0x3E2723), bg) { bg = it; apply() }
    Row {
        TextButton(onClick = { font = fonts[(fonts.indexOf(font) + 1) % fonts.size]; apply() }) {
            Text("Font: " + font.substringBefore('.').ifEmpty { "Default" })
        }
    }
}

@Composable
private fun Palette(colors: List<Int>, selected: Int, pick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        colors.forEach { rgb ->
            val c = rgb or (0xFF shl 24)
            Box(
                Modifier.size(34.dp).background(Color(c), CircleShape)
                    .border(if (c == selected) 4.dp else 1.dp, if (c == selected) Color(0xFF64B5F6) else Color.Gray, CircleShape)
                    .clickable { pick(c) }
            )
        }
    }
}
