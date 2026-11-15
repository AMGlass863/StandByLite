package app.standbylite.widgets

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import androidx.activity.ComponentActivity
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.standbylite.MediaListenerService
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
        val temp = if (s.fahrenheit) "%.0f°F".format(b.tempC * 9f / 5f + 32f) else "%.0f°C".format(b.tempC)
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

// --------------------------------------------------------------------- Music
object MusicWidget : StandbyWidget {
    override val id = "music"
    override val title = "Music player"
    override val category = "Media"

    private fun hasAccess(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    @Composable
    override fun Content(modifier: Modifier) {
        val ctx = LocalContext.current
        var allowed by remember { mutableStateOf(hasAccess(ctx)) }
        var controller by remember { mutableStateOf<MediaController?>(null) }
        var songTitle by remember { mutableStateOf("") }
        var songArtist by remember { mutableStateOf("") }
        var playing by remember { mutableStateOf(false) }

        // re-check access when the user comes back from the system settings page
        DisposableEffect(ctx) {
            val act = ctx as? ComponentActivity
            val obs = LifecycleEventObserver { _, e ->
                if (e == Lifecycle.Event.ON_RESUME) allowed = hasAccess(ctx)
            }
            act?.lifecycle?.addObserver(obs)
            onDispose { act?.lifecycle?.removeObserver(obs) }
        }

        // event driven: no polling
        DisposableEffect(allowed) {
            if (!allowed) return@DisposableEffect onDispose { }
            val msm = ctx.getSystemService(MediaSessionManager::class.java)
            val cn = ComponentName(ctx, MediaListenerService::class.java)
            var current: MediaController? = null
            var cb: MediaController.Callback? = null

            fun detach() {
                val c = current
                val k = cb
                if (c != null && k != null) c.unregisterCallback(k)
                current = null
                cb = null
            }

            fun attach(c: MediaController?) {
                detach()
                controller = c
                if (c == null) {
                    songTitle = ""; songArtist = ""; playing = false
                    return
                }
                val k = object : MediaController.Callback() {
                    override fun onMetadataChanged(m: MediaMetadata?) {
                        songTitle = m?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: ""
                        songArtist = m?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: ""
                    }
                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        playing = state?.state == PlaybackState.STATE_PLAYING
                    }
                }
                c.registerCallback(k)
                current = c
                cb = k
                k.onMetadataChanged(c.metadata)
                k.onPlaybackStateChanged(c.playbackState)
            }

            val listener = MediaSessionManager.OnActiveSessionsChangedListener { list -> attach(list?.firstOrNull()) }
            try {
                msm.addOnActiveSessionsChangedListener(listener, cn)
                attach(msm.getActiveSessions(cn).firstOrNull())
            } catch (_: SecurityException) { }

            onDispose {
                try { msm.removeOnActiveSessionsChangedListener(listener) } catch (_: Exception) { }
                detach()
            }
        }

        Column(
            modifier.padding(20.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val c = controller
            when {
                !allowed -> {
                    Text("Music widget needs notification access", color = Dim)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = {
                        try { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } catch (_: Exception) { }
                    }) { Text("Grant access") }
                }
                c == null -> Text("Nothing is playing", color = Dim)
                else -> {
                    Text(songTitle.ifEmpty { "Unknown track" }, color = Fg, fontSize = 22.sp,
                        fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(songArtist, color = Dim, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { c.transportControls.skipToPrevious() }) { Text("Prev") }
                        Button(onClick = { if (playing) c.transportControls.pause() else c.transportControls.play() }) {
                            Text(if (playing) "Pause" else "Play")
                        }
                        OutlinedButton(onClick = { c.transportControls.skipToNext() }) { Text("Next") }
                    }
                }
            }
        }
    }
}
