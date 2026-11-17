package app.standbylite.core

import android.graphics.Typeface
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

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
    val font: FontFamily? = null,
    /** text thickness 0 = default, 1..9 = 100..900 */
    val level: Int = 0
) {
    /** null = every widget keeps its own weight */
    val weight: FontWeight? get() = if (level in 1..9) FontWeight(level * 100) else null
}

val LocalTabTheme = compositionLocalOf { TabTheme() }

/** The text and card theme of ONE slot of a tab. */
@Composable
fun rememberSlotTheme(t: TabSettings, slot: Int): TabTheme {
    val i = slot.coerceIn(0, 3)
    val fc = t.slotFontColor[i].value
    val cc = t.slotCardColor[i].value
    val fi = t.slotFontStyle[i].value
    val lv = t.slotThickness[i].value
    return remember(fc, cc, fi, lv) {
        val custom = fc != 0
        val fg = if (custom) Color(fc) else DefaultFg
        TabTheme(
            fg = fg,
            dim = if (custom) fg.copy(alpha = 0.65f) else DefaultDim,
            accent = if (custom) fg else DefaultAccent,
            card = Color(cc),
            customFont = custom,
            customCard = cc != DEFAULT_CARD,
            font = AppFonts.family(fi, lv),
            level = lv
        )
    }
}

/** Fonts that already exist inside Android, so the app stays small. */
object AppFonts {
    /** face = Android's name for the font, null = the normal app font */
    private class Entry(val name: String, val face: String?)

    private val entries = listOf(
        Entry("Default", null),
        Entry("Light", "sans-serif-light"),
        Entry("Thin", "sans-serif-thin"),
        Entry("Medium", "sans-serif-medium"),
        Entry("Black", "sans-serif-black"),
        Entry("Condensed", "sans-serif-condensed"),
        Entry("Condensed Light", "sans-serif-condensed-light"),
        Entry("Small Caps", "sans-serif-smallcaps"),
        Entry("Serif", "serif"),
        Entry("Mono", "monospace"),
        Entry("Serif Mono", "serif-monospace"),
        Entry("Casual", "casual"),
        Entry("Cursive", "cursive"),
    )

    val names: List<String> = entries.map { it.name }
    private val cache = HashMap<Int, FontFamily?>()

    /** level = text thickness 0..9 (0 = the font as it is) */
    fun family(i: Int, level: Int = 0): FontFamily? {
        val idx = i.coerceIn(0, entries.size - 1)
        val lv = level.coerceIn(0, 9)
        val key = idx * 10 + lv
        if (cache.containsKey(key)) return cache[key]
        val face = entries[idx].face
        val fam: FontFamily? = if (face == null) null else try {
            val base = Typeface.create(face, Typeface.NORMAL)
            val tf = when {
                lv == 0 -> base
                Build.VERSION.SDK_INT >= 28 -> Typeface.create(base, lv * 100, false)
                else -> Typeface.create(base, if (lv >= 6) Typeface.BOLD else Typeface.NORMAL)
            }
            FontFamily(tf)
        } catch (_: Throwable) { null }
        cache[key] = fam
        return fam
    }
}
