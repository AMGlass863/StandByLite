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

class AppSettings(context: Context) {
    private val sp = context.getSharedPreferences("standby_lite", Context.MODE_PRIVATE)

    // ---- general
    val keepScreenOn = BoolPref(sp, "keepOn", true)
    val use24h = BoolPref(sp, "use24h", false)
    val fahrenheit = BoolPref(sp, "fahrenheit", false)
    /** 0 = landscape, 1 = portrait, 2 = auto */
    val orientation = IntPref(sp, "orientation", 0)
    /** minutes without touch before the screen goes black. 0 = never */
    val sleepMinutes = IntPref(sp, "sleepMin", 20)
    /** DayOfWeek value: 1 = Monday ... 6 = Saturday, 7 = Sunday */
    val weekStart = IntPref(sp, "weekStart", 7)

    // ---- layout (edit panel)
    /** how many widgets are on screen at once: 1..4 */
    val layoutCount = IntPref(sp, "layoutCount", 2)
    val zoom = FloatPref(sp, "zoom", 1f)
    val hScale = FloatPref(sp, "hScale", 1f)
    val vScale = FloatPref(sp, "vScale", 1f)

    // ---- yoga (idle full-screen)
    val yogaEnabled = BoolPref(sp, "yoga", false)
    val yogaSlot = IntPref(sp, "yogaSlot", 0)
    val yogaSeconds = IntPref(sp, "yogaSec", 30)

    // ---- design
    val roundness = FloatPref(sp, "round", 28f)
    val innerSpacing = FloatPref(sp, "inner", 12f)
    val outerSpacing = FloatPref(sp, "outer", 12f)

    // ---- border
    val borderOn = BoolPref(sp, "borderOn", true)
    /** 0 = material, 1 = legacy (colorful), 2 = white */
    val borderStyle = IntPref(sp, "borderStyle", 0)
    val borderOpacity = FloatPref(sp, "borderOp", 0.6f)
    val borderThickness = FloatPref(sp, "borderTh", 1f)

    // ---- options
    val showEditHint = BoolPref(sp, "editHint", true)
    val topSpace = BoolPref(sp, "topSpace", false)

    // ---- chart history backup
    val autoSave = BoolPref(sp, "autoSave", false)
    /** save every 7 / 14 / 30 days */
    val autoSaveDays = IntPref(sp, "autoDays", 7)

    // ---- widgets in each of the 4 slots (ordered list of widget ids)
    private fun loadSlot(i: Int, def: String): List<String> =
        (sp.getString("slotList$i", def) ?: def).split(",").filter { it.isNotBlank() }

    val slotLists = mutableStateListOf(
        loadSlot(0, "chunky_clock"),
        loadSlot(1, "calendar"),
        loadSlot(2, ""),
        loadSlot(3, ""),
    )

    fun setSlotList(i: Int, l: List<String>) {
        slotLists[i] = l
        sp.edit().putString("slotList$i", l.joinToString(",")).apply()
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

    // simple key/value store for widgets
    fun getString(k: String, d: String = ""): String = sp.getString(k, d) ?: d
    fun putString(k: String, v: String) { sp.edit().putString(k, v).apply() }
    fun getLong(k: String, d: Long = 0L): Long = sp.getLong(k, d)
    fun putLong(k: String, v: Long) { sp.edit().putLong(k, v).apply() }
}
