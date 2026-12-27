package dev.ottamote

import android.os.Bundle
import android.view.HapticFeedbackConstants
import dev.ottamote.R
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Paper = Color(0xFFFFFFFF)
private val Ink = Color(0xFF000000)
private val Muted = Color(0xFF4D4D4D)
private val MutedDark = Color(0xFFB8B8B8)
private val Line = Color(0xFF767676)
private val DangerLight = Color(0xFFCC3311)
private val DangerDark = Color(0xFFEE8866)
private val DangerFill = Color(0xFFEE8866)
private val CrayonInk = Color(0xFF111111)

private val Square = RoundedCornerShape(0.dp)
private fun Modifier.dashedBorder(width: androidx.compose.ui.unit.Dp, color: Color): Modifier = drawBehind {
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
private fun mono(style: TextStyle) = style.copy(fontFamily = FontFamily.Monospace)

private object Keys {
    const val HOME = 3
    const val BACK = 4
    const val DPAD_UP = 19
    const val DPAD_DOWN = 20
    const val DPAD_LEFT = 21
    const val DPAD_RIGHT = 22
    const val DPAD_CENTER = 23
    const val VOLUME_UP = 24
    const val VOLUME_DOWN = 25
    const val POWER = 26
    const val MEDIA_PLAY_PAUSE = 85
    const val MEDIA_REWIND = 89
    const val MEDIA_FAST_FORWARD = 90
    const val SETTINGS = 176
    const val VOLUME_MUTE = 164

    fun label(code: Int): String = when (code) {
        DPAD_UP -> "UP"
        DPAD_DOWN -> "DOWN"
        DPAD_LEFT -> "LEFT"
        DPAD_RIGHT -> "RIGHT"
        DPAD_CENTER -> "OK"
        VOLUME_UP -> "VOL+"
        VOLUME_DOWN -> "VOL-"
        VOLUME_MUTE -> "MUTE"
        POWER -> "POWER"
        MEDIA_PLAY_PAUSE -> "PLAY"
        MEDIA_REWIND -> "REW"
        MEDIA_FAST_FORWARD -> "FF"
        HOME -> "HOME"
        BACK -> "BACK"
        SETTINGS -> "SETTINGS"
        else -> "KEY $code"
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var controller: TvRemoteController

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Ottamote_App)
        super.onCreate(savedInstanceState)
        controller = TvRemoteController(this)
        setContent {
            OttamoteTheme {
                OttamoteScreen(controller)
            }
        }
    }

    override fun onDestroy() {
        if (::controller.isInitialized) controller.close()
        super.onDestroy()
    }
}

@Composable
private fun OttamoteTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val page = if (dark) Ink else Paper
    val ink = if (dark) Paper else Ink
    val muted = if (dark) MutedDark else Muted
    val colors = if (dark) {
        darkColorScheme(
            primary = ink,
            onPrimary = page,
            secondary = ink,
            onSecondary = page,
            background = page,
            onBackground = ink,
            surface = page,
            onSurface = ink,
            surfaceVariant = page,
            onSurfaceVariant = muted,
            outline = Line,
        )
    } else {
        lightColorScheme(
            primary = ink,
            onPrimary = page,
            secondary = ink,
            onSecondary = page,
            background = page,
            onBackground = ink,
            surface = page,
            onSurface = ink,
            surfaceVariant = page,
            onSurfaceVariant = muted,
            outline = Line,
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

@Composable
private fun OttamoteScreen(controller: TvRemoteController) {
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var host by rememberSaveable { mutableStateOf("192.168.1.5") }
    var code by rememberSaveable { mutableStateOf("") }
    var setupError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(controller) {
        runCatching { controller.load(host) }
            .onFailure { setupError = it.message ?: "Could not initialize secure pairing storage" }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Header(stage = state.stage)

                val isError = setupError != null || state.isError
                StatusPanel(
                    text = setupError ?: state.status,
                    isError = isError,
                    glyph = when {
                        isError -> BrandGlyph.ERROR
                        state.stage == RemoteUiState.Stage.CONNECTED -> BrandGlyph.CHECK
                        state.stage == RemoteUiState.Stage.PAIRING ||
                            state.stage == RemoteUiState.Stage.CONNECTING -> BrandGlyph.CLOCK
                        else -> BrandGlyph.INFO
                    },
                )

                if (state.stage != RemoteUiState.Stage.CONNECTED) {
                    SetupPanel(
                        host = host,
                        onHostChange = { host = it.trim() },
                        code = code,
                        onCodeChange = { code = it.filter(Char::isLetterOrDigit).take(6).uppercase() },
                        stage = state.stage,
                        canStart = setupError == null,
                        onPair = {
                            focusManager.clearFocus()
                            scope.launch { controller.beginPairing(host) }
                        },
                        onReconnect = {
                            focusManager.clearFocus()
                            scope.launch { controller.connectPairedTv(host) }
                        },
                        onFinishPairing = {
                            focusManager.clearFocus()
                            scope.launch { controller.finishPairing(code) }
                        },
                    )
                } else {
                    RemotePad(
                        controller = controller,
                        host = state.host,
                        onDisconnect = { controller.disconnect() },
                    )
                }

                Text(
                    "PRESS + HOLD TO REPEAT  ·  RELEASE TO STOP",
                    style = mono(MaterialTheme.typography.labelSmall),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Header(stage: RemoteUiState.Stage) {
    val ink = MaterialTheme.colorScheme.onBackground
    val page = MaterialTheme.colorScheme.background
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(Modifier.background(ink).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text(
                    "ottamote",
                    style = mono(MaterialTheme.typography.headlineMedium),
                    fontWeight = FontWeight.Bold,
                    color = page,
                )
            }
            StatusChip(stage)
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(ink))
        Text(
            "ANDROID TV / GOOGLE TV  ·  LOCAL REMOTE",
            style = mono(MaterialTheme.typography.labelSmall),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatusChip(stage: RemoteUiState.Stage) {
    val live = stage == RemoteUiState.Stage.CONNECTED
    val ink = MaterialTheme.colorScheme.onBackground
    val page = MaterialTheme.colorScheme.background
    val label = when (stage) {
        RemoteUiState.Stage.IDLE -> "SETUP"
        RemoteUiState.Stage.PAIRING -> "PAIRING"
        RemoteUiState.Stage.ENTER_CODE -> "CODE"
        RemoteUiState.Stage.CONNECTING -> "LINKING"
        RemoteUiState.Stage.CONNECTED -> "LIVE"
    }
    Box(
        modifier = Modifier
            .border(2.dp, ink, Square)
            .background(if (live) ink else page)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            BrandIcon(
                glyph = if (live) BrandGlyph.CHECK else if (stage == RemoteUiState.Stage.IDLE) BrandGlyph.INFO else BrandGlyph.CLOCK,
                tint = if (live) page else ink,
                modifier = Modifier.size(14.dp),
            )
            Text(
                label,
                style = mono(MaterialTheme.typography.labelSmall),
                fontWeight = FontWeight.Bold,
                color = if (live) page else ink,
            )
        }
    }
}

@Composable
private fun StatusPanel(text: String, isError: Boolean, glyph: BrandGlyph) {
    val ink = MaterialTheme.colorScheme.onBackground
    val page = MaterialTheme.colorScheme.background
    val danger = if (isSystemInDarkTheme()) DangerDark else DangerLight
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, ink, Square)
            .drawBehind {
                if (isError) drawRect(color = danger, size = Size(8.dp.toPx(), size.height))
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.background(ink).padding(horizontal = 10.dp, vertical = 12.dp)) {
            Text("STATUS", style = mono(MaterialTheme.typography.labelSmall), fontWeight = FontWeight.Bold, color = page)
        }
        BrandIcon(
            glyph,
            tint = if (isError) danger else ink,
            modifier = Modifier.padding(start = 12.dp).size(18.dp),
        )
        Text(
            text,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .semantics { if (isError) contentDescription = "Error: $text" },
            style = mono(MaterialTheme.typography.bodySmall),
            color = if (isError) danger else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SetupPanel(
    host: String,
    onHostChange: (String) -> Unit,
    code: String,
    onCodeChange: (String) -> Unit,
    stage: RemoteUiState.Stage,
    canStart: Boolean,
    onPair: () -> Unit,
    onReconnect: () -> Unit,
    onFinishPairing: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val page = MaterialTheme.colorScheme.background
    Column(
        modifier = Modifier.fillMaxWidth().border(2.dp, ink, Square).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("CONNECT TO YOUR TV", style = mono(MaterialTheme.typography.titleMedium), fontWeight = FontWeight.Bold)
        Text(
            "Same Wi-Fi network  ·  Android TV Remote v2 (port 6467)",
            style = mono(MaterialTheme.typography.labelSmall),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FieldLabel("TV IP ADDRESS OR HOST NAME")
        BrandTextField(
            value = host,
            onValueChange = onHostChange,
            keyboardType = KeyboardType.Uri,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BrandButton(
                "Pair TV",
                primary = true,
                enabled = canStart && host.isNotBlank() && stage != RemoteUiState.Stage.PAIRING,
                onClick = onPair,
            )
            BrandButton(
                "Reconnect",
                primary = false,
                enabled = canStart && host.isNotBlank() && stage !in setOf(
                    RemoteUiState.Stage.PAIRING,
                    RemoteUiState.Stage.ENTER_CODE,
                ),
                onClick = onReconnect,
            )
        }
        if (stage == RemoteUiState.Stage.ENTER_CODE) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
            FieldLabel("SIX-CHARACTER CODE SHOWN ON TV")
            BrandTextField(
                value = code,
                onValueChange = onCodeChange,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done,
                onDone = onFinishPairing,
                modifier = Modifier.fillMaxWidth(),
            )
            BrandButton("Finish pairing", primary = true, enabled = code.length == 6, onClick = onFinishPairing)
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = mono(MaterialTheme.typography.labelSmall), fontWeight = FontWeight.Bold)
}

@Composable
private fun BrandTextField(
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val line = MaterialTheme.colorScheme.outline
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
            disabledBorderColor = line,
        ),
        modifier = modifier.defaultMinSize(minHeight = 52.dp),
    )
}

@Composable
private fun RemotePad(
    controller: TvRemoteController,
    host: String,
    onDisconnect: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    val page = MaterialTheme.colorScheme.background
    var heldKeys by remember { mutableStateOf(emptySet<Int>()) }

    fun holding(keyCode: Int, active: Boolean) {
        heldKeys = if (active) heldKeys + keyCode else heldKeys - keyCode
    }

    Column(
        modifier = Modifier.fillMaxWidth().border(2.dp, ink, Square).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("REMOTE  ·  $host", style = mono(MaterialTheme.typography.titleSmall), fontWeight = FontWeight.Bold)
            TextButton("DISCONNECT", destructive = true, onClick = onDisconnect)
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(ink))

        // Volume and mute
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HoldKeyButton("VOL-", Keys.VOLUME_DOWN, controller, Modifier.weight(1f), ::holding)
            HoldKeyButton("MUTE", Keys.VOLUME_MUTE, controller, Modifier.weight(1f), ::holding)
            HoldKeyButton("VOL+", Keys.VOLUME_UP, controller, Modifier.weight(1f), ::holding)
        }

        // D-pad
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            HoldKeyButton("▲\nUP", Keys.DPAD_UP, controller, modifier = Modifier.size(72.dp), onHolding = ::holding)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                HoldKeyButton("◀\nLEFT", Keys.DPAD_LEFT, controller, modifier = Modifier.size(72.dp), onHolding = ::holding)
                HoldKeyButton("OK", Keys.DPAD_CENTER, controller, Modifier.size(84.dp), ::holding, emphasized = true)
                HoldKeyButton("▶\nRIGHT", Keys.DPAD_RIGHT, controller, modifier = Modifier.size(72.dp), onHolding = ::holding)
            }
            HoldKeyButton("▼\nDOWN", Keys.DPAD_DOWN, controller, modifier = Modifier.size(72.dp), onHolding = ::holding)
        }

        // Navigation and power
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HoldKeyButton("BACK", Keys.BACK, controller, Modifier.weight(1f), ::holding)
            HoldKeyButton("HOME", Keys.HOME, controller, Modifier.weight(1f), ::holding)
            HoldKeyButton("SETTINGS", Keys.SETTINGS, controller, Modifier.weight(1f), ::holding)
            HoldKeyButton("POWER", Keys.POWER, controller, Modifier.weight(1f), ::holding)
        }

        // Playback
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HoldKeyButton("REW", Keys.MEDIA_REWIND, controller, Modifier.weight(1f), ::holding)
            HoldKeyButton("PLAY", Keys.MEDIA_PLAY_PAUSE, controller, Modifier.weight(1f), ::holding)
            HoldKeyButton("FF", Keys.MEDIA_FAST_FORWARD, controller, Modifier.weight(1f), ::holding)
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline))
        Text(
            if (heldKeys.isEmpty()) "PRESS + HOLD TO REPEAT" else "HOLDING  ${heldKeys.joinToString(" + ") { Keys.label(it) }}",
            style = mono(MaterialTheme.typography.labelSmall),
            fontWeight = if (heldKeys.isEmpty()) FontWeight.Normal else FontWeight.Bold,
            color = if (heldKeys.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else ink,
        )
    }
}

@Composable
private fun BrandButton(
    label: String,
    primary: Boolean,
    enabled: Boolean = true,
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
        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
    ) {
        Text(label, style = mono(MaterialTheme.typography.bodySmall), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TextButton(label: String, destructive: Boolean = false, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onBackground
    val content = if (destructive) CrayonInk else ink
    Surface(
        onClick = onClick,
        shape = Square,
        color = if (destructive) DangerFill else MaterialTheme.colorScheme.background,
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 36.dp)
            .then(if (destructive) Modifier.dashedBorder(2.dp, CrayonInk) else Modifier.border(1.dp, ink, Square)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (destructive) BrandIcon(BrandGlyph.ALERT, tint = CrayonInk, modifier = Modifier.size(14.dp))
            Text(label, style = mono(MaterialTheme.typography.labelSmall), fontWeight = FontWeight.Bold, color = content)
        }
    }
}

@Composable
private fun HoldKeyButton(
    label: String,
    keyCode: Int,
    controller: TvRemoteController,
    modifier: Modifier = Modifier,
    onHolding: (Int, Boolean) -> Unit = { _, _ -> },
    emphasized: Boolean = false,
) {
    var pressed by remember(keyCode) { mutableStateOf(false) }
    val ink = MaterialTheme.colorScheme.onBackground
    val page = MaterialTheme.colorScheme.background
    val view = LocalView.current
    val inverted = pressed != emphasized

    Surface(
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 56.dp)
            .border(2.dp, ink, Square)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = label.replace('\n', ' ')
                onClick(label = label.replace('\n', ' ')) { controller.tapKey(keyCode) }
            }
            .pointerInput(keyCode, controller) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onHolding(keyCode, true)
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        controller.pressKey(keyCode)
                        try {
                            tryAwaitRelease()
                        } finally {
                            controller.releaseKey(keyCode)
                            onHolding(keyCode, false)
                            pressed = false
                        }
                    },
                )
            },
        shape = Square,
        color = if (inverted) ink else page,
        contentColor = if (inverted) page else ink,
        shadowElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
            Text(
                label,
                style = mono(MaterialTheme.typography.labelMedium),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 16.sp,
            )
        }
    }
}
