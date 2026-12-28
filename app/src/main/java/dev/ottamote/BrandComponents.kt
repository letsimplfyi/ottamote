package dev.ottamote

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val Square = RoundedCornerShape(0.dp)
internal val InkLight = Color(0xFF000000)
internal val PaperLight = Color(0xFFFFFFFF)
internal val MutedLight = Color(0xFF4D4D4D)
internal val MutedDark = Color(0xFFB8B8B8)
internal val RuleLight = Color(0xFF767676)
internal val RuleDark = Color(0xFF8C8C8C)
internal val DangerLight = Color(0xFFCC3311)
internal val DangerDark = Color(0xFFEE8866)
internal val DangerFill = Color(0xFFEE8866)
internal val CrayonInk = Color(0xFF111111)

internal val LocalDarkTheme = staticCompositionLocalOf { false }

@Composable
internal fun isDark(theme: ThemeMode): Boolean =
    theme == ThemeMode.DARK || (theme == ThemeMode.SYSTEM && isSystemInDarkTheme())

@Composable
internal fun OttamoteTheme(theme: ThemeMode, content: @Composable () -> Unit) {
    val dark = isDark(theme)
    CompositionLocalProvider(LocalDarkTheme provides dark) {
        OttamoteColors(dark, content)
    }
}

@Composable
private fun OttamoteColors(dark: Boolean, content: @Composable () -> Unit) {
    val page = if (dark) InkLight else PaperLight
    val ink = if (dark) PaperLight else InkLight
    val muted = if (dark) MutedDark else MutedLight
    val rule = if (dark) RuleDark else RuleLight
    val colors = if (dark) {
        darkColorScheme(
            primary = ink, onPrimary = page,
            secondary = ink, onSecondary = page,
            background = page, onBackground = ink,
            surface = page, onSurface = ink,
            surfaceVariant = page, onSurfaceVariant = muted,
            outline = rule,
        )
    } else {
        lightColorScheme(
            primary = ink, onPrimary = page,
            secondary = ink, onSecondary = page,
            background = page, onBackground = ink,
            surface = page, onSurface = ink,
            surfaceVariant = page, onSurfaceVariant = muted,
            outline = rule,
        )
    }
    MaterialTheme(
        colorScheme = colors,
        typography = Typography(),
        shapes = Shapes(Square, Square, Square, Square),
    ) {
        CompositionLocalProvider(LocalTextStyle provides mono(MaterialTheme.typography.bodyMedium)) {
            content()
        }
    }
}

internal fun mono(style: TextStyle): TextStyle = style.copy(fontFamily = FontFamily.Monospace)

@Composable
internal fun dangerColor(): Color = if (LocalDarkTheme.current) DangerDark else DangerLight

internal fun Modifier.dashedBorder(width: Dp, color: Color): Modifier = drawBehind {
    val stroke = width.toPx()
    drawRect(
        color = color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        style = Stroke(
            width = stroke,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
        ),
    )
}

@Composable
internal fun Rule(thickness: Dp = 2.dp) {
    Box(Modifier.fillMaxWidth().height(thickness).background(MaterialTheme.colorScheme.onBackground))
}

@Composable
internal fun FieldLabel(text: String) {
    Text(text, style = mono(MaterialTheme.typography.labelSmall), fontWeight = FontWeight.Bold)
}

@Composable
internal fun BrandButton(
    label: String,
    primary: Boolean,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    leading: BrandGlyph? = null,
    onClick: () -> Unit,
) {
    val page = MaterialTheme.colorScheme.background
    val ink = MaterialTheme.colorScheme.onBackground
    Button(
        enabled = enabled,
        onClick = onClick,
        shape = Square,
        border = BorderStroke(2.dp, if (enabled) ink else MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (primary) ink else page,
            contentColor = if (primary) page else ink,
            disabledContainerColor = page,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
        modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 50.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) BrandIcon(leading, if (primary) page else ink, Modifier.size(16.dp))
            Text(label, style = mono(MaterialTheme.typography.bodySmall), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun TextAction(
    label: String,
    destructive: Boolean = false,
    modifier: Modifier = Modifier,
    glyph: BrandGlyph? = null,
    onClick: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val content = if (destructive) CrayonInk else ink
    Surface(
        onClick = onClick,
        shape = Square,
        color = if (destructive) DangerFill else MaterialTheme.colorScheme.background,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
            .then(if (destructive) Modifier.dashedBorder(2.dp, CrayonInk) else Modifier.border(1.dp, ink, Square)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (glyph != null) BrandIcon(glyph, content, Modifier.size(14.dp))
            Text(label, style = mono(MaterialTheme.typography.labelSmall), fontWeight = FontWeight.Bold, color = content)
        }
    }
}

@Composable
internal fun BrandTextField(
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        shape = Square,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        textStyle = mono(MaterialTheme.typography.bodyLarge),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = ink,
            unfocusedTextColor = ink,
            focusedBorderColor = ink,
            unfocusedBorderColor = ink,
            focusedLabelColor = ink,
            cursorColor = ink,
            disabledBorderColor = MaterialTheme.colorScheme.outline,
        ),
        modifier = modifier.defaultMinSize(minHeight = 52.dp),
    )
}

@Composable
internal fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, MaterialTheme.colorScheme.onBackground, Square)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
internal fun CardHeading(label: String, glyph: BrandGlyph? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (glyph != null) BrandIcon(glyph, MaterialTheme.colorScheme.onBackground, Modifier.size(18.dp))
        Text(label, style = mono(MaterialTheme.typography.titleMedium), fontWeight = FontWeight.Bold)
    }
}

/** The round O / D-pad remote mark from the Ottamote brand kit, scaled to any icon size. */
@Composable
internal fun BrandMark(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val s = size.minDimension / 64f
        val cx = 28f * s
        val cy = 36f * s
        drawCircle(tint, radius = 24f * s, center = androidx.compose.ui.geometry.Offset(cx, cy),
            style = Stroke(width = 5.5f * s))
        fun triangle(a: androidx.compose.ui.geometry.Offset, b: androidx.compose.ui.geometry.Offset, c: androidx.compose.ui.geometry.Offset) {
            drawPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close() }, tint)
        }
        triangle(Offset(cx, cy - 15 * s), Offset(cx - 5.5f * s, cy - 7 * s), Offset(cx + 5.5f * s, cy - 7 * s))
        triangle(Offset(cx, cy + 15 * s), Offset(cx - 5.5f * s, cy + 7 * s), Offset(cx + 5.5f * s, cy + 7 * s))
        triangle(Offset(cx - 15 * s, cy), Offset(cx - 7 * s, cy - 5.5f * s), Offset(cx - 7 * s, cy + 5.5f * s))
        triangle(Offset(cx + 15 * s, cy), Offset(cx + 7 * s, cy - 5.5f * s), Offset(cx + 7 * s, cy + 5.5f * s))
        drawCircle(tint, radius = 4.5f * s, center = Offset(cx, cy))
        drawCircle(tint, radius = 2.1f * s, center = Offset(cx - 8 * s, cy + 11 * s))
        drawCircle(tint, radius = 2.1f * s, center = Offset(cx + 8 * s, cy + 11 * s))
        drawArc(tint, -60f, 42f, false, topLeft = Offset(cx - 28.3f * s, cy - 28.3f * s),
            size = androidx.compose.ui.geometry.Size(56.6f * s, 56.6f * s), style = Stroke(width = 3.3f * s))
        drawArc(tint, -60f, 42f, false, topLeft = Offset(cx - 33.3f * s, cy - 33.3f * s),
            size = androidx.compose.ui.geometry.Size(66.6f * s, 66.6f * s), style = Stroke(width = 3.3f * s))
    }
}
