package app.standbylite.widgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import app.standbylite.core.LocalTabTheme
import app.standbylite.core.WidgetRegistry

// These follow the font colour chosen in the Theme panel of the current tab.
val Fg: Color @Composable @ReadOnlyComposable get() = LocalTabTheme.current.fg
val Dim: Color @Composable @ReadOnlyComposable get() = LocalTabTheme.current.dim
val Accent: Color @Composable @ReadOnlyComposable get() = LocalTabTheme.current.accent

/** Weight of a text: the slot's thickness if the person chose one, else the widget's own. */
@Composable
@ReadOnlyComposable
fun fw(default: FontWeight): FontWeight = LocalTabTheme.current.weight ?: default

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
            RamStorageWidget,
            CalendarWidget,
            MusicWidget,
            AlarmWidget,
        ).forEach { WidgetRegistry.register(it) }
    }
}
