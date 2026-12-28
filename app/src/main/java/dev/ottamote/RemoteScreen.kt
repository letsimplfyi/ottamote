package dev.ottamote

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
        VOLUME_UP -> "VOLUME UP"
        VOLUME_DOWN -> "VOLUME DOWN"
        VOLUME_MUTE -> "MUTE"
        POWER -> "POWER"
        MEDIA_PLAY_PAUSE -> "PLAY/PAUSE"
        MEDIA_REWIND -> "REWIND"
        MEDIA_FAST_FORWARD -> "FAST FORWARD"
        HOME -> "HOME"
        BACK -> "BACK"
        SETTINGS -> "SETTINGS"
        else -> "KEY $code"
    }
}

@Composable
internal fun RemoteScreen(
    controller: TvRemoteController,
    state: RemoteUiState,
    haptics: Boolean,
    onSettings: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    var heldKeys by remember { mutableStateOf(emptySet<Int>()) }

    fun holding(keyCode: Int, active: Boolean) {
        heldKeys = if (active) heldKeys + keyCode else heldKeys - keyCode
    }

    Column(
        modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Physical remote chassis
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, ink, Square)
                .background(MaterialTheme.colorScheme.background),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BrandIcon(BrandGlyph.SIGNAL, ink, Modifier.size(18.dp))
                    Column {
                        Text("CONNECTED", style = mono(MaterialTheme.typography.labelSmall), fontWeight = FontWeight.Bold)
                        Text(
                            state.tvName.ifBlank { "Android TV" },
                            style = mono(MaterialTheme.typography.bodySmall),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TextAction("SWITCH", glyph = BrandGlyph.REFRESH, onClick = onDisconnect)
            }
            Rule()

            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Volume rocker
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HoldKeyButton("VOL –", Keys.VOLUME_DOWN, controller, haptics, Modifier.weight(1f), ::holding)
                    HoldKeyButton("MUTE", Keys.VOLUME_MUTE, controller, haptics, Modifier.weight(1f), ::holding)
                    HoldKeyButton("VOL +", Keys.VOLUME_UP, controller, haptics, Modifier.weight(1f), ::holding)
                }

                // D-pad as a real 3x3 cluster
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DpadRow(listOf(null, Keys.DPAD_UP to "▲", null), controller, haptics, ::holding)
                    DpadRow(
                        listOf(
                            Keys.DPAD_LEFT to "◀",
                            Keys.DPAD_CENTER to "OK",
                            Keys.DPAD_RIGHT to "▶",
                        ),
                        controller, haptics, ::holding,
                    )
                    DpadRow(listOf(null, Keys.DPAD_DOWN to "▼", null), controller, haptics, ::holding)
                }

                // Navigation
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HoldKeyButton("BACK", Keys.BACK, controller, haptics, Modifier.weight(1f), ::holding)
                    HoldKeyButton("HOME", Keys.HOME, controller, haptics, Modifier.weight(1f), ::holding)
                    HoldKeyButton("SETTINGS", Keys.SETTINGS, controller, haptics, Modifier.weight(1f), ::holding)
                }

                // Playback + power
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HoldKeyButton("◀◀", Keys.MEDIA_REWIND, controller, haptics, Modifier.weight(1f), ::holding)
                    HoldKeyButton("PLAY", Keys.MEDIA_PLAY_PAUSE, controller, haptics, Modifier.weight(1f), ::holding)
                    HoldKeyButton("▶▶", Keys.MEDIA_FAST_FORWARD, controller, haptics, Modifier.weight(1f), ::holding)
                    HoldKeyButton("POWER", Keys.POWER, controller, haptics, Modifier.weight(1f), ::holding)
                }
            }
            Rule()
            Box(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                val label = state.heldKey ?: if (heldKeys.isEmpty()) {
                    "HOLD ANY KEY TO REPEAT"
                } else {
                    "HOLDING  ${heldKeys.joinToString(" + ") { Keys.label(it) }}"
                }
                Text(
                    label,
                    style = mono(MaterialTheme.typography.labelSmall),
                    fontWeight = if (heldKeys.isEmpty()) FontWeight.Normal else FontWeight.Bold,
                    color = if (heldKeys.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else ink,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextAction("SETTINGS", glyph = BrandGlyph.SETTINGS, onClick = onSettings)
            Text(
                state.host,
                style = mono(MaterialTheme.typography.labelSmall),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DpadRow(
    cells: List<Pair<Int, String>?>,
    controller: TvRemoteController,
    haptics: Boolean,
    onHolding: (Int, Boolean) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (cell in cells) {
            if (cell == null) {
                Spacer(Modifier.size(72.dp))
            } else {
                val (keyCode, label) = cell
                HoldKeyButton(
                    label = label,
                    keyCode = keyCode,
                    controller = controller,
                    haptics = haptics,
                    modifier = Modifier.size(72.dp),
                    onHolding = onHolding,
                    emphasized = keyCode == Keys.DPAD_CENTER,
                    fontSize = if (keyCode == Keys.DPAD_CENTER) 18.sp else 20.sp,
                )
            }
        }
    }
}

@Composable
private fun HoldKeyButton(
    label: String,
    keyCode: Int,
    controller: TvRemoteController,
    haptics: Boolean,
    modifier: Modifier = Modifier,
    onHolding: (Int, Boolean) -> Unit = { _, _ -> },
    emphasized: Boolean = false,
    fontSize: androidx.compose.ui.unit.TextUnit = 13.sp,
) {
    var pressed by remember(keyCode) { mutableStateOf(false) }
    val ink = MaterialTheme.colorScheme.onBackground
    val page = MaterialTheme.colorScheme.background
    val view = LocalView.current
    val inverted = pressed != emphasized

    Surface(
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 58.dp)
            .border(2.dp, ink, Square)
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = Keys.label(keyCode)
                onClick(label = Keys.label(keyCode)) { controller.press(keyCode); controller.release(keyCode); true }
            }
            .pointerInput(keyCode, controller, haptics) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onHolding(keyCode, true)
                        if (haptics) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        controller.press(keyCode)
                        try {
                            tryAwaitRelease()
                        } finally {
                            controller.release(keyCode)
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
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                lineHeight = (fontSize.value + 3).sp,
            )
        }
    }
}
