package app.standbylite

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.standbylite.core.AppSettings
import app.standbylite.core.History
import app.standbylite.core.LocalSettings
import app.standbylite.core.applyShowOverLock
import app.standbylite.ui.AppRoot
import app.standbylite.widgets.StopwatchStore
import app.standbylite.widgets.Widgets

class MainActivity : ComponentActivity() {
    private lateinit var settings: AppSettings

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = AppSettings(applicationContext)
        applyShowOverLock(this, settings.showOverLock.value)
        Widgets.registerAll()
        StopwatchStore.loadAll(settings)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFBFC8D9),
                    onPrimary = Color.Black,
                    background = Color.Black,
                    surface = Color(0xFF161616),
                )
            ) {
                CompositionLocalProvider(LocalSettings provides settings) {
                    AppRoot(this@MainActivity)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // history backup: only checks the date when the app opens, no background work
        PanelService.refresh(this)
        val s = settings
        val appCtx = applicationContext
        // every tab has its own stopwatch and its own backup
        val jobs = s.tabs.mapIndexed { i, t -> Triple(i, t, StopwatchStore.get(s, t.id).daily) }
        Thread { jobs.forEach { (i, t, d) -> History.autoSaveIfDue(appCtx, t, i, d) } }.start()
    }

    override fun onPause() {
        super.onPause()
        // save the stopwatch time before the app can be swiped away from recents
        StopwatchStore.checkpointAll(settings)
        PanelService.refresh(this)
    }
}
