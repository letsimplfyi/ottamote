package dev.ottamote

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.ottamote.protocol.DiscoveredTv

@Composable
internal fun SetupScreen(
    controller: TvRemoteController,
    state: RemoteUiState,
    onSettings: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    var code by remember { mutableStateOf("") }
    var showManual by remember { mutableStateOf(false) }
    var manualHost by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatusBanner(state.status, state.isError, state.stage)

        when (state.stage) {
            RemoteUiState.Stage.ENTER_CODE -> {
                SectionCard {
                    CardHeading("ENTER THE CODE ON YOUR TV", BrandGlyph.TV)
                    Text(
                        "Your TV is showing a 6-character code. Type it below to finish pairing.",
                        style = mono(MaterialTheme.typography.bodySmall),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    BrandTextField(
                        value = code,
                        onValueChange = { code = it.filter(Char::isLetterOrDigit).take(6).uppercase() },
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Ascii,
                        imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                        onDone = { controller.submitCode(code) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BrandButton(
                            "PAIR",
                            primary = true,
                            enabled = code.length == 6,
                            modifier = Modifier.weight(1f),
                            onClick = { controller.submitCode(code) },
                        )
                        TextAction("CANCEL", onClick = { code = ""; controller.cancelPairing() })
                    }
                }
            }
            else -> {
                SectionCard {
                    CardHeading("FIND YOUR TV", BrandGlyph.TV)
                    Text(
                        "Make sure your TV is on and on the same Wi‑Fi. Paired TVs connect automatically.",
                        style = mono(MaterialTheme.typography.bodySmall),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            when {
                                state.discovered.isNotEmpty() -> "${state.discovered.size} TV FOUND NEARBY"
                                state.stage == RemoteUiState.Stage.SCANNING -> "SCANNING FOR TVS…"
                                else -> "NO TVS FOUND YET"
                            },
                            style = mono(MaterialTheme.typography.labelSmall),
                            fontWeight = FontWeight.Bold,
                        )
                        TextAction("SCAN AGAIN", glyph = BrandGlyph.REFRESH, onClick = { controller.rescan() })
                    }
                    Rule(1.dp)

                    state.discovered.forEach { tv ->
                        val paired = state.paired.firstOrNull { tv.host in it.hosts }
                        TvRow(
                            title = paired?.name ?: tv.label,
                            subtitle = if (paired != null) "PAIRED  ·  READY TO CONNECT" else "NEW TV  ·  TAP TO PAIR",
                            action = if (paired != null) "CONNECT" else "PAIR",
                            icon = BrandGlyph.TV,
                            onClick = {
                                if (paired != null) controller.connectToPaired(paired.fingerprint)
                                else controller.pairDiscovered(tv)
                            },
                        )
                    }

                    val unadvertised = state.paired.filter { tv -> state.discovered.none { it.host in tv.hosts } }
                    if (unadvertised.isNotEmpty()) {
                        Text(
                            "YOUR PAIRED TVS",
                            style = mono(MaterialTheme.typography.labelSmall),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        unadvertised.forEach { tv ->
                            TvRow(
                                title = tv.name,
                                subtitle = "SAVED  ·  NOT ON THIS NETWORK RIGHT NOW",
                                action = "TRY",
                                icon = BrandGlyph.SIGNAL,
                                onClick = { controller.connectToPaired(tv.fingerprint) },
                                onForget = { controller.forgetTv(tv.fingerprint) },
                            )
                        }
                    }

                    if (state.discovered.isEmpty() && state.paired.isEmpty() && state.stage == RemoteUiState.Stage.SCANNING) {
                        Text(
                            "Looking for Android TV and Google TV devices. This usually takes a few seconds.",
                            style = mono(MaterialTheme.typography.bodySmall),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    AnimatedVisibility(showManual) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Rule(1.dp)
                            FieldLabel("TV ADDRESS (ONLY IF AUTO-DETECTION FAILS)")
                            BrandTextField(
                                value = manualHost,
                                onValueChange = { manualHost = it },
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            BrandButton(
                                "PAIR BY ADDRESS",
                                primary = false,
                                enabled = manualHost.isNotBlank() && state.stage != RemoteUiState.Stage.PAIRING,
                                onClick = { controller.pairDirect(manualHost) },
                            )
                        }
                    }
                    TextAction(
                        if (showManual) "HIDE ADDRESS" else "TV NOT SHOWING UP?",
                        onClick = { showManual = !showManual },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "ANDROID TV / GOOGLE TV",
                style = mono(MaterialTheme.typography.labelSmall),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextAction("SETTINGS", glyph = BrandGlyph.SETTINGS, onClick = onSettings)
        }
    }
}

@Composable
private fun StatusBanner(text: String, isError: Boolean, stage: RemoteUiState.Stage) {
    val danger = dangerColor()
    val ink = MaterialTheme.colorScheme.onBackground
    val page = MaterialTheme.colorScheme.background
    val glyph = when {
        isError -> BrandGlyph.ERROR
        stage == RemoteUiState.Stage.CONNECTING || stage == RemoteUiState.Stage.PAIRING -> BrandGlyph.CLOCK
        else -> BrandGlyph.INFO
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(2.dp, if (isError) danger else ink, Square)
            .drawBehind {
                if (isError) drawRect(color = danger, size = androidx.compose.ui.geometry.Size(8.dp.toPx(), size.height))
            }
            .background(page),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.background(if (isError) danger else ink).padding(horizontal = 10.dp, vertical = 12.dp)) {
            Text(
                if (isError) "CHECK" else "STATUS",
                style = mono(MaterialTheme.typography.labelSmall),
                fontWeight = FontWeight.Bold,
                color = page,
            )
        }
        BrandIcon(
            glyph,
            tint = if (isError) danger else ink,
            modifier = Modifier.padding(start = 12.dp).size(18.dp),
        )
        Text(
            text,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 10.dp),
            style = mono(MaterialTheme.typography.bodySmall),
            color = if (isError) danger else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TvRow(
    title: String,
    subtitle: String,
    action: String,
    icon: BrandGlyph,
    onClick: () -> Unit,
    onForget: (() -> Unit)? = null,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                BrandIcon(icon, ink, Modifier.size(20.dp))
                Column {
                    Text(title, style = mono(MaterialTheme.typography.bodyMedium), fontWeight = FontWeight.Bold)
                    Text(
                        subtitle,
                        style = mono(MaterialTheme.typography.labelSmall),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BrandButton(action, primary = true, onClick = onClick)
                if (onForget != null) {
                    TextAction("FORGET", destructive = true, glyph = BrandGlyph.TRASH, onClick = onForget)
                }
            }
        }
        Rule(1.dp)
    }
}
