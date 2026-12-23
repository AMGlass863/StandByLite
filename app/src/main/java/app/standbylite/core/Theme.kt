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

/** Colours and font of one slot. Widgets read Fg / Dim / Accent, which come from here. */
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
    /** index of the font style in AppFonts */
    val fontIdx: Int = 0,
    /** text thickness 0..100. 50 = every text keeps its original look, lower = thinner, higher = thicker */
    val thick: Int = 50
) {
    /**
     * The weight (100..900) of a text whose own, original weight is w0.
     * In the middle of the slider (50) it is exactly w0. Going to 0 it slowly becomes the thinnest (100),
     * going to 100 it slowly becomes the thickest (900), so every text can use the whole range.
     */
    fun weightFor(w0: Int): Int {
        val base = AppFonts.intrinsic(fontIdx) ?: w0
        val t = ((thick - 50) / 50f).coerceIn(-1f, 1f)
        val w = if (t < 0f) base + t * (base - 100) else base + t * (900 - base)
        return (Math.round(w / 10f) * 10).coerceIn(100, 900)
    }

    fun fontWeightFor(w0: Int): FontWeight = FontWeight(weightFor(w0))

    /** The font for a text whose original weight is w0 (null = the normal app font). */
    fun familyFor(w0: Int): FontFamily? = AppFonts.family(fontIdx, weightFor(w0))

    /** Style for all texts that do not say their own weight (normal weight = 400). */
    val font: FontFamily? get() = familyFor(400)
    val baseWeight: FontWeight? get() = if (thick == 50) null else fontWeightFor(400)
}

val LocalTabTheme = compositionLocalOf { TabTheme() }

/** The text and card theme of ONE slot of a tab. */
@Composable
fun rememberSlotTheme(t: TabSettings, slot: Int): TabTheme {
    val i = slot.coerceIn(0, 3)
    AppFonts.assets = androidx.compose.ui.platform.LocalContext.current.assets
    val fc = t.slotFontColor[i].value
    val cc = t.slotCardColor[i].value
    val fi = t.slotFontStyle[i].value
    val th = t.slotThickness[i].value
    return remember(fc, cc, fi, th) {
        val custom = fc != 0
        val fg = if (custom) Color(fc) else DefaultFg
        TabTheme(
            fg = fg,
            dim = if (custom) fg.copy(alpha = 0.65f) else DefaultDim,
            accent = if (custom) fg else DefaultAccent,
            card = Color(cc),
            customFont = custom,
            customCard = cc != DEFAULT_CARD,
            fontIdx = fi,
            thick = th.coerceIn(0, 100)
        )
    }
}

/** Fonts that already exist inside Android, so the app stays small. */
object AppFonts {
    /** face = Android's name for the font, null = the normal app font. weight = the weight the face itself stands for */
    private class Entry(val name: String, val face: String?, val weight: Int? = null)

    private val entries = listOf(
        Entry("Default", null),
        Entry("Light", "sans-serif-light", 300),
        Entry("Thin", "sans-serif-thin", 100),
        Entry("Medium", "sans-serif-medium", 500),
        Entry("Black", "sans-serif-black", 900),
        Entry("Condensed", "sans-serif-condensed"),
        Entry("Condensed Light", "sans-serif-condensed-light", 300),
        Entry("Small Caps", "sans-serif-smallcaps"),
        Entry("Serif", "serif"),
        Entry("Mono", "monospace"),
        Entry("Serif Mono", "serif-monospace"),
        Entry("Casual", "casual"),
        Entry("Cursive", "cursive"),
    ) + listOf("a.ttf","a0.ttf","a1.ttf","a2.ttf","a3.ttf","a4.ttf","a5.otf","b.ttf","c.ttf","d.ttf","e.ttf","f.ttf","g.otf","h.otf","i.otf","j.ttf","k.TTF","l.otf","m.ttf","n.otf","o.ttf","p.ttf","q.otf","r.ttf","s.ttf","t.otf","u.ttf","v.ttf","w.ttf","x.ttf","y.ttf","z.ttf").map { Entry("Font " + it.substringBeforeLast('.'), "asset:fonts/$it") }

    var assets: android.content.res.AssetManager? = null

    val names: List<String> = entries.map { it.name }
    private val cache = HashMap<Int, FontFamily?>()

    /** The weight a font style stands for by itself (Light = 300 ...), null if it follows the text. */
    fun intrinsic(i: Int): Int? = entries[i.coerceIn(0, entries.size - 1)].weight

    /** weight = 100..900. The normal app font (index 0) returns null: its weight is set on the text. */
    @Synchronized
    fun family(i: Int, weight: Int = 400): FontFamily? {
        val idx = i.coerceIn(0, entries.size - 1)
        val w = weight.coerceIn(100, 900)
        val key = idx * 1000 + w
        if (cache.containsKey(key)) return cache[key]
        val face = entries[idx].face
        val fam: FontFamily? = if (face == null) null else try {
            val own = face.startsWith("asset:")
            val base = if (own) Typeface.createFromAsset(assets, face.removePrefix("asset:")) else Typeface.create(face, Typeface.NORMAL)
            val tf = if (own) base else if (Build.VERSION.SDK_INT >= 28) Typeface.create(base, w, false)
            else Typeface.create(base, if (w >= 600) Typeface.BOLD else Typeface.NORMAL)
            FontFamily(tf)
        } catch (_: Throwable) { null }
        cache[key] = fam
        return fam
    }
}
