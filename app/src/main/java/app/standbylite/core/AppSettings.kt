package app.standbylite.core

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class BoolPref(private val sp: SharedPreferences, private val key: String, val default: Boolean) {
    var value by mutableStateOf(sp.getBoolean(key, default))
        private set
    fun set(v: Boolean) { value = v; sp.edit().putBoolean(key, v).apply() }
    fun reset() = set(default)
}

class IntPref(private val sp: SharedPreferences, private val key: String, val default: Int) {
    var value by mutableIntStateOf(sp.getInt(key, default))
        private set
    fun set(v: Int) { value = v; sp.edit().putInt(key, v).apply() }
    fun reset() = set(default)
}

class FloatPref(private val sp: SharedPreferences, private val key: String, val default: Float) {
    var value by mutableFloatStateOf(sp.getFloat(key, default))
        private set
    fun set(v: Float) { value = v; sp.edit().putFloat(key, v).apply() }
    fun reset() = set(default)
}

class StrPref(private val sp: SharedPreferences, private val key: String, val default: String) {
    var value by mutableStateOf(sp.getString(key, default) ?: default)
        private set
    fun set(v: String) { value = v; sp.edit().putString(key, v).apply() }
    fun reset() = set(default)
}

/** Default card colour (dark grey). */
const val DEFAULT_CARD: Int = 0xFF101010.toInt()

/**
 * Everything that belongs to ONE tab: layout, yoga, design, border, widgets and theme.
 * The first tab (id 0) keeps the old preference keys, so nothing is lost when updating.
 */
class TabSettings(private val sp: SharedPreferences, val id: Int) {
    private val sfx = if (id == 0) "" else "_t$id"
    private fun k(base: String) = base + sfx

    // ---- layout
    /** how many widgets are on screen at once: 1..4 */
    val layoutCount = IntPref(sp, k("layoutCount"), 2)
    val zoom = FloatPref(sp, k("zoom"), 1f)
    val hScale = FloatPref(sp, k("hScale"), 1f)
    val vScale = FloatPref(sp, k("vScale"), 1f)

    // ---- yoga (idle full-screen)
    val yogaEnabled = BoolPref(sp, k("yoga"), false)
    val yogaSlot = IntPref(sp, k("yogaSlot"), 0)
    val yogaSeconds = IntPref(sp, k("yogaSec"), 30)

    // ---- design
    val roundness = FloatPref(sp, k("round"), 28f)
    val innerSpacing = FloatPref(sp, k("inner"), 12f)
    val outerSpacing = FloatPref(sp, k("outer"), 12f)

    // ---- border
    val borderOn = BoolPref(sp, k("borderOn"), true)
    /** 0 = material, 1 = legacy (colorful), 2 = white */
    val borderStyle = IntPref(sp, k("borderStyle"), 0)
    val borderOpacity = FloatPref(sp, k("borderOp"), 0.6f)
    val borderThickness = FloatPref(sp, k("borderTh"), 1f)

    // ---- theme
    /** 0 = solid colour, 1 = picture from the phone */
    val bgMode = IntPref(sp, k("bgMode"), 0)
    val bgColor = IntPref(sp, k("bgColor"), 0xFF000000.toInt())
    // Text and card belong to each slot (0..3) of this tab. The background above is shared by the tab.
    // The old tab-wide values are used as the starting value, so nothing is lost when updating.
    /** font colour, 0 = default (every widget keeps its own colours) */
    val slotFontColor = List(4) { i -> IntPref(sp, k("sFont$i"), sp.getInt(k("fontColor"), 0)) }
    /** card colour, 0x00000000 = no card (transparent) */
    val slotCardColor = List(4) { i -> IntPref(sp, k("sCard$i"), sp.getInt(k("cardColor"), DEFAULT_CARD)) }
    val slotFontStyle = List(4) { i -> IntPref(sp, k("sStyle$i"), sp.getInt(k("fontStyle"), 0)) }
    /**
     * text thickness 0..100. 50 (the middle) = every text keeps its original look,
     * lower = thinner, higher = thicker.
     */
    val slotThickness = List(4) { i -> IntPref(sp, k("sThk$i"), 50) }
    fun resetSlotTheme(i: Int) {
        slotFontColor[i].set(0); slotCardColor[i].set(DEFAULT_CARD)
        slotFontStyle[i].set(0); slotThickness[i].set(50)
    }

    // ---- stopwatch history backup: every tab has its own stopwatch, so its own backup settings.
    // The first tab (id 0) starts with the values of the old, app-wide backup setting.
    val histAuto = BoolPref(sp, k("hAuto"), if (id == 0) sp.getBoolean("autoSave", false) else false)
    /** save every 7 / 14 / 30 days */
    val histDays = IntPref(sp, k("hDays"), if (id == 0) sp.getInt("autoDays", 7) else 7)
    /** "" = the default folder Download/Standby lite/<folder name>, otherwise a folder the person picked */
    val histUri = StrPref(sp, k("hUri"), if (id == 0) (sp.getString("autosave_uri", "") ?: "") else "")
    /** "" = tab1, tab2 ... (the number of the tab) */
    val histFolder = StrPref(sp, k("hFolder"), "")
    /** "" = stopwatch_history */
    val histFile = StrPref(sp, k("hFile"), "")
    fun histLast(): Long = sp.getLong(k("hLast"), if (id == 0) sp.getLong("autosave_last", 0L) else 0L)
    fun setHistLast(v: Long) { sp.edit().putLong(k("hLast"), v).apply() }
    var bgUri by mutableStateOf(sp.getString(k("bgUri"), "") ?: "")
        private set
    fun changeBgUri(v: String) {
        bgUri = v; sp.edit().putString(k("bgUri"), v).apply()
        resetPhotoEdit()
    }
    // picture editing (crop frame = the screen)
    val bgScale = FloatPref(sp, k("bgScale"), 1f)
    val bgOffX = FloatPref(sp, k("bgOffX"), 0f)
    val bgOffY = FloatPref(sp, k("bgOffY"), 0f)
    val bgRot = IntPref(sp, k("bgRot"), 0)
    val bgAlpha = FloatPref(sp, k("bgAlpha"), 1f)
    val bgBlur = FloatPref(sp, k("bgBlur"), 0f)
    fun resetPhotoEdit() {
        bgScale.reset(); bgOffX.reset(); bgOffY.reset(); bgRot.reset(); bgAlpha.reset(); bgBlur.reset()
    }

    fun resetTheme() {
        bgMode.reset(); bgColor.reset()
        for (i in 0 until 4) resetSlotTheme(i)
        changeBgUri("")
    }

    // ---- widgets in each of the 4 slots (ordered list of widget ids)
    private fun loadSlot(i: Int, def: String): List<String> =
        (sp.getString(k("slotList$i"), def) ?: def).split(",").filter { it.isNotBlank() }

    val slotLists = mutableStateListOf(
        loadSlot(0, if (id == 0) "chunky_clock" else ""),
        loadSlot(1, if (id == 0) "calendar" else ""),
        loadSlot(2, ""),
        loadSlot(3, ""),
    )

    fun setSlotList(i: Int, l: List<String>) {
        slotLists[i] = l
        sp.edit().putString(k("slotList$i"), l.joinToString(",")).apply()
    }
    fun addWidget(i: Int, id: String) = setSlotList(i, slotLists[i] + id)
    fun removeWidget(i: Int, idx: Int) {
        val l = slotLists[i].toMutableList()
        if (idx in l.indices) { l.removeAt(idx); setSlotList(i, l) }
    }
    fun replaceWidget(i: Int, idx: Int, id: String) {
        val l = slotLists[i].toMutableList()
        if (idx in l.indices) { l[idx] = id; setSlotList(i, l) }
    }
    fun moveWidget(i: Int, from: Int, to: Int) {
        val l = slotLists[i].toMutableList()
        if (from !in l.indices || to !in l.indices) return
        val x = l.removeAt(from)
        l.add(to, x)
        setSlotList(i, l)
    }
}

class AppSettings(context: Context) {
    private val sp = context.getSharedPreferences("standby_lite", Context.MODE_PRIVATE)

    // ---- general (shared by all tabs)
    val keepScreenOn = BoolPref(sp, "keepOn", true)
    val use24h = BoolPref(sp, "use24h", false)
    val fahrenheit = BoolPref(sp, "fahrenheit", false)
    /** 0 = landscape, 1 = portrait, 2 = auto */
    val orientation = IntPref(sp, "orientation", 0)
    /** minutes without touch before the screen goes black. 0 = never */
    val sleepMinutes = IntPref(sp, "sleepMin", 20)
    /** DayOfWeek value: 1 = Monday ... 6 = Saturday, 7 = Sunday */
    val weekStart = IntPref(sp, "weekStart", 7)

    // ---- options
    val showEditHint = BoolPref(sp, "editHint", true)
    val topSpace = BoolPref(sp, "topSpace", false)

    // ---- show the app first when the phone is switched on while locked
    val showOverLock = BoolPref(sp, "overLock", true)

    // ---- advanced burn-in protection
    val burnIn = BoolPref(sp, "burnIn", false)
    /** darkness of the dimmed pixels, 0.05 .. 0.6 */
    val burnInIntensity = FloatPref(sp, "burnInInt", 0.25f)

    // ---- low brightness (its own switch; it used to be part of the burn-in protection,
    // so the old burn-in values are the starting values)
    val lowBrightOn = BoolPref(sp, "lowBrightOn", sp.getBoolean("burnIn", false))
    /** seconds without touch before the brightness changes */
    val lowBrightSeconds = IntPref(sp, "lowBrightSec", sp.getInt("burnInSec", 120))
    /** screen brightness after that time, 0.01 .. 1.0 (1% .. 100%) */
    val lowBrightness = FloatPref(sp, "lowBright", 0.04f)

    // ---- system bars (some phones show them after a volume change and never hide them again)
    val showStatusBar = BoolPref(sp, "showStatusBar", false)
    val showNavBar = BoolPref(sp, "showNavBar", false)

    // ---- tabs
    private fun loadTabIds(): List<Int> {
        val l = (sp.getString("tabIds", "0") ?: "0").split(",").mapNotNull { it.trim().toIntOrNull() }
        return if (l.isEmpty()) listOf(0) else l
    }

    val tabs = mutableStateListOf<TabSettings>().also { list ->
        loadTabIds().forEach { list.add(TabSettings(sp, it)) }
    }

    private fun saveTabIds() {
        sp.edit().putString("tabIds", tabs.joinToString(",") { it.id.toString() }).apply()
    }

    /** Adds an empty tab and returns its index. */
    fun addTab(): Int {
        val next = sp.getInt("nextTabId", (tabs.maxOfOrNull { it.id } ?: 0) + 1)
        tabs.add(TabSettings(sp, next))
        sp.edit().putInt("nextTabId", next + 1).apply()
        saveTabIds()
        return tabs.size - 1
    }

    /** 1, 2, 3 ... the position of a tab (0 if it does not exist) */
    fun tabNumber(tabId: Int): Int = tabs.indexOfFirst { it.id == tabId } + 1

    fun moveTab(from: Int, to: Int) {
        if (from !in tabs.indices || to !in tabs.indices || from == to) return
        val t = tabs.removeAt(from)
        tabs.add(to, t)
        saveTabIds()
    }

    fun removeTab(index: Int) {
        if (tabs.size <= 1 || index !in tabs.indices) return
        tabs.removeAt(index)
        saveTabIds()
    }

    // simple key/value store for widgets
    fun getString(k: String, d: String = ""): String = sp.getString(k, d) ?: d
    fun putString(k: String, v: String) { sp.edit().putString(k, v).apply() }
    fun getLong(k: String, d: Long = 0L): Long = sp.getLong(k, d)
    fun putLong(k: String, v: Long) { sp.edit().putLong(k, v).apply() }
}
