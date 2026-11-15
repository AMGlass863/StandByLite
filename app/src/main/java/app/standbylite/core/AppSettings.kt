package app.standbylite.core

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class AppSettings(context: Context) {
    private val sp = context.getSharedPreferences("standby_lite", Context.MODE_PRIVATE)

    var keepScreenOn by mutableStateOf(sp.getBoolean("keepOn", true))
        private set
    var use24h by mutableStateOf(sp.getBoolean("use24h", false))
        private set
    var fahrenheit by mutableStateOf(sp.getBoolean("fahrenheit", false))
        private set
    /** 0 = landscape, 1 = portrait, 2 = auto */
    var orientation by mutableStateOf(sp.getInt("orientation", 0))
        private set
    var slotCount by mutableStateOf(sp.getInt("slotCount", 2))
        private set
    /** minutes without touch before the screen goes black. 0 = never */
    var sleepMinutes by mutableStateOf(sp.getInt("sleepMin", 20))
        private set
    /** DayOfWeek value: 1 = Monday ... 6 = Saturday, 7 = Sunday */
    var weekStart by mutableStateOf(sp.getInt("weekStart", 7))
        private set

    val slots = mutableStateListOf(
        sp.getString("slot0", "flip_clock") ?: "",
        sp.getString("slot1", "calendar") ?: "",
        sp.getString("slot2", "") ?: "",
    )

    fun updateKeepScreenOn(v: Boolean) { keepScreenOn = v; sp.edit().putBoolean("keepOn", v).apply() }
    fun updateUse24h(v: Boolean) { use24h = v; sp.edit().putBoolean("use24h", v).apply() }
    fun updateFahrenheit(v: Boolean) { fahrenheit = v; sp.edit().putBoolean("fahrenheit", v).apply() }
    fun updateOrientation(v: Int) { orientation = v; sp.edit().putInt("orientation", v).apply() }
    fun updateSlotCount(v: Int) { slotCount = v; sp.edit().putInt("slotCount", v).apply() }
    fun updateSleepMinutes(v: Int) { sleepMinutes = v; sp.edit().putInt("sleepMin", v).apply() }
    fun updateWeekStart(v: Int) { weekStart = v; sp.edit().putInt("weekStart", v).apply() }
    fun setSlot(i: Int, id: String) { slots[i] = id; sp.edit().putString("slot$i", id).apply() }

    // simple key/value store for widgets
    fun getString(k: String, d: String = ""): String = sp.getString(k, d) ?: d
    fun putString(k: String, v: String) { sp.edit().putString(k, v).apply() }
    fun getLong(k: String, d: Long = 0L): Long = sp.getLong(k, d)
    fun putLong(k: String, v: Long) { sp.edit().putLong(k, v).apply() }
}
