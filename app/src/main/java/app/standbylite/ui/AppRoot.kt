package app.standbylite.ui

import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import app.standbylite.core.LocalSettings
import app.standbylite.widgets.Fg
import kotlinx.coroutines.delay

/** slot = which slot, replaceIndex = null for "add", otherwise the page to replace */
data class PickerRequest(val slot: Int, val replaceIndex: Int?)

@Composable
fun AppRoot(activity: ComponentActivity) {
    val s = LocalSettings.current
    var showSettings by remember { mutableStateOf(false) }
    var showSheet by remember { mutableStateOf(false) }
    var editorSlot by remember { mutableStateOf<Int?>(null) }
    var editorPage by remember { mutableIntStateOf(0) }
    var reorderSlot by remember { mutableStateOf<Int?>(null) }
    var picker by remember { mutableStateOf<PickerRequest?>(null) }
    var asleep by remember { mutableStateOf(false) }
    var yogaActive by remember { mutableStateOf(false) }
    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pencilVisible by remember { mutableStateOf(s.showEditHint.value) }
    var pencilTick by remember { mutableIntStateOf(0) }

    // keep screen on
    val keepOn = s.keepScreenOn.value
    DisposableEffect(keepOn) {
        if (keepOn) activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { }
    }

    // orientation
    val orient = s.orientation.value
    LaunchedEffect(orient) {
        activity.requestedOrientation = when (orient) {
            0 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            1 -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // black screen after no touch: one suspended delay, restarted on every touch (no polling)
    val sleepMin = s.sleepMinutes.value
    LaunchedEffect(sleepMin, lastTouch, asleep) {
        if (sleepMin > 0 && !asleep) {
            delay(sleepMin * 60_000L)
            asleep = true
        }
    }
    LaunchedEffect(asleep) {
        val lp = activity.window.attributes
        lp.screenBrightness = if (asleep) 0.01f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        activity.window.attributes = lp
    }

    // the pencil hides itself a few seconds after it appeared
    LaunchedEffect(pencilVisible, pencilTick) {
        if (pencilVisible) {
            delay(4000)
            pencilVisible = false
        }
    }

    // yoga: after some idle time the chosen slot fills the screen
    val busy = showSettings || showSheet || editorSlot != null || reorderSlot != null || picker != null
    val yogaOn = s.yogaEnabled.value
    val yogaSecs = s.yogaSeconds.value
    LaunchedEffect(yogaOn, yogaSecs, lastTouch, yogaActive, busy) {
        if (yogaOn && !yogaActive && !busy) {
            delay(yogaSecs * 1000L)
            yogaActive = true
        }
    }

    BackHandler(enabled = picker != null) { picker = null }
    BackHandler(enabled = reorderSlot != null && picker == null) { reorderSlot = null }
    BackHandler(enabled = editorSlot != null && reorderSlot == null && picker == null) { editorSlot = null }
    BackHandler(enabled = showSheet) { showSheet = false }
    BackHandler(enabled = showSettings) { showSettings = false }
    BackHandler(enabled = yogaActive) { yogaActive = false }

    BoxWithConstraints(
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
        val portrait = maxHeight > maxWidth

        if (showSettings) {
            SettingsScreen(onBack = { showSettings = false })
        } else {
            Box(Modifier.fillMaxSize().padding(top = if (s.topSpace.value) 48.dp else 0.dp)) {
                WidgetArea(
                    onAdd = { slot -> picker = PickerRequest(slot, null) },
                    // one tap: show the pencil (it opens Layout, Yoga, Design, Border, Options)
                    onTap = { pencilVisible = true; pencilTick++ },
                    // long press: edit the widgets of this slot
                    onLongPress = { slot, page ->
                        val n = s.slotLists[slot].size
                        if (n == 0) {
                            picker = PickerRequest(slot, null)
                        } else {
                            editorPage = page.coerceIn(0, n - 1)
                            editorSlot = slot
                        }
                    },
                    onSettings = { showSettings = true }
                )
            }

            if (pencilVisible && !showSheet) {
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0xDD2A2A2A))
                        .clickable { pencilVisible = false; showSheet = true },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Edit, contentDescription = "Edit layout and design", tint = Fg) }
            }

            if (showSheet) {
                EditSheet(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(if (portrait) 0.96f else 0.7f)
                        .fillMaxHeight(if (portrait) 0.5f else 0.72f)
                        .padding(bottom = 8.dp),
                    onClose = { showSheet = false },
                    onOpenSettings = { showSheet = false; showSettings = true }
                )
            }

            editorSlot?.let { slot ->
                SlotEditor(
                    slot = slot,
                    startPage = editorPage,
                    onAdd = { picker = PickerRequest(slot, null) },
                    onReplace = { idx -> picker = PickerRequest(slot, idx) },
                    onReorder = { reorderSlot = slot },
                    onDone = { editorSlot = null }
                )
            }

            reorderSlot?.let { slot ->
                ReorderScreen(slot = slot, onDone = { reorderSlot = null })
            }

            picker?.let { req ->
                WidgetPicker(
                    title = if (req.replaceIndex == null) "Add a widget" else "Replace a widget",
                    onPick = { w ->
                        val idx = req.replaceIndex
                        if (idx == null) {
                            s.addWidget(req.slot, w.id)
                            editorPage = s.slotLists[req.slot].size - 1
                            editorSlot = req.slot
                        } else {
                            s.replaceWidget(req.slot, idx, w.id)
                        }
                        picker = null
                    },
                    onClose = { picker = null }
                )
            }
        }

        if (yogaActive && !busy) {
            FullscreenSlot(
                index = s.yogaSlot.value.coerceIn(0, 3),
                onExit = { yogaActive = false; lastTouch = System.currentTimeMillis() }
            )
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
