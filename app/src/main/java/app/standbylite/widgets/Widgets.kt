package app.standbylite.widgets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.standbylite.core.LocalTabTheme
import app.standbylite.core.WidgetRegistry

// These follow the font colour chosen in the Theme panel of the current tab.
val Fg: Color @Composable @ReadOnlyComposable get() = LocalTabTheme.current.fg
val Dim: Color @Composable @ReadOnlyComposable get() = LocalTabTheme.current.dim
val Accent: Color @Composable @ReadOnlyComposable get() = LocalTabTheme.current.accent

/**
 * Weight of a text. `default` is the text's original weight; the slot's thickness slider moves it
 * (middle = original, lower = thinner, higher = thicker).
 */
@Composable
@ReadOnlyComposable
fun fw(default: FontWeight): FontWeight = LocalTabTheme.current.fontWeightFor(default.weight)

/** The font of a text with this original weight (fonts other than Default carry their weight inside). */
@Composable
@ReadOnlyComposable
fun ff(default: FontWeight): FontFamily? = LocalTabTheme.current.familyFor(default.weight)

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
            MixerWidget,
            AlarmWidget,
        ).forEach { WidgetRegistry.register(it) }
    }
}
