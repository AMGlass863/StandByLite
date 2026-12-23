package app.standbylite.widgets

import app.standbylite.ui.Text
import app.standbylite.ui.Fit
import android.app.AlarmManager
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.LocalSettings
import app.standbylite.core.StandbyWidget
import app.standbylite.core.rememberMinuteTick
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

// ---------------------------------------------------------------- Flip clock
object FlipClockWidget : StandbyWidget {
    override val id = "flip_clock"
    override val title = "Flip clock"
    override val category = "Clocks"

    @Composable
    override fun Content(modifier: Modifier) {
        val s = LocalSettings.current
        val tick by rememberMinuteTick()
        val time = remember(tick) { LocalTime.now() }
        val h = if (s.use24h.value) time.hour else (time.hour % 12).let { if (it == 0) 12 else it }
        BoxWithConstraints(modifier.padding(12.dp)) {
            val fs = minOf(maxHeight.value * 0.5f, maxWidth.value * 0.3f)
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FlipCard("%02d".format(h), fs, Modifier.weight(1f).fillMaxHeight())
                FlipCard("%02d".format(time.minute), fs, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun FlipCard(text: String, fontPx: Float, modifier: Modifier) {
    val th = app.standbylite.core.LocalTabTheme.current
    Box(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (th.customCard) th.card else Color(0xFF161616))
            .drawWithContent {
                drawContent()
            },
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (th.customFont) th.fg else Color(0xFFB0B0B0), fontSize = fontPx.sp, fontWeight = fw(FontWeight.Bold), fontFamily = ff(FontWeight.Bold), maxLines = 1)
    }
}

// ------------------------------------------------------------------ Calendar
object CalendarWidget : StandbyWidget {
    override val id = "calendar"
    override val title = "Calendar"
    override val category = "Utility"

    @Composable
    override fun Content(modifier: Modifier) {
        BoxWithConstraints(modifier.fillMaxSize()) {
            if (maxHeight < 230.dp) Week() else Full(Modifier.fillMaxSize())
        }
    }

    /** Small slot: only one week (the current one; < > move by week). */
    @Composable
    private fun Week() {
        val s = LocalSettings.current
        val tick by rememberMinuteTick()
        val today = remember(tick) { LocalDate.now() }
        var offset by remember { mutableIntStateOf(0) }
        val start = today.minusDays(((today.dayOfWeek.value - s.weekStart.value + 7) % 7).toLong()).plusWeeks(offset.toLong())
        val mid = start.plusDays(if (offset == 0) ((today.toEpochDay() - start.toEpochDay())) else 3L)
        Fit(340, 150) {
            Column(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(mid.month.getDisplayName(JTextStyle.FULL, Locale.getDefault()).uppercase() + " " + mid.year,
                        Modifier.weight(1f), color = Accent, fontSize = 20.sp, fontWeight = fw(FontWeight.Bold), fontFamily = ff(FontWeight.Bold))
                    TextButton(onClick = { offset-- }) { Text("<") }
                    TextButton(onClick = { offset++ }) { Text(">") }
                }
                Row(Modifier.fillMaxWidth()) {
                    for (i in 0..6) {
                        val day = start.plusDays(i.toLong())
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(day.dayOfWeek.getDisplayName(JTextStyle.NARROW, Locale.getDefault()), color = Dim, fontSize = 15.sp)
                            Spacer(Modifier.height(6.dp))
                            Box(Modifier.size(36.dp).background(if (day == today) Accent else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                                Text("${day.dayOfMonth}", color = if (day == today) Color.Black else Fg, fontSize = 17.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Full(modifier: Modifier) {
        val s = LocalSettings.current
        val tick by rememberMinuteTick()
        val today = remember(tick) { LocalDate.now() }
        var offset by remember { mutableIntStateOf(0) }
        val ym = remember(today, offset) { YearMonth.from(today).plusMonths(offset.toLong()) }
        val lead = (ym.atDay(1).dayOfWeek.value - s.weekStart.value + 7) % 7
        val len = ym.lengthOfMonth()
        val rows = (lead + len + 6) / 7

        Column(modifier.padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    ym.month.getDisplayName(JTextStyle.FULL, Locale.getDefault()).uppercase() + " " + ym.year,
                    color = Accent, fontSize = 20.sp, fontWeight = fw(FontWeight.Bold), fontFamily = ff(FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { offset-- }) { Text("<") }
                TextButton(onClick = { offset++ }) { Text(">") }
            }
            Row(Modifier.fillMaxWidth()) {
                for (i in 0..6) {
                    val d = DayOfWeek.of((s.weekStart.value - 1 + i) % 7 + 1)
                    Text(
                        d.getDisplayName(JTextStyle.NARROW, Locale.getDefault()),
                        Modifier.weight(1f), textAlign = TextAlign.Center, color = Dim
                    )
                }
            }
            for (r in 0 until rows) {
                Row(Modifier.fillMaxWidth().weight(1f)) {
                    for (c in 0..6) {
                        val day = r * 7 + c - lead + 1
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                            if (day in 1..len) {
                                val isToday = ym.atDay(day) == today
                                Box(
                                    if (isToday) Modifier.size(34.dp).background(Accent, CircleShape) else Modifier.size(34.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("$day", color = if (isToday) Color.Black else Fg, fontSize = 15.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------------- Countdown
object CountdownWidget : StandbyWidget {
    override val id = "countdown"
    override val title = "Countdown"
    override val category = "Utility"

    @Composable
    override fun Content(modifier: Modifier) {
        val s = LocalSettings.current
        val ctx = LocalContext.current
        val tick by rememberMinuteTick()
        var target by remember { mutableLongStateOf(s.getLong("cd_target", 0L)) }
        val remaining = remember(tick, target) { target - System.currentTimeMillis() }

        val text = when {
            target == 0L -> "No date set"
            remaining <= 0 -> "Done"
            else -> {
                val d = remaining / 86_400_000L
                val h = (remaining / 3_600_000L) % 24
                val m = (remaining / 60_000L) % 60
                "${d}d ${h}h ${m}m"
            }
        }
        val dateText = if (target == 0L) "" else
            Instant.ofEpochMilli(target).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern(if (s.use24h.value) "d MMM yyyy, HH:mm" else "d MMM yyyy, h:mm a"))

        BoxWithConstraints(modifier.padding(16.dp)) {
            val fs = minOf(maxHeight.value * 0.22f, maxWidth.value * 0.14f)
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("COUNTDOWN", color = Dim, fontSize = 13.sp)
                Text(text, color = Fg, fontSize = fs.sp, fontWeight = fw(FontWeight.Bold), fontFamily = ff(FontWeight.Bold), maxLines = 1)
                if (dateText.isNotEmpty()) Text(dateText, color = Dim, fontSize = 14.sp)
                Spacer(Modifier.height(14.dp))
                OutlinedButton(onClick = {
                    pickDateTime(ctx, s.use24h.value) { ms -> target = ms; s.putLong("cd_target", ms) }
                }) { Text(if (target == 0L) "Set date" else "Change") }
            }
        }
    }
}

private fun pickDateTime(ctx: Context, is24h: Boolean, onPicked: (Long) -> Unit) {
    val now = LocalDate.now()
    DatePickerDialog(ctx, { _, y, m, d ->
        TimePickerDialog(ctx, { _, hh, mm ->
            val ms = LocalDateTime.of(y, m + 1, d, hh, mm).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            onPicked(ms)
        }, 9, 0, is24h).show()
    }, now.year, now.monthValue - 1, now.dayOfMonth).show()
}

// --------------------------------------------------------------------- Alarm
object AlarmWidget : StandbyWidget {
    override val id = "alarm"
    override val title = "Next alarm"
    override val category = "Utility"

    @Composable
    override fun Content(modifier: Modifier) {
        val s = LocalSettings.current
        val ctx = LocalContext.current
        val tick by rememberMinuteTick()
        val next = remember(tick) { ctx.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime }
        val label = if (next == null) "No alarm" else
            Instant.ofEpochMilli(next).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern(if (s.use24h.value) "EEE HH:mm" else "EEE h:mm a"))

        BoxWithConstraints(modifier.padding(16.dp)) {
            val fs = minOf(maxHeight.value * 0.2f, maxWidth.value * 0.14f)
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("NEXT ALARM", color = Dim, fontSize = 13.sp)
                Text(label, color = Fg, fontSize = fs.sp, fontWeight = fw(FontWeight.Bold), fontFamily = ff(FontWeight.Bold), maxLines = 1)
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { launch(ctx, Intent(AlarmClock.ACTION_SHOW_ALARMS)) }) { Text("Alarms") }
                    Button(onClick = { launch(ctx, Intent(AlarmClock.ACTION_SET_ALARM)) }) { Text("New") }
                }
            }
        }
    }

    private fun launch(ctx: Context, i: Intent) {
        try { ctx.startActivity(i) } catch (_: Exception) { }
    }
}
