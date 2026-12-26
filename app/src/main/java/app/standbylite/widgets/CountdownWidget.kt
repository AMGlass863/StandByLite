package app.standbylite.widgets

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.*
import app.standbylite.ui.Fit
import app.standbylite.ui.Text
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val DAY = 86_400_000L

/** Countdown of ONE tab: a short timer (max 24h) and a calendar countdown. */
class CountdownState(private val s: AppSettings, tabId: Int) {
    private val k = "cd_t${tabId}_"
    var long by mutableStateOf(s.getLong(k + "mode") == 1L)
        private set
    var left by mutableLongStateOf(s.getLong(k + "left"))
        private set
    var endAt by mutableLongStateOf(s.getLong(k + "end"))
        private set
    // the first tab takes over the date saved by the old version
    var target by mutableLongStateOf(s.getLong(k + "target", if (tabId == 0) s.getLong("cd_target") else 0L))
        private set

    val running get() = endAt > 0L
    fun remaining() = if (running) maxOf(endAt - System.currentTimeMillis(), 0L) else left

    private fun save() {
        s.putLong(k + "mode", if (long) 1L else 0L)
        s.putLong(k + "left", left)
        s.putLong(k + "end", endAt)
        s.putLong(k + "target", target)
    }

    fun mode(isLong: Boolean) { long = isLong; save() }
    fun add(ms: Long) { left = (left + ms).coerceAtMost(DAY); save() }
    fun toggle() {
        if (running) { left = remaining(); endAt = 0L }
        else if (left > 0) endAt = System.currentTimeMillis() + left
        save()
    }
    fun resetShort() { left = 0L; endAt = 0L; save() }
    fun date(ms: Long) { target = ms; save() }
}

object CountdownStore {
    private val states = HashMap<Int, CountdownState>()
    fun get(s: AppSettings, tabId: Int) = states.getOrPut(tabId) { CountdownState(s, tabId) }
}

object CountdownWidget : StandbyWidget {
    override val id = "countdown"
    override val title = "Countdown"
    override val category = "Utility"

    @Composable
    override fun Content(modifier: Modifier) {
        val s = LocalSettings.current
        val tab = LocalTab.current?.id ?: 0
        val st = remember(tab) { CountdownStore.get(s, tab) }
        Fit(340, 230) {
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                Row {
                    TextButton(onClick = { st.mode(false) }) { Text("Timer", color = if (st.long) Dim else Accent) }
                    TextButton(onClick = { st.mode(true) }) { Text("Calendar", color = if (st.long) Accent else Dim) }
                }
                if (st.long) LongCountdown(st) else ShortCountdown(st)
            }
        }
    }

    @Composable
    private fun Big(text: String) =
        Text(text, color = Fg, fontSize = 40.sp, fontWeight = fw(FontWeight.Bold), fontFamily = ff(FontWeight.Bold), maxLines = 1)

    @Composable
    private fun ShortCountdown(st: CountdownState) {
        var shown by remember { mutableLongStateOf(st.remaining()) }
        LaunchedEffect(st, st.endAt, st.left) {
            shown = st.remaining()
            while (st.running && shown > 0) {
                delay(shown % 1000 + 2)
                shown = st.remaining()
            }
        }
        val t = (shown + 999) / 1000
        val done = st.running && shown == 0L
        Big(if (done) "Done" else "%02d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60))
        if (!st.running) Row {
            TextButton(onClick = { st.add(3_600_000L) }) { Text("+1h") }
            TextButton(onClick = { st.add(600_000L) }) { Text("+10m") }
            TextButton(onClick = { st.add(60_000L) }) { Text("+1m") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!done) Button(onClick = { st.toggle() }) {
                Text(if (st.running) "Pause" else "Start / Resume")
            }
            OutlinedButton(onClick = { st.resetShort() }) { Text("Reset") }
        }
    }

    @Composable
    private fun LongCountdown(st: CountdownState) {
        val s = LocalSettings.current
        val ctx = LocalContext.current
        val tick by rememberMinuteTick()
        val rem = remember(tick, st.target) { st.target - System.currentTimeMillis() }
        Big(
            when {
                st.target == 0L -> "No date set"
                rem <= 0 -> "Done"
                rem <= 3_600_000L -> "${(rem + 59_999) / 60_000}m"
                else -> "${rem / DAY}d ${rem / 3_600_000L % 24}h"
            }
        )
        if (st.target == 0L) {
            Button(onClick = { pickDateTime(ctx, s.use24h.value) { st.date(it) } }) { Text("Set date") }
        } else {
            val f = if (s.use24h.value) "d MMM yyyy, HH:mm" else "d MMM yyyy, h:mm a"
            Text(Instant.ofEpochMilli(st.target).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(f)), color = Dim, fontSize = 14.sp)
            OutlinedButton(onClick = { st.date(0L) }) { Text("Reset") }
        }
    }
}
