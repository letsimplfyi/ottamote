package dev.ottamote

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun SettingsScreen(
    state: RemoteUiState,
    settings: AppSettings,
    onTheme: (ThemeMode) -> Unit,
    onAutoConnect: (Boolean) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onForget: (String) -> Unit,
    onForgetAll: () -> Unit,
    onBack: () -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Column(
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextAction("BACK", glyph = BrandGlyph.BACK, onClick = onBack)
            Text("SETTINGS", style = mono(MaterialTheme.typography.titleMedium), fontWeight = FontWeight.Bold)
        }

        SectionCard {
            CardHeading("APPEARANCE", BrandGlyph.SETTINGS)
            FieldLabel("THEME")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (mode in ThemeMode.entries) {
                    BrandButton(
                        mode.name,
                        primary = settings.theme == mode,
                        modifier = Modifier.weight(1f),
                        onClick = { onTheme(mode) },
                    )
                }
            }
            SettingsToggle(
                "AUTO-CONNECT PAIRED TVS",
                "When a TV you paired appears on this Wi‑Fi, connect right away.",
                settings.autoConnect,
                onAutoConnect,
            )
            SettingsToggle(
                "BUTTON HAPTICS",
                "A small vibration when you press a remote key.",
                settings.haptics,
                onHaptics,
            )
        }

        SupportCard()

        SectionCard {
            CardHeading("PAIRED TVS", BrandGlyph.TV)
            if (state.paired.isEmpty()) {
                Text(
                    "No TVs paired yet. Pair one from the home screen and it will be remembered here.",
                    style = mono(MaterialTheme.typography.bodySmall),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                state.paired.forEach { tv ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tv.name, style = mono(MaterialTheme.typography.bodyMedium), fontWeight = FontWeight.Bold)
                            Text(
                                "${tv.hosts.size} ADDRESS${if (tv.hosts.size == 1) "" else "ES"} SAVED",
                                style = mono(MaterialTheme.typography.labelSmall),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextAction("FORGET", destructive = true, glyph = BrandGlyph.TRASH, onClick = { onForget(tv.fingerprint) })
                    }
                    Rule(1.dp)
                }
                TextAction("FORGET ALL TVS", destructive = true, onClick = onForgetAll)
            }
        }

        Text(
            "ottamote 0.1.0  ·  GLWTS LICENSE  ·  LOCAL NETWORK ONLY",
            style = mono(MaterialTheme.typography.labelSmall),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Text(
            "No account. No cloud. No tracking.",
            style = mono(MaterialTheme.typography.labelSmall),
            color = ink,
        )
    }
}

@Composable
private fun SettingsToggle(
    title: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = mono(MaterialTheme.typography.bodySmall), fontWeight = FontWeight.Bold)
                Text(
                    description,
                    style = mono(MaterialTheme.typography.labelSmall),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                onClick = { onChange(!checked) },
                shape = Square,
                color = if (checked) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .border(2.dp, MaterialTheme.colorScheme.onBackground, Square)
                    .size(width = 64.dp, height = 36.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (checked) Arrangement.End else Arrangement.Start,
                    modifier = Modifier.padding(4.dp),
                ) {
                    Box(
                        Modifier
                            .size(24.dp)
                            .background(if (checked) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground),
                    )
                }
            }
        }
    }
}
