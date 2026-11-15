package app.standbylite.widgets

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.AppSettings
import app.standbylite.core.LocalSettings
import app.standbylite.core.StandbyWidget
import app.standbylite.core.fmtClock
import app.standbylite.core.fmtHM
import app.standbylite.core.rememberMinuteTick
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

data class Session(val start: Long, val duration: Long)

/**
 * Shared by the stopwatch and the chart.
 * While the process is alive it keeps running (wall-clock based).
 * If the app is swiped away from recents while running, the next launch shows the
 * stopwatch PAUSED at the last saved time. Only Reset sets it back to zero.
 */
object StopwatchStore {
    private var loaded = false
    var running by mutableStateOf(false)
        private set
    var accumulated by mutableLongStateOf(0L)
        private set
    private var startedWall = 0L
    var sessions by mutableStateOf(listOf<Session>())
        private set

    fun elapsed(): Long = accumulated + if (running) System.currentTimeMillis() - startedWall else 0L

    fun load(s: AppSettings) {
        if (loaded) return          // only once per process, so a live stopwatch is never touched
        loaded = true
        val p = s.getString("sw").split(",")
        var wasRunning = false
        var acc = 0L
        var started = 0L
        if (p.size == 3) {
            wasRunning = p[0] == "1"
            acc = p[1].toLongOrNull() ?: 0L
            started = p[2].toLongOrNull() ?: 0L
        }
        sessions = s.getString("sw_sessions").split(";").mapNotNull {
            val q = it.split(":")
            val a = q.getOrNull(0)?.toLongOrNull()
            val b = q.getOrNull(1)?.toLongOrNull()
            if (a != null && b != null) Session(a, b) else null
        }
        running = false
        accumulated = acc
        if (wasRunning) {
            // the process died while it was running: freeze at the last checkpoint
            val frozen = maxOf(s.getLong("sw_check", acc), acc)
            val seg = frozen - acc
            accumulated = frozen
            if (seg >= 1000) sessions = (sessions + Session(started, seg)).takeLast(500)
        }
        save(s)
    }

    private fun save(s: AppSettings) {
        s.putString("sw", "${if (running) 1 else 0},$accumulated,$startedWall")
        s.putString("sw_sessions", sessions.joinToString(";") { "${it.start}:${it.duration}" })
        s.putLong("sw_check", elapsed())
    }

    /** Remember the current time so it can be restored after the app is killed. */
    fun checkpoint(s: AppSettings) {
        if (running) s.putLong("sw_check", elapsed())
    }

    fun start(s: AppSettings) {
        if (running) return
        startedWall = System.currentTimeMillis()
        running = true
        save(s)
    }

    /** Stopping records one segment; the chart adds up segments per day. */
    fun stop(s: AppSettings) {
        if (!running) return
        val seg = System.currentTimeMillis() - startedWall
        accumulated += seg
        running = false
        if (seg >= 1000) sessions = (sessions + Session(startedWall, seg)).takeLast(500)
        save(s)
    }

    fun reset(s: AppSettings) {
        if (running) stop(s)
        accumulated = 0L
        save(s)
    }
}

// ----------------------------------------------------------------- Stopwatch
object StopwatchWidget : StandbyWidget {
    override val id = "stopwatch"
    override val title = "Stopwatch"
    override val category = "Utility"

    @Composable
    override fun Content(modifier: Modifier) {
        val s = LocalSettings.current
        val st = StopwatchStore
        var shown by remember { mutableLongStateOf(st.elapsed()) }

        // ticks once per second, and only while running
        LaunchedEffect(st.running, st.accumulated) {
            shown = st.elapsed()
            while (st.running) {
                delay(1000 - st.elapsed() % 1000 + 2)
                shown = st.elapsed()
                if ((shown / 1000) % 10L == 0L) st.checkpoint(s)   // light disk write every 10 s
            }
        }

        BoxWithConstraints(modifier.padding(12.dp)) {
            val fs = minOf(maxHeight.value * 0.3f, maxWidth.value * 0.19f)
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                Text(fmtClock(shown), color = Fg, fontSize = fs.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { if (st.running) st.stop(s) else st.start(s) }) {
                        Text(if (st.running) "Stop" else "Start")
                    }
                    OutlinedButton(onClick = { st.reset(s) }) { Text("Reset") }
                }
            }
        }
    }
}

// ------------------------------------------------------------ Stopwatch chart
object StopwatchChartWidget : StandbyWidget {
    override val id = "stopwatch_chart"
    override val title = "Stopwatch chart"
    override val category = "Utility"

    @Composable
    override fun Content(modifier: Modifier) {
        val st = StopwatchStore
        val tick by rememberMinuteTick()
        val today = remember(tick) { LocalDate.now() }
        val zone = remember { ZoneId.systemDefault() }
        val data = remember(st.sessions, today) {
            (6 downTo 0).map { off ->
                val d = today.minusDays(off.toLong())
                d to st.sessions
                    .filter { Instant.ofEpochMilli(it.start).atZone(zone).toLocalDate() == d }
                    .sumOf { it.duration }
            }
        }
        val max = data.maxOf { it.second }.coerceAtLeast(60_000L)

        Column(modifier.padding(16.dp)) {
            Text("LAST 7 DAYS", color = Dim, fontSize = 13.sp)
            Text("Today  " + fmtHM(data.last().second), color = Fg, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                data.forEachIndexed { idx, (d, ms) ->
                    val frac = (ms.toFloat() / max.toFloat()).coerceIn(0f, 1f)
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (ms > 0) fmtHM(ms) else "", color = Dim, fontSize = 11.sp, maxLines = 1)
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(frac.coerceAtLeast(0.02f))
                                    .background(
                                        if (idx == data.lastIndex) Accent else Color6,
                                        RoundedCornerShape(6.dp)
                                    )
                            )
                        }
                        Text(
                            d.dayOfWeek.getDisplayName(JTextStyle.SHORT, Locale.getDefault()),
                            color = Dim, fontSize = 12.sp, textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

private val Color6 = androidx.compose.ui.graphics.Color(0xFF3A4150)
