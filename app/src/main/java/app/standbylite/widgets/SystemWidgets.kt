package app.standbylite.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.LocalSettings
import app.standbylite.core.StandbyWidget
import app.standbylite.core.rememberBattery

// ------------------------------------------------------------------- Battery
object BatteryWidget : StandbyWidget {
    override val id = "battery"
    override val title = "Battery"
    override val category = "Utility"

    @Composable
    override fun Content(modifier: Modifier) {
        val s = LocalSettings.current
        val b by rememberBattery()
        val temp = if (s.fahrenheit.value) "%.0f°F".format(b.tempC * 9f / 5f + 32f) else "%.0f°C".format(b.tempC)
        val green = Color(0xFF4CAF7A)

        BoxWithConstraints(modifier.padding(20.dp)) {
            val fs = minOf(maxHeight.value * 0.35f, maxWidth.value * 0.25f)
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.Start) {
                Text("BATTERY", color = Dim, fontSize = 13.sp)
                Text("${b.percent}%", color = Fg, fontSize = fs.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(Color(0xFF222222))) {
                    Box(
                        Modifier.fillMaxHeight()
                            .fillMaxWidth(b.percent / 100f)
                            .background(if (b.percent <= 15 && !b.charging) Color(0xFFE57373) else green)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    (if (b.charging) "Charging" else "On battery") + "  ·  " + temp,
                    color = Dim, fontSize = 15.sp
                )
            }
        }
    }
}
