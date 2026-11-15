package app.standbylite.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.LocalSettings

private val Fg = Color(0xFFE8EAED)
private val Dim = Color(0xFF9AA0A6)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val s = LocalSettings.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("< Back") }
            Text("Settings", color = Fg, fontSize = 22.sp)
        }

        SwitchRow("Keep screen on", "Stops the screen from timing out while the app is open", s.keepScreenOn, s::updateKeepScreenOn)
        SwitchRow("24-hour time", "Used by clock and alarm widgets", s.use24h, s::updateUse24h)
        SwitchRow("Temperature in Fahrenheit", "Battery widget", s.fahrenheit, s::updateFahrenheit)

        ChoiceRow("Orientation", listOf("Landscape", "Portrait", "Auto"), s.orientation) { s.updateOrientation(it) }

        ChoiceRow("Slots on screen", listOf("1", "2", "3"), s.slotCount - 1) { s.updateSlotCount(it + 1) }

        val weekValues = listOf(6, 7, 1)
        ChoiceRow("Start of the week", listOf("Saturday", "Sunday", "Monday"), weekValues.indexOf(s.weekStart).coerceAtLeast(0)) {
            s.updateWeekStart(weekValues[it])
        }

        val sleepValues = listOf(0, 5, 10, 20, 30, 60)
        ChoiceRow(
            "Black screen after (no touch)",
            listOf("Never", "5 min", "10 min", "20 min", "30 min", "60 min"),
            sleepValues.indexOf(s.sleepMinutes).coerceAtLeast(0)
        ) { s.updateSleepMinutes(sleepValues[it]) }

        Text("Tip: long-press any slot to change its widget.", color = Dim, fontSize = 13.sp)
    }
}

@Composable
private fun SwitchRow(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Fg, fontSize = 17.sp)
            Text(sub, color = Dim, fontSize = 13.sp)
        }
        Switch(checked = value, onCheckedChange = onChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChoiceRow(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, color = Fg, fontSize = 17.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { i, label ->
                FilterChip(selected = i == selected, onClick = { onSelect(i) }, label = { Text(label) })
            }
        }
    }
}
