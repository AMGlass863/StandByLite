package app.standbylite.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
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
    var color by remember { mutableIntStateOf(p.getInt("color", 0)) }
    var font by remember { mutableStateOf(p.getString("font", "").orEmpty()) }
    val fonts = remember { listOf("") + ctx.assets.list("fonts").orEmpty() }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { PanelService.refresh(ctx) }

    fun apply() {
        p.edit().putBoolean("on", on).putBoolean("float", float).putFloat("size", size)
            .putFloat("alpha", alpha).putInt("color", color).putString("font", font).apply()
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
    Row {
        TextButton(onClick = { color = (color + 1) % 5; apply() }) {
            Text("Color: " + listOf("White", "Cyan", "Green", "Yellow", "Red")[color])
        }
        TextButton(onClick = { font = fonts[(fonts.indexOf(font) + 1) % fonts.size]; apply() }) {
            Text("Font: " + font.substringBefore('.').ifEmpty { "Default" })
        }
    }
}
