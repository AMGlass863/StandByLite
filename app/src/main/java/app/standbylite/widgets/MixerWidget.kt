package app.standbylite.widgets

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.StandbyWidget

private const val BGM = "bgm_field_in_the_morning_v2.mp3"

/** Players live here, so sounds keep playing when the widget is swiped away. */
private object Mixer {
    private val players = mutableMapOf<String, MediaPlayer>()
    val on = mutableStateMapOf<String, Boolean>()
    val volume = mutableStateMapOf<String, Float>()

    fun play(c: Context, f: String) {
        val p = players[f] ?: try {
            MediaPlayer().apply {
                c.assets.openFd("ambient/$f").use { setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                isLooping = true
                prepare()
            }.also { players[f] = it }
        } catch (e: Exception) { return }
        setVolume(f, volume[f] ?: 0.5f)
        p.start()
        on[f] = true
    }
    fun pause(f: String) { players[f]?.pause(); on[f] = false }
    fun setVolume(f: String, v: Float) { volume[f] = v; players[f]?.setVolume(v, v) }
}

private val icons = listOf("clock" to "🕓", "rain" to "🌧️", "forest" to "🌳", "insects" to "🐝",
    "leaves" to "🍃", "river" to "🏞️", "sea" to "🌊", "thunderstorm" to "⛈️", "campfire" to "🔥",
    "coffee_shop" to "☕", "train" to "🚆", "airplane" to "✈️", "ducks" to "🦆", "temple" to "⛩️",
    "bell" to "🔔", "catsleep" to "🐱", "boilingsoup" to "🍲", "umbrellas" to "☂️", "ice_snow" to "❄️",
    "hair_dryer" to "💨", "ping_pong" to "🏓", "tennis" to "🎾", "snooker" to "🎱", "wind" to "🌬️", "typeweiter" to "⌨️")

object MixerWidget : StandbyWidget {
    override val id = "mixer"
    override val title = "Sound mixer"
    override val category = "Music"

    @Composable
    override fun Content(modifier: Modifier) {
        BoxWithConstraints(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val d = LocalDensity.current
            // Draw on a 340x260 canvas and shrink or grow it to the slot: nothing overlaps or clips.
            val k = minOf(maxWidth / 340.dp, maxHeight / 260.dp)
            CompositionLocalProvider(LocalDensity provides Density(d.density * k, d.fontScale)) { Panel() }
        }
    }

    @Composable
    private fun Panel() {
        val c = LocalContext.current.applicationContext
        var sliders by remember { mutableStateOf(false) }
        val sounds = remember {
            val files = c.assets.list("ambient").orEmpty().filter { it.startsWith("ambient_") }
            icons.mapNotNull { (key, icon) ->
                files.firstOrNull { it.startsWith("ambient_${key}_loop") }?.let { it to icon }
            }
        }
        Column(Modifier.requiredSize(340.dp, 260.dp).padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text("Field in the Morning", color = Fg, fontSize = 22.sp, maxLines = 1)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                Text("🎚️", fontSize = 30.sp, modifier = Modifier.clickable { sliders = !sliders })
                val playing = Mixer.on[BGM] == true
                Text(if (playing) "❚❚" else "▶", color = Fg, fontSize = 30.sp, modifier = Modifier.clickable {
                    if (playing) Mixer.pause(BGM) else Mixer.play(c, BGM)
                })
                Text("♫", color = Fg, fontSize = 30.sp)
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                if (sliders) (listOf(BGM to "♫") + sounds).filter { Mixer.on[it.first] == true }.forEach { (f, icon) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(icon, color = Fg, fontSize = 20.sp, modifier = Modifier.width(36.dp))
                        Slider(Mixer.volume[f] ?: 0.5f, { Mixer.setVolume(f, it) })
                    }
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                val none = sounds.none { Mixer.on[it.first] == true }
                Item("🔇", none) { sounds.forEach { Mixer.pause(it.first) } }
                sounds.forEach { (f, icon) ->
                    val active = Mixer.on[f] == true
                    Item(icon, active) { if (active) Mixer.pause(f) else Mixer.play(c, f) }
                }
            }
        }
    }

    @Composable
    private fun Item(icon: String, checked: Boolean, onClick: () -> Unit) {
        Column(Modifier.width(56.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(icon, fontSize = 28.sp)
            Text(if (checked) "●" else "○", color = if (checked) Accent else Dim, fontSize = 24.sp)
        }
    }
}
