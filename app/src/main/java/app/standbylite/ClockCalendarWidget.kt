package app.standbylite

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.*
import android.graphics.*
import android.os.Bundle
import android.widget.*
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private const val PREFS = "clock_cal"
private const val GOLD = 0xFFFFC107.toInt()

class ClockCalendarWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = ids.forEach { render(c, m, it) }

    companion object {
        fun render(c: Context, m: AppWidgetManager, id: Int) {
            val dark = c.getSharedPreferences(PREFS, 0).getBoolean("dark$id", true)
            val fg = if (dark) 0xFFCCCCCC.toInt() else 0xFF303030.toInt()
            val v = RemoteViews(c.packageName, R.layout.widget_clock_calendar)
            v.setInt(R.id.root, "setBackgroundResource", if (dark) R.drawable.widget_dark else R.drawable.widget_light)
            v.setTextColor(R.id.date, fg)
            v.setTextColor(R.id.time, fg)
            v.setImageViewBitmap(R.id.calendar, month(fg))
            m.updateAppWidget(id, v)
        }

        private fun month(fg: Int): Bitmap {
            val b = Bitmap.createBitmap(420, 390, Bitmap.Config.ARGB_8888)
            val cv = Canvas(b)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 27f; textAlign = Paint.Align.CENTER }
            val today = LocalDate.now()
            val lead = today.withDayOfMonth(1).dayOfWeek.value % 7
            fun put(s: String, col: Int, y: Float, color: Int) {
                p.color = color
                cv.drawText(s, col * 60f + 30f, y, p)
            }
            put(today.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), 0, 34f, GOLD)
            "SMTWTFS".forEachIndexed { i, ch -> put(ch.toString(), i, 80f, (fg and 0xFFFFFF) or (0x99 shl 24)) }
            for (d in 1..today.lengthOfMonth()) {
                val col = (lead + d - 1) % 7
                val y = 132f + (lead + d - 1) / 7 * 48f
                if (d == today.dayOfMonth) { p.color = GOLD; cv.drawCircle(col * 60f + 30f, y - 9f, 25f, p) }
                val weekend = col == 0 || col == 6
                put("$d", col, y, if (d == today.dayOfMonth) Color.WHITE else if (weekend) (fg and 0xFFFFFF) or (0x66 shl 24) else fg)
            }
            return b
        }
    }
}

/** Asks Dark or Light while the widget is being added. */
class WidgetConfigActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        setResult(RESULT_CANCELED)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 96, 48, 48) }
        listOf("Dark" to true, "Light" to false).forEach { (name, dark) ->
            box.addView(Button(this).apply {
                text = name
                setOnClickListener {
                    getSharedPreferences(PREFS, 0).edit().putBoolean("dark$id", dark).apply()
                    ClockCalendarWidget.render(this@WidgetConfigActivity, AppWidgetManager.getInstance(this@WidgetConfigActivity), id)
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                    finish()
                }
            })
        }
        setContentView(box)
    }
}
