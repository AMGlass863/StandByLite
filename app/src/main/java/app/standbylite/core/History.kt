package app.standbylite.core

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Turns the stopwatch history (day -> milliseconds) of a tab into text files. */
object History {
    const val ROOT_FOLDER = "Standby lite"

    private fun fmt(ms: Long): String {
        val t = ms / 1000
        return "%02d:%02d:%02d".format(t / 3600, (t % 3600) / 60, t % 60)
    }

    fun monthText(daily: Map<Long, Long>, ym: YearMonth, tabName: String = ""): String {
        val sb = StringBuilder()
        sb.append("StandBy Lite - Stopwatch history\n")
        if (tabName.isNotBlank()) sb.append(tabName).append('\n')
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

    fun allText(daily: Map<Long, Long>, tabName: String = ""): String {
        val months = daily.keys.map { YearMonth.from(LocalDate.ofEpochDay(it)) }.distinct().sorted()
        if (months.isEmpty()) return monthText(daily, YearMonth.now(), tabName)
        return months.joinToString("\n-----\n\n") { monthText(daily, it, tabName) }
    }

    fun write(ctx: Context, uri: Uri, text: String): Boolean = try {
        val out = ctx.contentResolver.openOutputStream(uri, "wt")
        if (out == null) false else { out.use { it.write(text.toByteArray(Charsets.UTF_8)) }; true }
    } catch (_: Exception) {
        false
    }

    /** Removes characters that cannot be used in a file or folder name. */
    fun safeName(raw: String, fallback: String): String {
        val c = raw.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_").trim('.', ' ')
        return c.ifEmpty { fallback }
    }

    fun defaultFolderName(index: Int) = "tab${index + 1}"
    fun folderName(t: TabSettings, index: Int) = safeName(t.histFolder.value, defaultFolderName(index))
    fun fileBase(t: TabSettings) = safeName(t.histFile.value, "stopwatch_history")

    /** Where the next file of this tab goes, as text for the person. */
    fun pathLabel(t: TabSettings, index: Int): String {
        val u = t.histUri.value
        return if (u.isBlank()) "Download/$ROOT_FOLDER/${folderName(t, index)}"
        else (Uri.parse(u).lastPathSegment ?: "chosen folder")
    }

    private fun saveToDownloads(ctx: Context, folder: String, name: String, text: String): Boolean {
        if (Build.VERSION.SDK_INT >= 29) {
            val v = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + ROOT_FOLDER + "/" + folder)
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: return false
            return write(ctx, uri, text)
        }
        // Android 8 and 9: needs the storage permission
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "$ROOT_FOLDER/$folder")
        if (!dir.exists() && !dir.mkdirs()) return false
        File(dir, name).writeText(text, Charsets.UTF_8)
        return true
    }

    private fun saveToTree(ctx: Context, tree: Uri, name: String, text: String): Boolean {
        val parent = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val doc = DocumentsContract.createDocument(ctx.contentResolver, parent, "text/plain", name) ?: return false
        return write(ctx, doc, text)
    }

    /** Writes the history file of one tab. Returns where it was saved, or null if it failed. */
    fun saveTab(ctx: Context, t: TabSettings, index: Int, daily: Map<Long, Long>): String? {
        val text = allText(daily, "Tab ${index + 1}")
        val name = fileBase(t) + "_" + LocalDate.now() + ".txt"
        val ok = try {
            val u = t.histUri.value
            if (u.isBlank()) saveToDownloads(ctx, folderName(t, index), name, text)
            else saveToTree(ctx, Uri.parse(u), name, text)
        } catch (_: Exception) {
            false
        }
        return if (ok) pathLabel(t, index) else null
    }

    /**
     * Called when the app opens: no background service, so no battery cost.
     * Writes a new file if this tab's auto save is on and its 7 / 14 / 30 days have passed.
     */
    fun autoSaveIfDue(ctx: Context, t: TabSettings, index: Int, daily: Map<Long, Long>): Boolean {
        if (!t.histAuto.value) return false
        val now = System.currentTimeMillis()
        if (now - t.histLast() < t.histDays.value * 86_400_000L) return false
        if (saveTab(ctx, t, index, daily) == null) return false
        t.setHistLast(now)
        return true
    }
}
