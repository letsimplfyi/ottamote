package dev.ottamote

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke

/** Clean-room 24x24 stroke icons: 2px square caps, miter joins, no fills. */
internal enum class BrandGlyph {
    ERROR, CHECK, ALERT, INFO, CLOCK, SETTINGS;

    fun buildPath(): Path = Path().apply {
        when (this@BrandGlyph) {
            ERROR -> {
                addOval(Rect(3f, 3f, 21f, 21f))
                moveTo(9f, 9f); lineTo(15f, 15f)
                moveTo(15f, 9f); lineTo(9f, 15f)
            }
            CHECK -> {
                moveTo(4f, 12f); lineTo(9f, 17f); lineTo(20f, 6f)
            }
            ALERT -> {
                moveTo(12f, 3f); lineTo(2f, 21f); lineTo(22f, 21f); close()
                moveTo(12f, 10f); lineTo(12f, 15f)
                moveTo(12f, 18f); lineTo(12f, 18.01f)
            }
            INFO -> {
                addOval(Rect(3f, 3f, 21f, 21f))
                moveTo(12f, 11f); lineTo(12f, 17f)
                moveTo(12f, 7.5f); lineTo(12f, 7.51f)
            }
            CLOCK -> {
                addOval(Rect(3f, 3f, 21f, 21f))
                moveTo(12f, 7f); lineTo(12f, 12f); lineTo(15f, 15f)
            }
            SETTINGS -> {
                moveTo(4f, 7f); lineTo(14f, 7f)
                moveTo(18f, 7f); lineTo(20f, 7f)
                moveTo(4f, 17f); lineTo(6f, 17f)
                moveTo(10f, 17f); lineTo(20f, 17f)
                moveTo(14f, 4f); lineTo(14f, 10f)
                moveTo(6f, 14f); lineTo(6f, 20f)
            }
        }
    }
}

@Composable
internal fun BrandIcon(
    glyph: BrandGlyph,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val path = remember(glyph) { glyph.buildPath() }
    Canvas(modifier) {
        val scale = size.width / 24f
        val stroke = Stroke(
            width = 2f * scale,
            cap = StrokeCap.Square,
            join = StrokeJoin.Miter,
        )
        drawPath(path = path, color = tint, style = stroke)
    }
}
