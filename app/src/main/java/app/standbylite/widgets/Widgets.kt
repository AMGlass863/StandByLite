package app.standbylite.widgets

import androidx.compose.ui.graphics.Color
import app.standbylite.core.WidgetRegistry

val Fg = Color(0xFFE8EAED)
val Dim = Color(0xFF9AA0A6)
val Accent = Color(0xFFBFC8D9)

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
