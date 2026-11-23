package com.cloudreel.mobile.ui.category

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CellTower
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.cloudreel.mobile.R
import com.cloudreel.mobile.theme.CRViolet
import com.cloudreel.mobile.theme.liftedForDark
import kotlin.math.abs

/**
 * The home screen's background: soft colour blobs (a picture made with Magnific, light and dark) with a faint
 * pattern of broadcast icons drawn on top, so it stays crisp on any screen.
 */
@Composable
fun HomeBackdrop(isDark: Boolean, modifier: Modifier = Modifier) {
    // Violet icons: deeper on white, lifted towards white on the dark screen.
    val iconColor = if (isDark) CRViolet.liftedForDark().copy(alpha = 0.16f) else CRViolet.copy(alpha = 0.13f)
    Box(modifier.fillMaxSize()) {
        Image(
            painterResource(if (isDark) R.drawable.home_blobs_dark else R.drawable.home_blobs_light),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        BroadcastIconPattern(iconColor, Modifier.fillMaxSize())
    }
}

/**
 * Camera, mic, antenna, podcast, headphone and play icons in a staggered grid, like wallpaper. They fade out towards
 * the middle of the screen, so the logo, the text and the cards always sit on a clear background.
 */
@Composable
private fun BroadcastIconPattern(color: Color, modifier: Modifier) {
    val painters = listOf(
        Icons.Filled.Videocam, Icons.Filled.Mic, Icons.Filled.CellTower,
        Icons.Filled.Headphones, Icons.Filled.Podcasts, Icons.Filled.PlayCircle
    ).map { rememberVectorPainter(it) }
    Canvas(modifier) {
        val cell = 76.dp.toPx()
        val iconSize = 24.dp.toPx()
        var row = 0
        var y = cell / 2
        while (y - iconSize < size.height) {
            // Every other row shifts half a cell, so the icons don't line up in columns.
            var x = if (row % 2 == 0) cell / 2 else cell
            var column = 0
            while (x - iconSize < size.width) {
                val painter = painters[(row * 2 + column) % painters.size]
                // 0 in the middle third of the width, full strength at the edges.
                val fromCentre = abs(x - size.width / 2) / (size.width / 2)
                val strength = ((fromCentre - 0.3f) / 0.45f).coerceIn(0f, 1f)
                if (strength > 0f) {
                    translate(x - iconSize / 2, y - iconSize / 2) {
                        with(painter) { draw(Size(iconSize, iconSize), colorFilter = ColorFilter.tint(color.copy(alpha = color.alpha * strength))) }
                    }
                }
                x += cell
                column++
            }
            y += cell * 0.86f
            row++
        }
    }
}
