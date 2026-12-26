package app.standbylite.widgets

import app.standbylite.ui.Text
import app.standbylite.ui.Fit
import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import app.standbylite.core.StandbyWidget

private const val BGM = "bgm_field_in_the_morning_v2.mp3"

/** Players live here, so sounds keep playing when the widget is swiped away. */
private object Mixer {
    /** Up to two players per sound: the _loop file, and above it the numbered files one after another. */
    private val players = mutableMapOf<String, List<ExoPlayer>>()
    val on = mutableStateMapOf<String, Boolean>()
    val volume = mutableStateMapOf<String, Float>()

    fun files(c: Context, key: String): List<String> = if (key == BGM) listOf(BGM) else
        c.assets.list("ambient").orEmpty().filter { it.matches(Regex("ambient_${key}_(loop|\\d).*")) }.sorted()

    private fun item(f: String): MediaItem {
        val b = MediaItem.Builder().setUri("asset:///ambient/$f")
        // This file ends with about a second of silence.
        if (f.startsWith("ambient_thunder_2_")) b.setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder().setEndPositionMs(8300).build())
        return b.build()
    }

    fun play(c: Context, key: String) {
        val list = players.getOrPut(key) {
            val (loop, numbered) = files(c, key).partition { it == BGM || it.startsWith("ambient_${key}_loop.") }
            listOf(loop, numbered).filter { it.isNotEmpty() }.map { group ->
                ExoPlayer.Builder(c).build().apply {
                    setMediaItems(group.map { item(it) })
                    repeatMode = Player.REPEAT_MODE_ALL
                    prepare()
                }
            }
        }
        setVolume(key, volume[key] ?: 0.5f)
        list.forEach { it.play() }
        on[key] = true
    }
    /** A switched-off sound frees its players (threads, decoders). The BGM is kept to remember its position. */
    fun pause(f: String) {
        if (f == BGM) players[f]?.forEach { it.pause() } else players.remove(f)?.forEach { it.release() }
        on[f] = false
    }
    fun setVolume(f: String, v: Float) { volume[f] = v; players[f]?.forEach { it.volume = v } }

    private val bgm get() = players[BGM]?.firstOrNull()
    fun position() = bgm?.currentPosition ?: 0L
    fun duration() = bgm?.duration?.coerceAtLeast(0L) ?: 0L
    fun seek(ms: Long) { bgm?.seekTo(ms.coerceIn(0L, duration())) }
}

private val icons = linkedMapOf(
    "clock" to "M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M12 6v6l4 3",
    "rain" to "M7 14H6a4 4 0 0 1 0-8a6 6 0 0 1 11 1a3.5 3.5 0 0 1 0 7H16M8 17v3M12 16v6M16 17v3",
    "forest" to "M6 8a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M12 8v13M5 21h14M12 13l3-3",
    "insects" to "M9 13a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M12 10V7l-3-3M12 7l3-3M9 12C2 6 2 18 9 15M15 12c7-6 7 6 0 3M12 16v5",
    "campfire" to "M12 3c6 7 4 12 0 12s-6-5 0-12M4 17l16 5M20 17L4 22",
    "river" to "M6 3c5 6-4 11 1 18M12 3c5 6-4 11 1 18M18 3c5 6-4 11 1 18",
    "airplane" to "M12 2l2 7 8 5v2l-8-2-1 5 3 3H8l3-3-1-5-8 2v-2l8-5z",
    "ice_snow" to "M12 2v20M3 7l18 10M21 7L3 17M9 3l3 3 3-3M9 21l3-3 3 3",
    "flip_book" to "M12 6C9 3 5 3 2 5v14c3-2 7-2 10 1c3-3 7-3 10-1V5c-3-2-7-2-10 1v14",
    "thunderstorm" to "M7 14H6a4 4 0 0 1 0-8a6 6 0 0 1 11 1a3.5 3.5 0 0 1 0 7H16M13 11l-4 6h4l-2 5M6 17v3",
    "bell" to "M6 9a6 6 0 1 0 12 0a6 6 0 1 0 -12 0M12 1v2M12 15v2M10 17h4v6h-4z",
    "umbrellas" to "M3 12a9 9 0 0 1 18 0zM12 12v8a2 2 0 0 1-4 0M5 2v2M19 2v2",
    "sea" to "M2 11c6 0 6-8 12-7c6 2 3 9-1 7c-2-1-1-4 1-3M2 16q3-3 5 0t5 0t5 0t5 0M2 21q3-3 5 0t5 0t5 0t5 0",
    "ducks" to "M13 8a4 4 0 1 1 7 2l2 1-3 2c3 9-16 11-16-2c4 3 8 3 11 0c-1-1-1-2-1-3M16 7v.1",
    "thunder" to "M10 2L4 13h4l-3 9 10-13h-4l3-7zM20 6l-5 8h3l-3 6",
    "wind" to "M2 8h12a3 3 0 1 0-3-3M2 12h17a3 3 0 1 1-3 3M2 16h7a2.5 2.5 0 1 1-2 3",
    "train" to "M2 5h11q8 2 9 11H2zM2 11h18M8 5v11M2 20h20",
    "typeweiter" to "M7 9V3h10v6M4 9h16l2 12H2zM7 14h10M7 17h10",
    "boilingsoup" to "M4 10h16v7a4 4 0 0 1-4 4H8a4 4 0 0 1-4-4zM1 12h3M20 12h3M9 2v5M15 2v5",
    "catsleep" to "M3 13a5 5 0 1 0 10 0a5 5 0 1 0 -10 0M4 10V5l4 3 4-3v5M13 11c12-3 11 12-2 10H7M6 13h1M10 13h1M17 2h4l-4 5h4",
    "leaves" to "M3 11C2 4 8 2 11 3c1 6-3 9-8 8zM12 21c-1-7 5-10 9-9c1 6-3 10-9 9zM3 11l5-5M12 21l6-6",
    "snooker" to "M11 12a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M8 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M14 18a3 3 0 1 0 6 0a3 3 0 1 0 -6 0M2 17L17 2",
    "hair_dryer" to "M2 7q6-5 14-3v10Q8 16 2 11zM7 13l1 8h4l-1-7M19 6h3M19 9h3M19 12h3M5 9a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
    "ping_pong" to "M6 9a7 7 0 1 0 14 0a7 7 0 1 0 -14 0M8 14l-5 6 2 2 6-6M8 4l10 10M17 19a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
    "temple" to "M12 2l7 6H5zM3 8h18M6 8v12M18 8v12M10 20v-6h4v6M3 21h18",
    "tennis" to "M8 9a7 7 0 1 0 14 0a7 7 0 1 0 -14 0M10 14l-8 8M11 6l8 8M19 5l-8 8M17 19a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
    "coffee_shop" to "M4 10h13v5a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5zM17 11h1a3 3 0 0 1 0 6h-2M3 22h16M9 3v4M13 3v4",
    "mute" to "M2 12a10 10 0 1 0 20 0a10 10 0 1 0 -20 0M5 5l14 14M13 17V7h4M8 17a2 2 0 1 0 4 0a2 2 0 1 0 -4 0")

/** Own line icons on a 24x24 grid. */
@Composable
private fun Icon(key: String, size: Int = 30) {
    val path = remember(key) { PathParser().parsePathString(icons[key] ?: "").toPath() }
    val color = Fg
    Canvas(Modifier.size(size.dp)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) {
            drawPath(path, color, style = Stroke(1.3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

object MixerWidget : StandbyWidget {
    override val id = "mixer"
    override val title = "Sound mixer"
    override val category = "Music"

    @Composable
    override fun Content(modifier: Modifier) {
        Fit(340, 230, modifier) { Panel() }
    }

    @Composable
    private fun Panel() {
        val c = LocalContext.current.applicationContext
        var sliders by remember { mutableStateOf(false) }
        val sounds = remember { icons.keys.filter { Mixer.files(c, it).isNotEmpty() } }
        var pos by remember { mutableStateOf(0L) }
        LaunchedEffect(Unit) { while (true) { pos = Mixer.position(); delay(500) } }
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text("Field in the Morning", color = Fg, fontSize = 19.sp, maxLines = 1)
            Slider(if (Mixer.duration() > 0) pos.toFloat() / Mixer.duration() else 0f,
                { Mixer.seek((it * Mixer.duration()).toLong()); pos = Mixer.position() }, Modifier.height(30.dp))
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                val playing = Mixer.on[BGM] == true
                Text("🎚️", fontSize = 24.sp, modifier = Modifier.clickable { sliders = !sliders })
                Text("⟲10", color = Fg, fontSize = 18.sp, modifier = Modifier.clickable { Mixer.seek(Mixer.position() - 10000) })
                Text(if (playing) "❚❚" else "▶", color = Fg, fontSize = 28.sp, modifier = Modifier.clickable {
                    if (playing) Mixer.pause(BGM) else Mixer.play(c, BGM)
                })
                Text("10⟳", color = Fg, fontSize = 18.sp, modifier = Modifier.clickable { Mixer.seek(Mixer.position() + 10000) })
                Text("♫", color = Fg, fontSize = 24.sp)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (sliders) (listOf(BGM) + sounds).filter { Mixer.on[it] == true }.forEach { f ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(36.dp)) { if (f == BGM) Text("♫", color = Fg, fontSize = 20.sp) else Icon(f, 24) }
                        Slider(Mixer.volume[f] ?: 0.5f, { Mixer.setVolume(f, it) })
                    }
                }
            }
            Row(Modifier.padding(top = 4.dp).horizontalScroll(rememberScrollState())) {
                Item("mute", sounds.none { Mixer.on[it] == true }) { sounds.forEach { Mixer.pause(it) } }
                sounds.forEach { f ->
                    val active = Mixer.on[f] == true
                    Item(f, active) { if (active) Mixer.pause(f) else Mixer.play(c, f) }
                }
            }
        }
    }

    // 316 dp / 5: five evenly spaced icons are visible, the rest scroll.
    @Composable
    private fun Item(key: String, checked: Boolean, onClick: () -> Unit) {
        Column(Modifier.width(63.2.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(key)
            Spacer(Modifier.height(6.dp))
            val ring = Dim
            Canvas(Modifier.size(24.dp)) {
                if (checked) {
                    drawCircle(Color(0xFFFFC320))
                    drawPath(Path().apply { moveTo(size.width * .28f, size.height * .52f); lineTo(size.width * .44f, size.height * .68f); lineTo(size.width * .73f, size.height * .36f) }, Color.White, style = Stroke(2.5.dp.toPx()))
                } else drawCircle(ring, radius = size.width / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx()))
            }
        }
    }
}

/** Controls used by the notification panel. */
fun mixerPlaying(): List<String> = Mixer.on.filterValues { it }.keys.toList()
fun mixerStopAll() = mixerPlaying().forEach { Mixer.pause(it) }
fun mixerVolume(d: Float) = mixerPlaying().forEach { Mixer.setVolume(it, ((Mixer.volume[it] ?: 0.5f) + d).coerceIn(0f, 1f)) }
fun mixerPlay(c: Context, key: String) = Mixer.play(c, key)
