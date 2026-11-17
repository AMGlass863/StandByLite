package app.standbylite.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import app.standbylite.core.History
import app.standbylite.core.LocalSettings
import app.standbylite.core.TabSettings
import app.standbylite.widgets.Dim
import app.standbylite.widgets.Fg
import app.standbylite.widgets.StopwatchStore

/** Settings > Chart history backup. Every tab has its own stopwatch, so every tab has its own backup. */
@Composable
fun HistorySettings() {
    val s = LocalSettings.current
    val ctx = LocalContext.current
    var sel by remember { mutableIntStateOf(0) }
    val handler = remember { Handler(Looper.getMainLooper()) }
    val idx = sel.coerceIn(0, s.tabs.size - 1)
    val t = s.tabs[idx]

    fun toast(msg: String) { handler.post { Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show() } }

    fun runSave(tab: TabSettings, i: Int) {
        val d = StopwatchStore.get(s, tab.id).daily
        val app = ctx.applicationContext
        Thread {
            val where = History.saveTab(app, tab, i, d)
            if (where != null) {
                tab.setHistLast(System.currentTimeMillis())
                toast("Saved in $where")
            } else toast("Could not save the history file")
        }.start()
    }

    fun needsPermission(tab: TabSettings): Boolean =
        Build.VERSION.SDK_INT < 29 && tab.histUri.value.isBlank() &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) toast("Without this permission the file cannot be saved in the Download folder. Choose another folder instead.")
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) { }
            s.tabs.getOrNull(sel.coerceIn(0, s.tabs.size - 1))?.histUri?.set(uri.toString())
            toast("Folder chosen")
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Chart history backup", color = Fg, fontSize = 18.sp)
        Text("Every tab has its own stopwatch, so every tab saves its own history file.", color = Dim, fontSize = 13.sp)
        ChipRow(s.tabs.indices.map { "Tab ${it + 1}" }, idx) { sel = it }

        key(t.id) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Auto save history", color = Fg, fontSize = 16.sp)
                    Text("Saves the stopwatch history of Tab ${idx + 1} as a .txt file", color = Dim, fontSize = 13.sp)
                }
                Switch(checked = t.histAuto.value, onCheckedChange = { on ->
                    t.histAuto.set(on)
                    if (on) {
                        if (needsPermission(t)) permLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        else runSave(t, idx)
                    }
                })
            }

            Text("Save path: " + History.pathLabel(t, idx), color = Fg, fontSize = 14.sp)

            if (t.histUri.value.isBlank()) {
                OutlinedTextField(
                    value = t.histFolder.value,
                    onValueChange = { t.histFolder.set(it) },
                    label = { Text("Folder name (inside Download/${History.ROOT_FOLDER})") },
                    placeholder = { Text(History.defaultFolderName(idx)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { folderPicker.launch(null) }) { Text("Choose another folder") }
                if (t.histUri.value.isNotBlank()) {
                    TextButton(onClick = { t.histUri.set("") }) { Text("Use default folder") }
                }
            }
            OutlinedTextField(
                value = t.histFile.value,
                onValueChange = { t.histFile.set(it) },
                label = { Text("File name (the date is added)") },
                placeholder = { Text("stopwatch_history") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Save every", color = Fg, fontSize = 16.sp)
            val dayValues = listOf(7, 14, 30)
            ChipRow(listOf("7 days", "14 days", "30 days"), dayValues.indexOf(t.histDays.value).coerceAtLeast(0)) {
                t.histDays.set(dayValues[it])
            }
            Button(onClick = {
                if (needsPermission(t)) permLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                else runSave(t, idx)
            }) { Text("Save now") }
        }
    }
}
