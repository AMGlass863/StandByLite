package app.standbylite.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.ui.platform.LocalContext
import app.standbylite.core.History
import app.standbylite.widgets.StopwatchStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.LocalSettings
import app.standbylite.widgets.Dim
import app.standbylite.widgets.Fg

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val s = LocalSettings.current
    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .blockTouches()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("< Back") }
            Text("Settings", color = Fg, fontSize = 22.sp)
        }

        SwitchRow("Keep screen on", "Stops the screen from timing out while the app is open", s.keepScreenOn)
        SwitchRow("24-hour time", "Used by clock and alarm widgets", s.use24h)
        SwitchRow("Temperature in Fahrenheit", "Battery widget", s.fahrenheit)

        SettingTitle("Orientation")
        ChipRow(listOf("Landscape", "Portrait", "Auto"), s.orientation.value) { s.orientation.set(it) }

        SettingTitle("Start of the week")
        val weekValues = listOf(6, 7, 1)
        ChipRow(listOf("Saturday", "Sunday", "Monday"), weekValues.indexOf(s.weekStart.value).coerceAtLeast(0)) {
            s.weekStart.set(weekValues[it])
        }

        SwitchRow(
            "Show over lock screen",
            "When the screen is switched on while locked, the app shows first. Press Back to reach the lock screen. The phone stays locked.",
            s.showOverLock
        )

        // ---- system bars
        SwitchRow(
            "Show notification bar",
            "Off: the top status bar is hidden again if the phone shows it (for example after a volume change).",
            s.showStatusBar
        )
        SwitchRow(
            "Show action bar",
            "Off: the bottom navigation bar is hidden again if the phone shows it (for example after a volume change).",
            s.showNavBar
        )

        // ---- Advanced Burn-In Protection
        SwitchRow(
            "Advanced Burn-In Protection",
            "Adds extra protection by dimming alternating pixels. May make the screen appear slightly darker. After some time without touch the brightness also goes down; touch the screen to bring it back.",
            s.burnIn
        )
        if (s.burnIn.value) {
            Text("Dimming Intensity", color = Dim, fontSize = 16.sp)
            PillSlider(s.burnInIntensity.value, { s.burnInIntensity.set(it) }, 0.05f..0.6f, Modifier.fillMaxWidth())
            Text("Lower brightness after (no touch)", color = Fg, fontSize = 16.sp)
            val dimValues = listOf(30, 60, 120, 300)
            ChipRow(
                listOf("30 s", "1 min", "2 min", "5 min"),
                dimValues.indexOf(s.burnInDimSeconds.value).coerceAtLeast(0)
            ) { s.burnInDimSeconds.set(dimValues[it]) }
            Text("Low brightness: " + Math.round(s.lowBrightness.value * 100) + "%", color = Fg, fontSize = 16.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillSlider(s.lowBrightness.value, { s.lowBrightness.set(it) }, 0.01f..0.5f, Modifier.weight(1f))
                OutlinedButton(onClick = { s.lowBrightness.reset() }) { Text("Reset") }
            }
            Text("How dark the screen becomes when the brightness goes down. 1% is the darkest.", color = Dim, fontSize = 13.sp)
        }

        SettingTitle("Black screen after (no touch)")
        val sleepValues = listOf(0, 5, 10, 20, 30, 60)
        ChipRow(
            listOf("Never", "5 min", "10 min", "20 min", "30 min", "60 min"),
            sleepValues.indexOf(s.sleepMinutes.value).coerceAtLeast(0)
        ) { s.sleepMinutes.set(sleepValues[it]) }

        SettingTitle("Chart history backup")
        val ctx = LocalContext.current
        val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                try {
                    ctx.contentResolver.takePersistableUriPermission(
                        uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    )
                } catch (_: Exception) { }
                s.putString("autosave_uri", uri.toString())
                s.putLong("autosave_last", 0L)
                s.autoSave.set(true)
                Toast.makeText(ctx, "Folder saved. The first file is written when the app is opened.", Toast.LENGTH_SHORT).show()
            } else if (s.getString("autosave_uri").isBlank()) {
                s.autoSave.set(false)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Auto save history", color = Fg, fontSize = 18.sp)
                Text("Saves the stopwatch history as a .txt file in a folder you choose", color = Dim, fontSize = 13.sp)
            }
            Switch(checked = s.autoSave.value, onCheckedChange = { on ->
                if (on) folderPicker.launch(null) else s.autoSave.set(false)
            })
        }
        if (s.autoSave.value) {
            Text("Folder: " + (Uri.parse(s.getString("autosave_uri")).lastPathSegment ?: "not chosen"), color = Dim, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { folderPicker.launch(null) }) { Text("Browse folder") }
                TextButton(onClick = {
                    val d = StopwatchStore.daily
                    Thread {
                        History.autoSaveIfDue(ctx.applicationContext, s, d, force = true)
                    }.start()
                    Toast.makeText(ctx, "Saving history file", Toast.LENGTH_SHORT).show()
                }) { Text("Save now") }
            }
            Text("Save every", color = Fg, fontSize = 16.sp)
            val dayValues = listOf(7, 14, 30)
            ChipRow(listOf("7 days", "14 days", "30 days"), dayValues.indexOf(s.autoSaveDays.value).coerceAtLeast(0)) {
                s.autoSaveDays.set(dayValues[it])
            }
        }

        Text("Tip: tap a widget to show the pencil (Layout, Yoga, Design, Border, Options, Help, Theme). Long-press a widget to edit its widgets. Swipe sideways to change tab.", color = Dim, fontSize = 13.sp)
    }
}

@Composable
private fun SettingTitle(text: String) {
    Text(text, color = Fg, fontSize = 18.sp)
}
