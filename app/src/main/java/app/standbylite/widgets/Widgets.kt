package app.standbylite.widgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import app.standbylite.core.LocalTabTheme
import app.standbylite.core.WidgetRegistry

// These follow the font colour chosen in the Theme panel of the current tab.
val Fg: Color @Composable @ReadOnlyComposable get() = LocalTabTheme.current.fg
val Dim: Color @Composable @ReadOnlyComposable get() = LocalTabTheme.current.dim
val Accent: Color @Composable @ReadOnlyComposable get() = LocalTabTheme.current.accent

object Widgets {
    /** Add one line here for every new widget. */
    fun registerAll() {
        listOf(
            ChunkyClockWidget,
            FlipClockWidget,
            StopwatchWidget,
            StopwatchChartWidget,
            CountdownWidget,
            BatteryWidget,
            CalendarWidget,
            MusicWidget,
            AlarmWidget,
        ).forEach { WidgetRegistry.register(it) }
    }
}
