package app.standbylite.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.TabSettings

/**
 * "Edit Photo": the white frame is the screen. Drag to move, pinch to zoom, rotate, set opacity or blur.
 * The check mark saves, X throws the changes away.
 */
@Composable
fun PhotoEditor(tab: TabSettings, aspect: Float, onClose: () -> Unit) {
    var scale by remember { mutableFloatStateOf(tab.bgScale.value) }
    var ox by remember { mutableFloatStateOf(tab.bgOffX.value) }
    var oy by remember { mutableFloatStateOf(tab.bgOffY.value) }
    var rot by remember { mutableIntStateOf(tab.bgRot.value) }
    var alpha by remember { mutableFloatStateOf(tab.bgAlpha.value) }
    var blur by remember { mutableFloatStateOf(tab.bgBlur.value) }
    var mode by remember { mutableIntStateOf(0) }   // 0 nothing, 1 opacity, 2 blur
    val img = rememberBgImage(tab.bgUri, rot)

    Column(Modifier.fillMaxSize().background(Color.Black).blockTouches()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = Color.White)
            }
            Text("Edit Photo", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable {
                    tab.bgScale.set(scale); tab.bgOffX.set(ox); tab.bgOffY.set(oy)
                    tab.bgRot.set(rot); tab.bgAlpha.set(alpha); tab.bgBlur.set(blur)
                    tab.bgMode.set(1)
                    onClose()
                },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Check, contentDescription = "Save", tint = Color.White) }
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            val availAspect = maxWidth / maxHeight
            val w = if (availAspect > aspect) maxHeight * aspect else maxWidth
            val h = w / aspect
            Box(
                Modifier
                    .size(w, h)
                    .clipToBounds()
                    .background(Color(tab.bgColor.value))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val ns = (scale * zoom).coerceIn(1f, 5f)
                            val lim = (ns - 1f) / 2f
                            scale = ns
                            ox = (ox + pan.x / size.width).coerceIn(-lim, lim)
                            oy = (oy + pan.y / size.height).coerceIn(-lim, lim)
                        }
                    }
            ) {
                if (img != null) BgPicture(img, scale, ox, oy, alpha, blur)
                Canvas(Modifier.fillMaxSize()) {
                    val c = Color.White.copy(alpha = 0.7f)
                    for (i in 1..2) {
                        drawLine(c, androidx.compose.ui.geometry.Offset(size.width * i / 3f, 0f), androidx.compose.ui.geometry.Offset(size.width * i / 3f, size.height), 2f)
                        drawLine(c, androidx.compose.ui.geometry.Offset(0f, size.height * i / 3f), androidx.compose.ui.geometry.Offset(size.width, size.height * i / 3f), 2f)
                    }
                    drawRect(Color.White, style = androidx.compose.ui.graphics.drawscope.Stroke(4f))
                }
            }
        }

        if (mode == 1) {
            PillSlider(alpha, { alpha = it }, 0.05f..1f, Modifier.fillMaxWidth().padding(horizontal = 24.dp))
        } else if (mode == 2) {
            PillSlider(blur, { blur = it }, 0f..40f, Modifier.fillMaxWidth().padding(horizontal = 24.dp))
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val on = Color(0xFFFFD54F)
            val off = Color(0xFFBFC8D9)
            Box(Modifier.size(52.dp).clip(CircleShape).clickable { mode = if (mode == 1) 0 else 1 }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Opacity, contentDescription = "Opacity", tint = if (mode == 1) on else off, modifier = Modifier.size(32.dp))
            }
            Box(Modifier.size(52.dp).clip(CircleShape).clickable { mode = if (mode == 2) 0 else 2 }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.BlurOn, contentDescription = "Blur", tint = if (mode == 2) on else off, modifier = Modifier.size(32.dp))
            }
            Box(Modifier.size(52.dp).clip(CircleShape).clickable { rot = (rot + 90) % 360; scale = 1f; ox = 0f; oy = 0f }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate", tint = off, modifier = Modifier.size(32.dp))
            }
            Box(Modifier.size(52.dp).clip(CircleShape).clickable { scale = 1f; ox = 0f; oy = 0f; alpha = 1f; blur = 0f; rot = 0 }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.FitScreen, contentDescription = "Reset", tint = off, modifier = Modifier.size(32.dp))
            }
        }
    }
}
