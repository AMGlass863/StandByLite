package app.standbylite.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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

        SettingTitle("Black screen after (no touch)")
        val sleepValues = listOf(0, 5, 10, 20, 30, 60)
        ChipRow(
            listOf("Never", "5 min", "10 min", "20 min", "30 min", "60 min"),
            sleepValues.indexOf(s.sleepMinutes.value).coerceAtLeast(0)
        ) { s.sleepMinutes.set(sleepValues[it]) }

        Text("Tip: long-press any widget to open the edit panel (Layout, Yoga, Design, Border, Options).", color = Dim, fontSize = 13.sp)
    }
}

@Composable
private fun SettingTitle(text: String) {
    Text(text, color = Fg, fontSize = 18.sp)
}
