package app.standbylite.widgets

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.standbylite.MediaListenerService
import app.standbylite.core.LocalSettings
import app.standbylite.core.StandbyWidget
import app.standbylite.core.fmtClock
import app.standbylite.ui.PillSlider
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

data class AppInfo(val pkg: String, val label: String, val icon: ImageBitmap?)

private fun appInfo(pm: PackageManager, pkg: String): AppInfo? = try {
    val ai = pm.getApplicationInfo(pkg, 0)
    AppInfo(pkg, pm.getApplicationLabel(ai).toString(), ai.loadIcon(pm)?.toBitmap(96, 96)?.asImageBitmap())
} catch (_: Exception) {
    null
}

/** Apps that look like media players (they expose a media browser service or take media buttons). */
private fun detectMediaApps(ctx: Context): List<AppInfo> {
    val pm = ctx.packageManager
    val pkgs = linkedSetOf<String>()
    try {
        pm.queryIntentServices(Intent("android.media.browse.MediaBrowserService"), 0)
            .forEach { pkgs.add(it.serviceInfo.packageName) }
    } catch (_: Exception) { }
    try {
        pm.queryBroadcastReceivers(Intent(Intent.ACTION_MEDIA_BUTTON), 0)
            .forEach { pkgs.add(it.activityInfo.packageName) }
    } catch (_: Exception) { }
    pkgs.remove(ctx.packageName)
    return pkgs.mapNotNull { appInfo(pm, it) }.sortedBy { it.label.lowercase() }
}

private fun allLaunchableApps(ctx: Context): List<AppInfo> {
    val pm = ctx.packageManager
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return try {
        pm.queryIntentActivities(i, 0)
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it != ctx.packageName }
            .mapNotNull { appInfo(pm, it) }
            .sortedBy { it.label.lowercase() }
    } catch (_: Exception) {
        emptyList()
    }
}

object MusicWidget : StandbyWidget {
    override val id = "music"
    override val title = "Music player"
    override val category = "Media"

    private val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

    private fun hasAccess(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    @Composable
    override fun Content(modifier: Modifier) {
        val ctx = LocalContext.current
        val s = LocalSettings.current
        var allowed by remember { mutableStateOf(hasAccess(ctx)) }
        var selected by remember { mutableStateOf(s.getString("music_apps").split(",").filter { it.isNotBlank() }) }
        var showSelect by remember { mutableStateOf(false) }
        var controller by remember { mutableStateOf<MediaController?>(null) }
        var songTitle by remember { mutableStateOf("") }
        var songArtist by remember { mutableStateOf("") }
        var playing by remember { mutableStateOf(false) }
        var durationMs by remember { mutableLongStateOf(0L) }
        var posBase by remember { mutableLongStateOf(0L) }
        var posStamp by remember { mutableLongStateOf(0L) }
        var speed by remember { mutableFloatStateOf(1f) }
        var actions by remember { mutableLongStateOf(0L) }
        var nowTick by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

        // re-check notification access when the user comes back from system settings
        DisposableEffect(ctx) {
            val act = ctx as? ComponentActivity
            val obs = LifecycleEventObserver { _, e ->
                if (e == Lifecycle.Event.ON_RESUME) allowed = hasAccess(ctx)
            }
            act?.lifecycle?.addObserver(obs)
            onDispose { act?.lifecycle?.removeObserver(obs) }
        }

        // follow the active media session (event driven, no polling)
        DisposableEffect(allowed, selected) {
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
                    songTitle = ""; songArtist = ""; playing = false; durationMs = 0L; posBase = 0L
                    return
                }
                val k = object : MediaController.Callback() {
                    override fun onMetadataChanged(m: MediaMetadata?) {
                        songTitle = m?.getString(MediaMetadata.METADATA_KEY_TITLE)
                            ?: m?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                            ?: m?.getString(MediaMetadata.METADATA_KEY_ALBUM) ?: ""
                        songArtist = m?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                            ?: m?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                            ?: m?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE) ?: ""
                        durationMs = m?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
                    }
                    override fun onPlaybackStateChanged(state: PlaybackState?) {
                        playing = state?.state == PlaybackState.STATE_PLAYING
                        posBase = state?.position ?: 0L
                        posStamp = state?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime()
                        speed = state?.playbackSpeed ?: 1f
                        actions = state?.actions ?: 0L
                    }
                }
                c.registerCallback(k)
                current = c
                cb = k
                k.onMetadataChanged(c.metadata)
                k.onPlaybackStateChanged(c.playbackState)
            }

            fun choose(list: List<MediaController>?): MediaController? {
                val ok = list?.filter { selected.isEmpty() || it.packageName in selected }
                return ok?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: ok?.firstOrNull()
            }

            val listener = MediaSessionManager.OnActiveSessionsChangedListener { list -> attach(choose(list)) }
            try {
                msm.addOnActiveSessionsChangedListener(listener, cn)
                attach(choose(msm.getActiveSessions(cn)))
            } catch (_: SecurityException) { }

            onDispose {
                try { msm.removeOnActiveSessionsChangedListener(listener) } catch (_: Exception) { }
                detach()
            }
        }

        // progress only ticks while a song is playing
        LaunchedEffect(playing) {
            while (playing) {
                nowTick = SystemClock.elapsedRealtime()
                delay(1000)
            }
        }

        val c = controller
        Box(modifier) {
            if (allowed && c != null) {
                val pos = (if (playing) posBase + ((nowTick - posStamp) * speed).toLong() else posBase)
                    .coerceIn(0L, if (durationMs > 0) durationMs else Long.MAX_VALUE)
                PlayerUi(
                    ctx = ctx, c = c, title = songTitle, artist = songArtist, playing = playing,
                    pos = pos, duration = durationMs, speed = speed, actions = actions, onApps = { showSelect = true }
                )
            } else {
                IdleUi(
                    ctx = ctx, allowed = allowed, selected = selected,
                    onSelect = { showSelect = true }
                )
            }
            if (showSelect) {
                SelectAppsDialog(
                    ctx = ctx,
                    initial = selected,
                    onConfirm = { list ->
                        selected = list
                        s.putString("music_apps", list.joinToString(","))
                        showSelect = false
                    },
                    onCancel = { showSelect = false }
                )
            }
        }
    }

    // ------------------------------------------------------------ player
    @Composable
    private fun PlayerUi(
        ctx: Context, c: MediaController, title: String, artist: String, playing: Boolean,
        pos: Long, duration: Long, speed: Float, actions: Long, onApps: () -> Unit
    ) {
        val am = remember { ctx.getSystemService(AudioManager::class.java) }
        val maxVol = remember { am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
        var vol by remember { mutableIntStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC)) }
        var showVol by remember { mutableStateOf(false) }
        var drag by remember { mutableStateOf<Float?>(null) }
        DisposableEffect(ctx) {
            val r = object : BroadcastReceiver() {
                override fun onReceive(c: Context?, i: Intent?) { vol = am.getStreamVolume(AudioManager.STREAM_MUSIC) }
            }
            ContextCompat.registerReceiver(
                ctx, r, IntentFilter("android.media.VOLUME_CHANGED_ACTION"), ContextCompat.RECEIVER_NOT_EXPORTED
            )
            onDispose { ctx.unregisterReceiver(r) }
        }

        fun key(code: Int) {
            c.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            c.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }
        fun seekTo(ms: Long) {
            val limit = if (duration > 0) duration else Long.MAX_VALUE
            c.transportControls.seekTo(ms.coerceIn(0L, limit))
        }
        fun skip(next: Boolean) {
            val flag = if (next) PlaybackState.ACTION_SKIP_TO_NEXT else PlaybackState.ACTION_SKIP_TO_PREVIOUS
            if (actions == 0L || (actions and flag) != 0L) {
                if (next) c.transportControls.skipToNext() else c.transportControls.skipToPrevious()
            } else {
                // the app did not announce skip support, try the media key instead
                key(if (next) KeyEvent.KEYCODE_MEDIA_NEXT else KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }
        }

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val compact = maxHeight < 240.dp
            val icon = if (compact) 28.dp else 34.dp
            val playIcon = if (compact) 38.dp else 46.dp
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(if (compact) 10.dp else 16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    title.ifEmpty { "Unknown track" }, color = Fg,
                    fontSize = if (compact) 16.sp else 20.sp, fontWeight = fw(FontWeight.Bold), fontFamily = ff(FontWeight.Bold),
                    maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                )
                if (!compact && artist.isNotEmpty()) {
                    Text(artist, color = Dim, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                val frac = if (duration > 0) (pos.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
                SeekBar(
                    frac = frac, drag = drag, onDrag = { drag = it },
                    onSeek = { f -> drag = null; if (duration > 0) seekTo((f * duration).toLong()) },
                    enabled = duration > 0, modifier = Modifier.fillMaxWidth()
                )
                val shownPos = drag?.let { (it * duration).toLong() } ?: pos
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(fmtClock(shownPos), color = Dim, fontSize = 12.sp)
                    Text(
                        if (duration > 0) "-" + fmtClock((duration - shownPos).coerceAtLeast(0L)) else "",
                        color = Dim, fontSize = 12.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = { skip(false) }) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Fg, modifier = Modifier.size(icon))
                    }
                    IconButton(onClick = { seekTo(pos - 10_000L) }) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "Back 10 seconds", tint = Fg, modifier = Modifier.size(icon))
                    }
                    IconButton(onClick = { if (playing) c.transportControls.pause() else c.transportControls.play() }) {
                        Icon(
                            if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play or pause", tint = Fg, modifier = Modifier.size(playIcon)
                        )
                    }
                    IconButton(onClick = { seekTo(pos + 10_000L) }) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10 seconds", tint = Fg, modifier = Modifier.size(icon))
                    }
                    IconButton(onClick = { skip(true) }) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Fg, modifier = Modifier.size(icon))
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        val next = speeds.firstOrNull { it > speed + 0.01f } ?: speeds.first()
                        if (Build.VERSION.SDK_INT >= 29) c.transportControls.setPlaybackSpeed(next)
                    }) {
                        Icon(Icons.Rounded.Speed, contentDescription = "Speed", tint = Fg)
                        Spacer(Modifier.width(4.dp))
                        Text("%.2fx".format(speed), color = Fg, fontSize = 14.sp)
                    }
                    // volume: a small button, the slider floats above it
                    Box {
                        IconButton(onClick = { showVol = !showVol }) {
                            Icon(
                                if (vol == 0) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                contentDescription = "Volume", tint = Fg
                            )
                        }
                        if (showVol) {
                            val up = with(LocalDensity.current) { 64.dp.roundToPx() }
                            Popup(
                                alignment = Alignment.TopCenter,
                                offset = IntOffset(0, -up),
                                onDismissRequest = { showVol = false },
                                properties = PopupProperties(focusable = true)
                            ) {
                                Row(
                                    Modifier.width(270.dp).clip(RoundedCornerShape(26.dp))
                                        .background(Color(0xFF2A2C30)).padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        if (vol == 0) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                        contentDescription = null, tint = Dim, modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    PillSlider(
                                        value = vol.toFloat(),
                                        onChange = { v ->
                                            val n = v.roundToInt().coerceIn(0, maxVol)
                                            if (n != vol) {
                                                vol = n
                                                am.setStreamVolume(AudioManager.STREAM_MUSIC, n, 0)
                                            }
                                        },
                                        range = 0f..maxVol.toFloat(),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("${vol * 100 / maxVol}%", color = Fg, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                    TextButton(onClick = onApps) { Text("Apps", color = Dim) }
                }
            }
        }
    }

    /** Progress bar you can drag (or tap) to move forward or back in the song. */
    @Composable
    private fun SeekBar(
        frac: Float, drag: Float?, onDrag: (Float?) -> Unit, onSeek: (Float) -> Unit,
        enabled: Boolean, modifier: Modifier
    ) {
        var widthPx by remember { mutableIntStateOf(1) }
        var last by remember { mutableStateOf<Float?>(null) }
        val shown = (drag ?: frac).coerceIn(0f, 1f)
        Box(
            modifier
                .height(30.dp)
                .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
                .pointerInput(enabled) {
                    if (enabled) detectTapGestures { o -> onSeek((o.x / widthPx).coerceIn(0f, 1f)) }
                }
                .pointerInput(enabled) {
                    if (enabled) detectHorizontalDragGestures(
                        onDragStart = { o ->
                            val v = (o.x / widthPx).coerceIn(0f, 1f)
                            last = v
                            onDrag(v)
                        },
                        onDragEnd = {
                            val v = last
                            last = null
                            if (v != null) onSeek(v) else onDrag(null)
                        },
                        onDragCancel = { last = null; onDrag(null) }
                    ) { change, _ ->
                        change.consume()
                        val v = (change.position.x / widthPx).coerceIn(0f, 1f)
                        last = v
                        onDrag(v)
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF3A3F47))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(shown).background(Fg))
            }
            val r = with(LocalDensity.current) { 8.dp.roundToPx() }
            Box(
                Modifier
                    .offset { IntOffset((shown * widthPx).roundToInt() - r, 0) }
                    .size(16.dp).clip(CircleShape).background(Fg)
            )
        }
    }

    // ------------------------------------------------------------ nothing playing
    @Composable
    private fun IdleUi(ctx: Context, allowed: Boolean, selected: List<String>, onSelect: () -> Unit) {
        val infos = remember(selected) { selected.mapNotNull { appInfo(ctx.packageManager, it) } }
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (allowed) "Nothing is playing" else "Allow notification access so this widget can see and control playback",
                color = Dim, textAlign = TextAlign.Center
            )
            if (!allowed) {
                Spacer(Modifier.height(8.dp))
                Button(onClick = {
                    try { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } catch (_: Exception) { }
                }) { Text("Grant access") }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                infos.forEach { app ->
                    Column(
                        Modifier.clickable {
                            try {
                                ctx.packageManager.getLaunchIntentForPackage(app.pkg)?.let { ctx.startActivity(it) }
                            } catch (_: Exception) { }
                        }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (app.icon != null) {
                            Image(app.icon, contentDescription = app.label, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)))
                        } else {
                            Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF2A2A2A)))
                        }
                        Text(app.label, color = Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(64.dp), textAlign = TextAlign.Center)
                    }
                }
                Column(Modifier.clickable { onSelect() }.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF2A2A2A)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add media app", tint = Fg)
                    }
                    Text(if (infos.isEmpty()) "Add app" else "More", color = Dim, fontSize = 12.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }

    // ------------------------------------------------------------ choose media apps
    @Composable
    private fun SelectAppsDialog(ctx: Context, initial: List<String>, onConfirm: (List<String>) -> Unit, onCancel: () -> Unit) {
        var chosen by remember { mutableStateOf(initial.toSet()) }
        var extras by remember { mutableStateOf(listOf<AppInfo>()) }
        var pickAll by remember { mutableStateOf(false) }
        val detected = remember { detectMediaApps(ctx) }
        val list = remember(extras) {
            (detected + extras + initial.mapNotNull { appInfo(ctx.packageManager, it) }).distinctBy { it.pkg }
        }

        AlertDialog(
            onDismissRequest = onCancel,
            title = { Text("Select Media Apps") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("Choose which media apps can be controlled by the Player widget", color = Dim, fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    if (list.isEmpty()) {
                        Text("No media apps were found automatically. Use + to add one.", color = Dim, fontSize = 14.sp)
                    }
                    list.forEach { app ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                chosen = if (app.pkg in chosen) chosen - app.pkg else chosen + app.pkg
                            }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (app.icon != null) {
                                Image(app.icon, contentDescription = null, modifier = Modifier.size(40.dp).clip(CircleShape))
                            } else {
                                Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF2A2A2A)))
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(app.label, color = Fg, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Checkbox(checked = app.pkg in chosen, onCheckedChange = {
                                chosen = if (it) chosen + app.pkg else chosen - app.pkg
                            })
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().clickable { pickAll = true }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF2A2A2A)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = Fg)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text("Other media app", color = Fg)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { onConfirm(chosen.toList()) }) { Text("Confirm") } },
            dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } }
        )

        if (pickAll) {
            val all = remember { allLaunchableApps(ctx) }
            AlertDialog(
                onDismissRequest = { pickAll = false },
                title = { Text("Add an app") },
                text = {
                    LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        items(all, key = { it.pkg }) { app ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    extras = extras + app
                                    chosen = chosen + app.pkg
                                    pickAll = false
                                }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (app.icon != null) {
                                    Image(app.icon, contentDescription = null, modifier = Modifier.size(36.dp).clip(CircleShape))
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(app.label, color = Fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { pickAll = false }) { Text("Close") } }
            )
        }
    }
}
