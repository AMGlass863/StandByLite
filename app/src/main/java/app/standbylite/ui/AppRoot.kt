package app.standbylite.ui

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Handler
import android.os.Looper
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.standbylite.core.LocalSettings
import app.standbylite.core.applyShowOverLock
import app.standbylite.widgets.Fg
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** slot = which slot, replaceIndex = null for "add", otherwise the page to replace */
data class PickerRequest(val slot: Int, val replaceIndex: Int?)

/**
 * Pages, left to right:  Settings | Tab 1 | Tab 2 ... | +  (new tab)
 * Everything inside a tab (widgets, layout, yoga, design, border, theme) belongs to that tab only.
 */
@Composable
fun AppRoot(activity: ComponentActivity) {
    val s = LocalSettings.current
    val scope = rememberCoroutineScope()
    var showSheet by remember { mutableStateOf(false) }
    var editorSlot by remember { mutableStateOf<Int?>(null) }
    var editorPage by remember { mutableIntStateOf(0) }
    var reorderSlot by remember { mutableStateOf<Int?>(null) }
    var picker by remember { mutableStateOf<PickerRequest?>(null) }
    var asleep by remember { mutableStateOf(false) }
    var lowDimmed by remember { mutableStateOf(false) }
    var yogaActive by remember { mutableStateOf(false) }
    var lastTouch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pencilVisible by remember { mutableStateOf(s.showEditHint.value) }
    var pencilTick by remember { mutableIntStateOf(0) }
    var goToPage by remember { mutableStateOf<Int?>(null) }
    var photoEdit by remember { mutableStateOf(false) }
    var editTabs by remember { mutableStateOf(false) }

    val pager = rememberPagerState(initialPage = 1, pageCount = { s.tabs.size + 2 })
    val page = pager.currentPage
    val onTab = page in 1..s.tabs.size
    val tabIndex = (page - 1).coerceIn(0, s.tabs.size - 1)
    val tab = s.tabs[tabIndex]

    // jump to a page after the pager has the right number of pages (used by "new tab")
    LaunchedEffect(goToPage) {
        goToPage?.let { pager.animateScrollToPage(it); goToPage = null }
    }
    // a new page: close the idle full-screen and the pencil of the old one
    LaunchedEffect(page) { yogaActive = false }

    // keep screen on
    val keepOn = s.keepScreenOn.value
    DisposableEffect(keepOn) {
        if (keepOn) activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { }
    }

    // status bar / navigation bar: hidden unless switched on. If the phone shows a hidden bar
    // (some phones do after a volume change) it is hidden again after a moment.
    val showStatus = s.showStatusBar.value
    val showNav = s.showNavBar.value
    DisposableEffect(showStatus, showNav) {
        val decor = activity.window.decorView
        val controller = WindowInsetsControllerCompat(activity.window, decor)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        val hideBars = Runnable {
            if (showStatus) controller.show(WindowInsetsCompat.Type.statusBars())
            else controller.hide(WindowInsetsCompat.Type.statusBars())
            if (showNav) controller.show(WindowInsetsCompat.Type.navigationBars())
            else controller.hide(WindowInsetsCompat.Type.navigationBars())
        }
        hideBars.run()
        val handler = Handler(Looper.getMainLooper())
        ViewCompat.setOnApplyWindowInsetsListener(decor) { v, insets ->
            val statusUp = insets.isVisible(WindowInsetsCompat.Type.statusBars())
            val navUp = insets.isVisible(WindowInsetsCompat.Type.navigationBars())
            if ((!showStatus && statusUp) || (!showNav && navUp)) {
                handler.removeCallbacks(hideBars)
                handler.postDelayed(hideBars, 2000)
            }
            ViewCompat.onApplyWindowInsets(v, insets)
        }
        onDispose {
            handler.removeCallbacks(hideBars)
            ViewCompat.setOnApplyWindowInsetsListener(decor, null)
        }
    }

    // show over the lock screen
    val overLock = s.showOverLock.value
    DisposableEffect(overLock) {
        applyShowOverLock(activity, overLock)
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

    // low brightness (own switch): after some idle time the brightness goes to the chosen level,
    // a touch brings it back
    val burnOn = s.burnIn.value
    val lowOn = s.lowBrightOn.value
    val lowSecs = s.lowBrightSeconds.value
    LaunchedEffect(lowOn, lowSecs, lastTouch) {
        lowDimmed = false
        if (lowOn) {
            delay(lowSecs * 1000L)
            lowDimmed = true
        }
    }

    val lowBright = s.lowBrightness.value.coerceIn(0.01f, 1f)
    LaunchedEffect(asleep, lowDimmed, lowOn, lowBright) {
        val lp = activity.window.attributes
        lp.screenBrightness = when {
            asleep -> 0.01f
            lowOn && lowDimmed -> lowBright
            else -> WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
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
    val overlayOpen = showSheet || editorSlot != null || reorderSlot != null || picker != null || photoEdit || editTabs
    val busy = overlayOpen || !onTab
    val yogaOn = tab.yogaEnabled.value
    val yogaSecs = tab.yogaSeconds.value
    LaunchedEffect(yogaOn, yogaSecs, lastTouch, yogaActive, busy) {
        if (yogaOn && !yogaActive && !busy) {
            delay(yogaSecs * 1000L)
            yogaActive = true
        }
    }

    val keyguard = remember { activity.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager }

    // Back, lowest priority first (the last one declared is asked first)
    BackHandler(enabled = true) {
        // locked phone: leave the app so the lock screen shows; otherwise just send it to the back
        if (keyguard.isKeyguardLocked) activity.finish() else activity.moveTaskToBack(true)
    }
    BackHandler(enabled = page == 0) { scope.launch { pager.animateScrollToPage(1) } }
    BackHandler(enabled = yogaActive) { yogaActive = false }
    BackHandler(enabled = showSheet) { showSheet = false }
    BackHandler(enabled = editorSlot != null && reorderSlot == null && picker == null) { editorSlot = null }
    BackHandler(enabled = reorderSlot != null && picker == null) { reorderSlot = null }
    BackHandler(enabled = picker != null) { picker = null }
    BackHandler(enabled = photoEdit) { photoEdit = false }
    BackHandler(enabled = editTabs) { editTabs = false }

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

        HorizontalPager(
            state = pager,
            modifier = Modifier.fillMaxSize(),
            userScrollEnabled = !(overlayOpen || yogaActive || asleep),
            key = { p ->
                when {
                    p == 0 -> "settings"
                    p <= s.tabs.size -> "tab" + s.tabs[p - 1].id
                    else -> "new"
                }
            }
        ) { p ->
            when {
                p == 0 -> SettingsScreen(onBack = { scope.launch { pager.animateScrollToPage(1) } })
                p <= s.tabs.size -> {
                    val t = s.tabs[p - 1]
                    TabThemed(t) {
                        Box(Modifier.fillMaxSize()) {
                            TabBackground(t)
                            Box(Modifier.fillMaxSize().padding(top = if (s.topSpace.value) 48.dp else 0.dp)) {
                                WidgetArea(
                                    tab = t,
                                    onAdd = { slot -> picker = PickerRequest(slot, null) },
                                    // one tap: show the pencil (it opens Layout, Yoga, Design, Border, Options, Help, Theme)
                                    onTap = { pencilVisible = true; pencilTick++ },
                                    // long press: edit the widgets of this slot
                                    onLongPress = { slot, pg ->
                                        val n = t.slotLists[slot].size
                                        if (n == 0) {
                                            picker = PickerRequest(slot, null)
                                        } else {
                                            editorPage = pg.coerceIn(0, n - 1)
                                            editorSlot = slot
                                        }
                                    },
                                    onSettings = { scope.launch { pager.animateScrollToPage(0) } }
                                )
                            }
                        }
                    }
                }
                else -> NewTabPage(
                    onCreate = {
                        s.addTab()
                        goToPage = s.tabs.size   // page of the new tab
                    },
                    onEdit = { editTabs = true }
                )
            }
        }

        if (onTab) {
            if (pencilVisible && !showSheet && !overlayOpen) {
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
                    t = tab,
                    onClose = { showSheet = false },
                    onOpenSettings = { showSheet = false; scope.launch { pager.animateScrollToPage(0) } },
                    onDeleteTab = if (s.tabs.size > 1) {
                        {
                            val idx = tabIndex
                            showSheet = false
                            s.removeTab(idx)
                            scope.launch { pager.scrollToPage(idx.coerceAtLeast(1).coerceAtMost(s.tabs.size)) }
                        }
                    } else null,
                    onEditPhoto = { showSheet = false; photoEdit = true }
                )
            }

            if (photoEdit) {
                PhotoEditor(tab = tab, aspect = maxWidth / maxHeight, onClose = { photoEdit = false })
            }

            editorSlot?.let { slot ->
                SlotEditor(
                    tab = tab,
                    slot = slot,
                    startPage = editorPage,
                    onAdd = { picker = PickerRequest(slot, null) },
                    onReplace = { idx -> picker = PickerRequest(slot, idx) },
                    onReorder = { reorderSlot = slot },
                    onDone = { editorSlot = null }
                )
            }

            reorderSlot?.let { slot ->
                ReorderScreen(tab = tab, slot = slot, onDone = { reorderSlot = null })
            }

            picker?.let { req ->
                WidgetPicker(
                    title = if (req.replaceIndex == null) "Add a widget" else "Replace a widget",
                    onPick = { w ->
                        val idx = req.replaceIndex
                        if (idx == null) {
                            tab.addWidget(req.slot, w.id)
                            editorPage = tab.slotLists[req.slot].size - 1
                            editorSlot = req.slot
                        } else {
                            tab.replaceWidget(req.slot, idx, w.id)
                        }
                        picker = null
                    },
                    onClose = { picker = null }
                )
            }

            if (yogaActive && !busy) {
                FullscreenSlot(
                    tab = tab,
                    index = tab.yogaSlot.value.coerceIn(0, 3),
                    onExit = { yogaActive = false; lastTouch = System.currentTimeMillis() }
                )
            }
        }

        if (editTabs) {
            EditTabsScreen(onDone = { editTabs = false })
        }

        // extra darkening while the low brightness is active (only for the darkest levels)
        if (lowOn && lowDimmed && !asleep) {
            // the higher the chosen low brightness, the lighter this extra layer
            val extra = (0.4f * (1f - (lowBright - 0.01f) / 0.49f)).coerceIn(0f, 0.4f)
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = extra)))
        }

        // fine checkerboard of dimmed pixels (does not take touches)
        if (burnOn) {
            BurnInOverlay(s.burnInIntensity.value)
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
