package app.standbylite.core

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Turns the stopwatch history (day -> milliseconds) into text files. */
object History {
    private fun fmt(ms: Long): String {
        val t = ms / 1000
        return "%02d:%02d:%02d".format(t / 3600, (t % 3600) / 60, t % 60)
    }

    fun monthText(daily: Map<Long, Long>, ym: YearMonth): String {
        val sb = StringBuilder()
        sb.append("StandBy Lite - Stopwatch history\n")
        sb.append("Month: ").append(ym.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)).append(' ').append(ym.year).append("\n\n")
        var total = 0L
        for (day in 1..ym.lengthOfMonth()) {
            val d = ym.atDay(day)
            val ms = daily[d.toEpochDay()] ?: 0L
            total += ms
            sb.append(d).append("  ")
                .append(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)).append("  ")
                .append(fmt(ms)).append('\n')
        }
        sb.append("\nTotal: ").append(fmt(total)).append('\n')
        return sb.toString()
    }

    fun allText(daily: Map<Long, Long>): String {
        val months = daily.keys.map { YearMonth.from(LocalDate.ofEpochDay(it)) }.distinct().sorted()
        if (months.isEmpty()) return monthText(daily, YearMonth.now())
        return months.joinToString("\n-----\n\n") { monthText(daily, it) }
    }

    fun write(ctx: Context, uri: Uri, text: String): Boolean = try {
        val out = ctx.contentResolver.openOutputStream(uri, "wt")
        if (out == null) false else { out.use { it.write(text.toByteArray(Charsets.UTF_8)) }; true }
    } catch (_: Exception) {
        false
    }

    /**
     * Writes a new history file into the folder the user picked (Settings > Chart history backup).
     * Called when the app opens: no background service, so no battery cost.
     */
    fun autoSaveIfDue(ctx: Context, s: AppSettings, daily: Map<Long, Long>, force: Boolean = false): Boolean {
        if (!force && !s.autoSave.value) return false
        val uriStr = s.getString("autosave_uri")
        if (uriStr.isBlank()) return false
        val now = System.currentTimeMillis()
        if (!force && now - s.getLong("autosave_last", 0L) < s.autoSaveDays.value * 86_400_000L) return false
        return try {
            val tree = Uri.parse(uriStr)
            val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            val doc = DocumentsContract.createDocument(
                ctx.contentResolver, parent, "text/plain", "stopwatch_history_${LocalDate.now()}.txt"
            )
            if (doc != null && write(ctx, doc, allText(daily))) {
                s.putLong("autosave_last", now)
                true
            } else false
        } catch (_: Exception) {
            false
        }
    }
}
