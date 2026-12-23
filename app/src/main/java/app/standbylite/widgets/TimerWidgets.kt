package app.standbylite.widgets

import app.standbylite.ui.Text
import app.standbylite.ui.Fit
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.AppSettings
import app.standbylite.core.History
import app.standbylite.core.LocalSettings
import app.standbylite.core.LocalTab
import app.standbylite.core.StandbyWidget
import app.standbylite.core.fmtClock
import app.standbylite.core.fmtHM
import app.standbylite.core.rememberMinuteTick
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JTextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * The stopwatch of ONE tab (shared by that tab's stopwatch and chart widgets).
 * While the process is alive it keeps running (wall-clock based).
 * If the app is swiped away from recents while running, the next launch shows the
 * stopwatch PAUSED at the last saved time. Only Reset sets it back to zero.
 * History is kept as total milliseconds per day (about 2 years).
 * The first tab (id 0) keeps the old preference keys, so nothing is lost when updating.
 */
class StopwatchState(tabId: Int) {
    private val sfx = if (tabId == 0) "" else "_t$tabId"
    private val isFirst = tabId == 0
    var running by mutableStateOf(false)
        private set
    var accumulated by mutableLongStateOf(0L)
        private set
    private var startedWall = 0L
    /** epoch day -> milliseconds */
    var daily by mutableStateOf(mapOf<Long, Long>())
        private set

    fun elapsed(): Long = accumulated + if (running) System.currentTimeMillis() - startedWall else 0L
    fun runningSegment(): Long = if (running) System.currentTimeMillis() - startedWall else 0L

    private fun addToDay(start: Long, dur: Long) {
        if (dur < 1000) return
        val d = Instant.ofEpochMilli(start).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
        val m = daily.toMutableMap()
        m[d] = (m[d] ?: 0L) + dur
        val cutoff = LocalDate.now().toEpochDay() - 800
        daily = m.filterKeys { it >= cutoff }
    }

    fun load(s: AppSettings) {
        val p = s.getString("sw$sfx").split(",")
        var wasRunning = false
        var acc = 0L
        var started = 0L
        if (p.size == 3) {
            wasRunning = p[0] == "1"
            acc = p[1].toLongOrNull() ?: 0L
            started = p[2].toLongOrNull() ?: 0L
        }
        val m = mutableMapOf<Long, Long>()
        s.getString("sw_daily$sfx").split(";").forEach {
            val q = it.split(":")
            val a = q.getOrNull(0)?.toLongOrNull()
            val b = q.getOrNull(1)?.toLongOrNull()
            if (a != null && b != null) m[a] = b
        }
        daily = m
        // older versions saved single sessions: fold them into days once (first tab only)
        if (isFirst) {
            val legacy = s.getString("sw_sessions")
            if (legacy.isNotBlank()) {
                legacy.split(";").forEach {
                    val q = it.split(":")
                    val a = q.getOrNull(0)?.toLongOrNull()
                    val b = q.getOrNull(1)?.toLongOrNull()
                    if (a != null && b != null) addToDay(a, b)
                }
                s.putString("sw_sessions", "")
            }
        }
        running = false
        accumulated = acc
        if (wasRunning) {
            // the process died while it was running: freeze at the last checkpoint
            val frozen = maxOf(s.getLong("sw_check$sfx", acc), acc)
            accumulated = frozen
            addToDay(started, frozen - acc)
        }
        save(s)
    }

    private fun save(s: AppSettings) {
        s.putString("sw$sfx", "${if (running) 1 else 0},$accumulated,$startedWall")
        s.putString("sw_daily$sfx", daily.entries.joinToString(";") { "${it.key}:${it.value}" })
        s.putLong("sw_check$sfx", elapsed())
    }

    /** Remember the current time so it can be restored after the app is killed. */
    fun checkpoint(s: AppSettings) {
        if (running) s.putLong("sw_check$sfx", elapsed())
    }

    fun start(s: AppSettings) {
        if (running) return
        startedWall = System.currentTimeMillis()
        running = true
        save(s)
    }

    fun stop(s: AppSettings) {
        if (!running) return
        val seg = System.currentTimeMillis() - startedWall
        accumulated += seg
        running = false
        addToDay(startedWall, seg)
        save(s)
    }

    fun reset(s: AppSettings) {
        if (running) stop(s)
        accumulated = 0L
        save(s)
    }
}

/** One stopwatch per tab. A stopwatch is loaded once per process, so a live one is never touched. */
object StopwatchStore {
    private val states = HashMap<Int, StopwatchState>()

    @Synchronized
    fun get(s: AppSettings, tabId: Int): StopwatchState =
        states.getOrPut(tabId) { StopwatchState(tabId).also { it.load(s) } }

    fun loadAll(s: AppSettings) { s.tabs.forEach { get(s, it.id) } }

    @Synchronized
    fun checkpointAll(s: AppSettings) { states.values.forEach { it.checkpoint(s) } }
}

/** The stopwatch of the tab this widget is shown in. */
@Composable
fun rememberStopwatch(): StopwatchState {
    val s = LocalSettings.current
    val id = LocalTab.current?.id ?: 0
    return remember(id) { StopwatchStore.get(s, id) }
}

// ----------------------------------------------------------------- Stopwatch
object StopwatchWidget : StandbyWidget {
    override val id = "stopwatch"
    override val title = "Stopwatch"
    override val category = "Utility"

    @Composable
    override fun Content(modifier: Modifier) {
        val s = LocalSettings.current
        val st = rememberStopwatch()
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
                Text(fmtClock(shown), color = Fg, fontSize = fs.sp, fontWeight = fw(FontWeight.Bold), fontFamily = ff(FontWeight.Bold), maxLines = 1)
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
/** One week at a time with arrows to go to earlier weeks. The whole month can be saved as .txt */
object StopwatchChartWidget : StandbyWidget {
    override val id = "stopwatch_chart"
    override val title = "Stopwatch chart"
    override val category = "Utility"

    @Composable
    override fun Content(modifier: Modifier) {
        val s = LocalSettings.current
        val ctx = LocalContext.current
        val st = rememberStopwatch()
        val tabNo = s.tabNumber(LocalTab.current?.id ?: 0).coerceAtLeast(1)
        val tick by rememberMinuteTick()
        var weekOffset by remember { mutableIntStateOf(0) }
        val today = remember(tick) { LocalDate.now() }
        val startDay = DayOfWeek.of(s.weekStart.value)
        val first = remember(today, weekOffset, s.weekStart.value) {
            today.with(TemporalAdjusters.previousOrSame(startDay)).plusWeeks(weekOffset.toLong())
        }
        val days = remember(first) { (0..6).map { first.plusDays(it.toLong()) } }
        val daily = st.daily
        val live = remember(tick, st.running) { st.runningSegment() }
        val totals = days.map { d -> (daily[d.toEpochDay()] ?: 0L) + if (d == today) live else 0L }
        val max = totals.max().coerceAtLeast(60_000L)
        val weekTotal = totals.sum()
        val label = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
        val ym = YearMonth.from(first.plusDays(6))

        val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
            if (uri != null) {
                val ok = History.write(ctx, uri, History.monthText(st.daily, ym, "Tab $tabNo"))
                Toast.makeText(ctx, if (ok) "History saved" else "Could not save", Toast.LENGTH_SHORT).show()
            }
        }

        Column(modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { weekOffset-- }) {
                    Icon(Icons.Rounded.KeyboardArrowLeft, contentDescription = "Earlier week", tint = Fg)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        first.format(label) + " – " + first.plusDays(6).format(label),
                        color = Fg, fontSize = 16.sp, fontWeight = fw(FontWeight.Bold), fontFamily = ff(FontWeight.Bold), maxLines = 1
                    )
                    Text("Week total  " + fmtHM(weekTotal), color = Dim, fontSize = 13.sp, maxLines = 1)
                }
                IconButton(onClick = { if (weekOffset < 0) weekOffset++ }, enabled = weekOffset < 0) {
                    Icon(
                        Icons.Rounded.KeyboardArrowRight, contentDescription = "Later week",
                        tint = if (weekOffset < 0) Fg else Color(0xFF444444)
                    )
                }
                IconButton(onClick = { saver.launch("stopwatch_tab${tabNo}_$ym.txt") }) {
                    Icon(Icons.Rounded.Save, contentDescription = "Save month as text file", tint = Fg)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                days.forEachIndexed { idx, d ->
                    val ms = totals[idx]
                    val frac = (ms.toFloat() / max.toFloat()).coerceIn(0f, 1f)
                    Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (ms > 0) fmtHM(ms) else "", color = Dim, fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center)
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(frac.coerceAtLeast(0.02f))
                                    .background(
                                        if (d == today) Accent else Color(0xFF3A4150),
                                        RoundedCornerShape(6.dp)
                                    )
                            )
                        }
                        Text(
                            d.dayOfWeek.getDisplayName(JTextStyle.SHORT, Locale.getDefault()),
                            color = Dim, fontSize = 11.sp, maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
