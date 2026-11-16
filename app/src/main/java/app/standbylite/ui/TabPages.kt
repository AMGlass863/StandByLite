package app.standbylite.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.standbylite.core.LocalTabTheme
import app.standbylite.core.TabSettings
import app.standbylite.core.rememberTabTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Gives everything inside the colours and the font chosen for this tab. */
@Composable
fun TabThemed(tab: TabSettings, content: @Composable () -> Unit) {
    val theme = rememberTabTheme(tab)
    CompositionLocalProvider(LocalTabTheme provides theme) {
        ProvideTextStyle(LocalTextStyle.current.merge(TextStyle(fontFamily = theme.font))) {
            content()
        }
    }
}

/** Solid colour or a picture from the phone. The picture is shrunk to screen size once. */
@Composable
fun TabBackground(tab: TabSettings) {
    val ctx = LocalContext.current
    val uri = tab.bgUri
    val usePicture = tab.bgMode.value == 1 && uri.isNotBlank()
    Box(Modifier.fillMaxSize().background(Color(tab.bgColor.value)))
    if (usePicture) {
        val img by produceState<ImageBitmap?>(null, uri) {
            value = withContext(Dispatchers.IO) { loadScaled(ctx, uri) }
        }
        img?.let {
            Image(
                bitmap = it, contentDescription = null,
                contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private fun loadScaled(ctx: Context, uriStr: String, maxSide: Int = 1600): ImageBitmap? {
    return try {
        val uri = Uri.parse(uriStr)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp: Bitmap = ctx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null
        val orientation = try {
            ctx.contentResolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) { ExifInterface.ORIENTATION_NORMAL }
        val deg = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (deg != 0f) {
            val m = Matrix().apply { postRotate(deg) }
            bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
        bmp.asImageBitmap()
    } catch (_: Throwable) {
        null
    }
}

/** The page after the last tab: tap + to create a new, empty tab. */
@Composable
fun NewTabPage(onCreate: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(96.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF202124))
                    .clickable(onClick = onCreate),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "New tab", tint = Color(0xFFE8EAED), modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text("New tab", color = Color(0xFF9AA0A6), fontSize = 16.sp)
            Text(
                "An empty space where you can add widgets again.",
                color = Color(0xFF6F757C), fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, start = 24.dp, end = 24.dp)
            )
        }
    }
}

/**
 * Advanced Burn-In Protection: a fine checkerboard that darkens every second pixel a little.
 * Drawn from a 2x2 picture that repeats, so it costs almost nothing and never redraws by itself.
 * It does not take touches.
 */
@Composable
fun BurnInOverlay(intensity: Float) {
    val brush = remember(intensity) {
        val a = (intensity.coerceIn(0.02f, 0.9f) * 255f).toInt()
        val c = android.graphics.Color.argb(a, 0, 0, 0)
        val bmp = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888)
        bmp.setPixel(0, 0, c)
        bmp.setPixel(1, 1, c)
        ShaderBrush(ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
    Box(Modifier.fillMaxSize().drawBehind { drawRect(brush) })
}
