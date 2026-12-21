package com.cloudreel.mobile.ui.teleprompter

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * The teleprompter's icon, drawn like the app's other Material icons: one solid colour on the 24-unit grid with
 * 2-unit lines. A play arrow points at lines of a script, which run to uneven lengths like real text.
 * The icon tint colours it.
 */
val TeleprompterIcon: ImageVector by lazy {
    ImageVector.Builder(name = "Teleprompter", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply {
        // The script: round-capped lines starting at x 11, each line's height and its right edge.
        listOf(4f to 18f, 8f to 21f, 12f to 21f, 16f to 19f, 20f to 15f).forEach { (y, right) ->
            path(stroke = SolidColor(Color.Black), strokeLineWidth = LINE_WIDTH, strokeLineCap = StrokeCap.Round) {
                moveTo(11f + LINE_WIDTH / 2, y)
                horizontalLineTo(right - LINE_WIDTH / 2)
            }
        }
        // The play arrow, at the middle line, with its corners slightly rounded.
        path(fill = SolidColor(Color.Black), stroke = SolidColor(Color.Black), strokeLineWidth = 1f, strokeLineJoin = StrokeJoin.Round) {
            moveTo(3f, 8f)
            lineTo(8.5f, 12f)
            lineTo(3f, 16f)
            close()
        }
    }.build()
}

private const val LINE_WIDTH = 2f
