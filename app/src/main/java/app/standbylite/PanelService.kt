package app.standbylite

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import app.standbylite.core.AppSettings
import app.standbylite.widgets.*

fun panelPrefs(c: Context): SharedPreferences = c.getSharedPreferences("panel", Context.MODE_PRIVATE)

private val ICONS by lazy {
    mapOf(
        "←" to R.drawable.p_back, "‹" to R.drawable.p_left, "›" to R.drawable.p_right,
        "▶" to R.drawable.p_play, "⏸" to R.drawable.p_pause, "⏹" to R.drawable.p_stop,
        "⏮" to R.drawable.p_prev, "⏭" to R.drawable.p_next, "♫" to R.drawable.p_music,
        "🔉" to R.drawable.p_voldown, "🔊" to R.drawable.p_volup, "🎚" to R.drawable.p_mix,
        "⏳" to R.drawable.p_sand, "⏱" to R.drawable.p_watch, "⧉" to R.drawable.p_float,
        "⚙" to R.drawable.p_gear, "↺" to R.drawable.p_reset, "⇄" to R.drawable.p_swap
    )
}

/** Notification panel and floating timer. */
class PanelService : Service() {
    companion object {
        fun refresh(c: Context) {
            val i = Intent(c, PanelService::class.java)
            if (panelPrefs(c).getBoolean("on", false)) runCatching { c.startForegroundService(i) }
            else c.stopService(i)
        }
    }

    private var page = ""          // "" = icon row, sw, cd, music, mix
    private var detail = false
    private var tabIndex = 0
    private var floatPage = "sw"
    private var floating: View? = null
    private var pos = Point(40, 200)
    private lateinit var s: AppSettings
    private val handler = Handler(Looper.getMainLooper())
    private val tick = Runnable { render() }

    // music: the icon flips at once, then follows the player's real state
    private var wanted: Boolean? = null
    private var watched: MediaController? = null
    private val watcher = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            if (isPlaying(state) == wanted) wanted = null
            render()
        }
        override fun onMetadataChanged(metadata: android.media.MediaMetadata?) = render()
    }
    private val forget = Runnable { wanted = null; render() }
    private fun isPlaying(p: PlaybackState?) =
        p?.state == PlaybackState.STATE_PLAYING || p?.state == PlaybackState.STATE_BUFFERING
    private fun watch() {
        val c = media()
        if (c?.sessionToken == watched?.sessionToken) return
        watched?.unregisterCallback(watcher)
        watched = c
        c?.registerCallback(watcher, handler)
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Widgets.registerAll()
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("panel", "Panel", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        s = AppSettings(applicationContext)
        show()                     // a foreground service must post at once
        i?.action?.let { act(it) }
        render()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        handler.removeCallbacks(forget)
        watched?.unregisterCallback(watcher)
        removeFloating()
        super.onDestroy()
    }

    private fun tabId() = s.tabs.getOrNull(Math.floorMod(tabIndex, s.tabs.size.coerceAtLeast(1)))?.id ?: 0
    private fun sw() = StopwatchStore.get(s, tabId())
    private fun cd() = CountdownStore.get(s, tabId())
    private fun media(): MediaController? = runCatching {
        val list = getSystemService(MediaSessionManager::class.java)
            .getActiveSessions(ComponentName(this, MediaListenerService::class.java))
        list.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list.firstOrNull()
    }.getOrNull()

    private fun act(a: String) {
        val audio = getSystemService(AudioManager::class.java)
        fun volume(d: Int) = audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, d, 0)
        when (a) {
            "back" -> { page = ""; detail = false }
            "music" -> if (page == "music") detail = true else page = "music"
            "sw", "cd", "mix" -> page = a
            "prevTab" -> tabIndex--
            "nextTab" -> tabIndex++
            "swToggle" -> if (sw().running) sw().stop(s) else sw().start(s)
            "cdToggle" -> cd().toggle()
            "switch" -> floatPage = if (floatPage == "sw") "cd" else "sw"
            "float" -> if (floating != null) removeFloating() else addFloating()
            "prev" -> media()?.transportControls?.skipToPrevious()
            "next" -> media()?.transportControls?.skipToNext()
            "play" -> media()?.let {
                val play = !(wanted ?: isPlaying(it.playbackState))
                if (play) it.transportControls.play() else it.transportControls.pause()
                wanted = play
                handler.removeCallbacks(forget)
                handler.postDelayed(forget, 3000)
            }
            "back10", "fwd10" -> media()?.let {
                val step = if (a == "fwd10") 10_000L else -10_000L
                it.transportControls.seekTo(((it.playbackState?.position ?: 0L) + step).coerceAtLeast(0L))
            }
            "volDown" -> volume(AudioManager.ADJUST_LOWER)
            "volUp" -> volume(AudioManager.ADJUST_RAISE)
            "mixDown" -> mixerVolume(-0.1f)
            "mixUp" -> mixerVolume(0.1f)
            "mixReset" -> { mixerStopAll(); panelPrefs(this).edit().remove("mixLast").apply() }
            "mixToggle" -> if (mixerPlaying().isNotEmpty()) { saveMix(); mixerStopAll() } else lastMix().forEach { mixerPlay(applicationContext, it) }
        }
    }

    private fun saveMix() {
        val on = mixerPlaying()
        if (on.isNotEmpty()) panelPrefs(this).edit().putString("mixLast", on.joinToString(",")).apply()
    }
    private fun lastMix() = panelPrefs(this).getString("mixLast", "").orEmpty().split(",").filter { it.isNotEmpty() }

    private fun pending(a: String): PendingIntent = PendingIntent.getForegroundService(
        this, a.hashCode(), Intent(this, PanelService::class.java).setAction(a),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun openApp() = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
    )

    /** Builds one view of the current page, used by both notification and floating window. */
    private fun panel(float: Boolean): RemoteViews {
        val p = if (float) floatPage else page
        val v = RemoteViews(packageName, if (p == "sw" || p == "cd") R.layout.panel_timer else R.layout.panel)
        listOf(R.id.a, R.id.b, R.id.c, R.id.d, R.id.e, R.id.f, R.id.g, R.id.h, R.id.i, R.id.k, R.id.chrono, R.id.info, R.id.extra)
            .forEach { v.setViewVisibility(it, View.GONE) }
        fun set(id: Int, text: String, action: String? = null) {
            v.setViewVisibility(id, View.VISIBLE)
            val icon = ICONS[text] ?: 0
            v.setTextViewText(id, if (icon == 0) text else "")
            v.setTextViewCompoundDrawables(id, 0, icon, 0, 0)
            if (action != null) v.setOnClickPendingIntent(id, pending(action))
        }
        fun clock(ms: Long, running: Boolean, down: Boolean) {
            v.setViewVisibility(R.id.chrono, View.VISIBLE)
            v.setChronometerCountDown(R.id.chrono, down)
            val now = SystemClock.elapsedRealtime()
            v.setChronometer(R.id.chrono, if (down) now + ms else now - ms, null, running)
        }
        val name = "Tab ${s.tabNumber(tabId()).coerceAtLeast(1)}"
        when (p) {
            "sw", "cd" -> {
                if (float) set(R.id.a, "⇄", "switch") else set(R.id.a, "←", "back")
                set(R.id.b, "‹", "prevTab")
                set(R.id.c, "›", "nextTab")
                if (p == "sw") {
                    set(R.id.info, "Stopwatch · $name")
                    clock(sw().elapsed(), sw().running, false)
                    set(R.id.d, if (sw().running) "⏸" else "▶", "swToggle")
                } else if (!cd().long) {
                    val left = cd().remaining()
                    val going = cd().running && left > 0
                    set(R.id.info, "Countdown · $name" + if (cd().running && left == 0L) " · Done" else "")
                    clock(left, going, true)
                    if (left > 0) set(R.id.d, if (going) "⏸" else "▶", "cdToggle")
                } else {
                    val r = cd().target - System.currentTimeMillis()
                    set(R.id.info, "Calendar countdown · $name")
                    set(R.id.chrono, when {
                        cd().target == 0L -> "No date"
                        r <= 0 -> "Done"
                        r <= 3_600_000L -> "${(r + 59_999) / 60_000}m"
                        else -> "${r / 86_400_000L}d ${r / 3_600_000L % 24}h"
                    })
                }
            }
            "music" -> {
                val c = media()
                set(R.id.a, "←", "back")
                set(R.id.info, c?.metadata?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE) ?: "No music (tap ♫ for details)")
                set(R.id.b, "⏮", "prev")
                set(R.id.c, if (wanted ?: isPlaying(c?.playbackState)) "⏸" else "▶", "play")
                set(R.id.d, "⏭", "next")
                set(R.id.e, "♫", "music")
                if (detail) {
                    v.setViewVisibility(R.id.extra, View.VISIBLE)
                    set(R.id.g, "−10s", "back10"); set(R.id.h, "+10s", "fwd10")
                    set(R.id.i, "🔉", "volDown"); set(R.id.k, "🔊", "volUp")
                }
            }
            "mix" -> {
                saveMix()
                val on = mixerPlaying()
                set(R.id.a, "←", "back")
                set(R.id.info, if (on.isEmpty() && lastMix().isEmpty()) "No sound (start one in the app)" else (if (on.isEmpty()) "Paused: " else "") + on.ifEmpty { lastMix() }.joinToString { it.substringBefore("_v2").replace('_', ' ') })
                set(R.id.b, "🔉", "mixDown"); set(R.id.c, if (on.isEmpty()) "▶" else "⏸", "mixToggle"); set(R.id.d, "🔊", "mixUp")
                set(R.id.e, "↺", "mixReset")
            }
            else -> {
                set(R.id.a, "🎚", "mix"); set(R.id.b, "⏳", "cd"); set(R.id.c, "⏱", "sw"); set(R.id.d, "♫", "music")
                if (panelPrefs(this).getBoolean("float", false)) set(R.id.e, "⧉", "float")
                set(R.id.f, "⚙")
                v.setOnClickPendingIntent(R.id.f, openApp())
            }
        }
        return v
    }

    private fun show() {
        val view = panel(false)
        val n = Notification.Builder(this, "panel")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setStyle(Notification.DecoratedCustomViewStyle())
            .setCustomContentView(view)
            .setCustomBigContentView(view)
            .setOngoing(true).setOnlyAlertOnce(true)
            .setDeleteIntent(pending("repost"))
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(7, n)
    }

    private fun render() {
        handler.removeCallbacks(tick)
        if (!panelPrefs(this).getBoolean("float", false)) removeFloating()
        watch()
        show()
        floating?.let { draw(it as FrameLayout) }
        StopwatchStore.checkpointAll(s)
        val left = if (cd().running) cd().remaining() else 0L
        handler.postDelayed(tick, if (left in 1..30_000L) left + 50 else 30_000L)
    }

    private fun addFloating() {
        if (!Settings.canDrawOverlays(this)) return
        val box = FrameLayout(this)
        val lp = WindowManager.LayoutParams(
            -2, -2, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = pos.x; y = pos.y }
        var dx = 0f
        var dy = 0f
        // drag by the time or name; holding does nothing
        box.tag = View.OnTouchListener { _, e ->
            if (e.action == MotionEvent.ACTION_DOWN) { dx = lp.x - e.rawX; dy = lp.y - e.rawY }
            if (e.action == MotionEvent.ACTION_MOVE) {
                lp.x = (e.rawX + dx).toInt(); lp.y = (e.rawY + dy).toInt()
                pos = Point(lp.x, lp.y)
                getSystemService(WindowManager::class.java).updateViewLayout(box, lp)
            }
            true
        }
        getSystemService(WindowManager::class.java).addView(box, lp)
        floating = box
    }

    private fun removeFloating() {
        floating?.let { getSystemService(WindowManager::class.java).removeView(it) }
        floating = null
    }

    private fun draw(box: FrameLayout) {
        val pr = panelPrefs(this)
        val scale = pr.getFloat("size", 1f)
        val color = pr.getInt("fg", Color.WHITE)
        val bg = pr.getInt("bg", 0xFF141414.toInt())
        val font = pr.getString("font", "").orEmpty()
        val face = if (font.isEmpty()) Typeface.DEFAULT_BOLD else Typeface.createFromAsset(assets, "fonts/$font")
        val view = panel(true).apply(applicationContext, box)
        fun style(x: View) {
            if (x is TextView) {
                x.setTextColor(color); x.typeface = face
                x.textSize = (if (x is Chronometer) 22f else 15f) * scale
                x.layoutParams.height = -2
                x.setPadding(2, 8, 2, 8)
                x.compoundDrawables.forEach { it?.mutate()?.setTint(color) }
            }
            if (x is ViewGroup) for (n in 0 until x.childCount) style(x.getChildAt(n))
        }
        style(view)
        view.background = GradientDrawable().apply {
            setColor((bg and 0xFFFFFF) or ((pr.getFloat("alpha", 0.8f) * 255).toInt() shl 24)); cornerRadius = 48f
            setStroke(2, 0x66FFFFFF)
        }
        val drag = box.tag as View.OnTouchListener
        view.findViewById<View>(R.id.chrono).setOnTouchListener(drag)
        view.findViewById<View>(R.id.info).setOnTouchListener(drag)
        box.removeAllViews()
        box.addView(view, FrameLayout.LayoutParams((280 * scale * resources.displayMetrics.density).toInt(), -2))
    }
}
