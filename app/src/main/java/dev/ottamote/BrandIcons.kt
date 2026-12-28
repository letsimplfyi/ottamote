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
    ERROR, CHECK, ALERT, INFO, CLOCK, SETTINGS, TV, REFRESH, BACK, CLOSE, TRASH, SIGNAL, HEART;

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
            TV -> {
                moveTo(2f, 5f); lineTo(22f, 5f); lineTo(22f, 18f); lineTo(2f, 18f); close()
                moveTo(8f, 21f); lineTo(16f, 21f)
                moveTo(12f, 18f); lineTo(12f, 21f)
            }
            REFRESH -> {
                moveTo(20f, 12f); lineTo(20f, 7f); lineTo(15f, 7f)
                moveTo(4f, 12f); lineTo(4f, 17f); lineTo(9f, 17f)
                moveTo(5f, 8f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(19f, 7f)
                moveTo(19f, 16f); lineTo(15f, 20f); lineTo(9f, 20f); lineTo(5f, 17f)
            }
            BACK -> {
                moveTo(20f, 12f); lineTo(4f, 12f)
                moveTo(11f, 5f); lineTo(4f, 12f); lineTo(11f, 19f)
            }
            CLOSE -> {
                moveTo(5f, 5f); lineTo(19f, 19f)
                moveTo(19f, 5f); lineTo(5f, 19f)
            }
            TRASH -> {
                moveTo(4f, 7f); lineTo(20f, 7f)
                moveTo(9f, 7f); lineTo(9f, 4f); lineTo(15f, 4f); lineTo(15f, 7f)
                moveTo(6f, 7f); lineTo(7f, 21f); lineTo(17f, 21f); lineTo(18f, 7f)
                moveTo(10f, 11f); lineTo(10f, 18f)
                moveTo(14f, 11f); lineTo(14f, 18f)
            }
            SIGNAL -> {
                moveTo(4f, 17f); lineTo(4f, 17.01f)
                moveTo(8f, 17f); lineTo(8f, 13f)
                moveTo(13f, 17f); lineTo(13f, 9f)
                moveTo(18f, 17f); lineTo(18f, 5f)
            }
            HEART -> {
                moveTo(12f, 20f); lineTo(4f, 12f); lineTo(4f, 8f); lineTo(8f, 4f); lineTo(12f, 8f)
                lineTo(16f, 4f); lineTo(20f, 8f); lineTo(20f, 12f); close()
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
