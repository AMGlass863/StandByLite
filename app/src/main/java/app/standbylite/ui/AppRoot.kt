package app.standbylite.ui

import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.LocalSettings
import app.standbylite.core.WidgetRegistry
import kotlinx.coroutines.delay

@Composable
fun AppRoot(activity: ComponentActivity) {
    val s = LocalSettings.current
    var showSettings by remember { mutableStateOf(false) }
    var pickerSlot by remember { mutableStateOf<Int?>(null) }
    var asleep by remember { mutableStateOf(false) }
    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // keep screen on
    DisposableEffect(s.keepScreenOn) {
        if (s.keepScreenOn) activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { }
    }

    // orientation
    LaunchedEffect(s.orientation) {
        activity.requestedOrientation = when (s.orientation) {
            0 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // sleep timer: one suspended delay, restarted on every touch (no polling)
    LaunchedEffect(s.sleepMinutes, lastTouch, asleep) {
        if (s.sleepMinutes > 0 && !asleep) {
            delay(s.sleepMinutes * 60_000L)
            asleep = true
        }
    }
    LaunchedEffect(asleep) {
        val lp = activity.window.attributes
        lp.screenBrightness = if (asleep) 0.01f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        activity.window.attributes = lp
    }

    BackHandler(enabled = showSettings) { showSettings = false }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        lastTouch = System.currentTimeMillis()
                    }
                }
            }
    ) {
        if (showSettings) {
            SettingsScreen(onBack = { showSettings = false })
        } else {
            Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (i in 0 until s.slotCount) {
                        Slot(i, Modifier.weight(1f).fillMaxHeight()) { pickerSlot = i }
                    }
                }
                Row(Modifier.fillMaxWidth().height(34.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showSettings = true }) {
                        Text("Settings", color = Color(0xFF666666), fontSize = 12.sp)
                    }
                }
            }
        }

        pickerSlot?.let { i ->
            WidgetPicker(slot = i, onDismiss = { pickerSlot = null })
        }

        if (asleep) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            asleep = false
                            lastTouch = System.currentTimeMillis()
                        }
                    }
            )
        }
    }
}

@Composable
private fun Slot(index: Int, modifier: Modifier, onPick: () -> Unit) {
    val s = LocalSettings.current
    val w = WidgetRegistry.get(s.slots.getOrNull(index))
    Box(
        modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF101010))
            .pointerInput(Unit) { detectTapGestures(onLongPress = { onPick() }) },
        contentAlignment = Alignment.Center
    ) {
        if (w == null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Empty slot", color = Color(0xFF9AA0A6))
                Button(onClick = onPick) { Text("Add widget") }
            }
        } else {
            w.Content(Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun WidgetPicker(slot: Int, onDismiss: () -> Unit) {
    val s = LocalSettings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("Choose a widget") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                WidgetRegistry.all().forEach { w ->
                    TextButton(onClick = { s.setSlot(slot, w.id); onDismiss() }) {
                        Text("${w.title}  ·  ${w.category}")
                    }
                }
                TextButton(onClick = { s.setSlot(slot, ""); onDismiss() }) { Text("Clear this slot") }
            }
        }
    )
}
