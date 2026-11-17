package app.standbylite.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/**
 * Every widget implements this interface.
 * To add a widget: create a class/object that implements StandbyWidget,
 * then add one line to Widgets.registerAll(). Nothing else changes.
 */
interface StandbyWidget {
    val id: String          // unique, saved in settings
    val title: String       // shown in the picker
    val category: String    // shown in the picker
    @Composable fun Content(modifier: Modifier)
}

object WidgetRegistry {
    private val items = linkedMapOf<String, StandbyWidget>()
    fun register(w: StandbyWidget) { items[w.id] = w }
    fun all(): List<StandbyWidget> = items.values.toList()
    fun get(id: String?): StandbyWidget? = if (id.isNullOrEmpty()) null else items[id]
}

val LocalSettings = staticCompositionLocalOf<AppSettings> { error("AppSettings not provided") }

/** The tab a widget is shown in. Stopwatch and chart use it to keep one stopwatch per tab. */
val LocalTab = staticCompositionLocalOf<TabSettings?> { null }
