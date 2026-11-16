package app.standbylite.core

import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily

val DefaultFg = Color(0xFFE8EAED)
val DefaultDim = Color(0xFF9AA0A6)
val DefaultAccent = Color(0xFFBFC8D9)

/** Colours and font of one tab. Widgets read Fg / Dim / Accent, which come from here. */
@Immutable
class TabTheme(
    val fg: Color = DefaultFg,
    val dim: Color = DefaultDim,
    val accent: Color = DefaultAccent,
    val card: Color = Color(DEFAULT_CARD),
    /** true when the person picked a font colour (clocks then use it instead of their own colours) */
    val customFont: Boolean = false,
    /** true when the person picked a card colour */
    val customCard: Boolean = false,
    val font: FontFamily? = null
)

val LocalTabTheme = compositionLocalOf { TabTheme() }

@Composable
fun rememberTabTheme(t: TabSettings): TabTheme {
    val fc = t.fontColor.value
    val cc = t.cardColor.value
    val fi = t.fontStyle.value
    return remember(fc, cc, fi) {
        val custom = fc != 0
        val fg = if (custom) Color(fc) else DefaultFg
        TabTheme(
            fg = fg,
            dim = if (custom) fg.copy(alpha = 0.65f) else DefaultDim,
            accent = if (custom) fg else DefaultAccent,
            card = Color(cc),
            customFont = custom,
            customCard = cc != DEFAULT_CARD,
            font = AppFonts.family(fi)
        )
    }
}

/** Fonts that already exist inside Android, so the app stays small. */
object AppFonts {
    private class Entry(val name: String, val make: () -> FontFamily?)

    private fun sys(name: String, style: Int = Typeface.NORMAL): () -> FontFamily? = {
        try { FontFamily(Typeface.create(name, style)) } catch (_: Throwable) { null }
    }

    private val entries = listOf(
        Entry("Default") { null },
        Entry("Light", sys("sans-serif-light")),
        Entry("Thin", sys("sans-serif-thin")),
        Entry("Medium", sys("sans-serif-medium")),
        Entry("Black", sys("sans-serif-black")),
        Entry("Condensed", sys("sans-serif-condensed")),
        Entry("Condensed Light", sys("sans-serif-condensed-light")),
        Entry("Small Caps", sys("sans-serif-smallcaps")),
        Entry("Serif") { FontFamily.Serif },
        Entry("Mono") { FontFamily.Monospace },
        Entry("Serif Mono", sys("serif-monospace")),
        Entry("Casual", sys("casual")),
        Entry("Cursive") { FontFamily.Cursive },
    )

    val names: List<String> = entries.map { it.name }
    private val cache = arrayOfNulls<FontFamily>(entries.size)
    private val done = BooleanArray(entries.size)

    fun family(i: Int): FontFamily? {
        val idx = i.coerceIn(0, entries.size - 1)
        if (!done[idx]) { cache[idx] = entries[idx].make(); done[idx] = true }
        return cache[idx]
    }
}
