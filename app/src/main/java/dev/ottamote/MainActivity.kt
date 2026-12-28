package dev.ottamote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private enum class Screen { HOME, SETTINGS, SUPPORT }

class MainActivity : ComponentActivity() {
    private lateinit var controller: TvRemoteController
    private lateinit var settings: SettingsStore

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        setTheme(R.style.Theme_Ottamote_App)
        super.onCreate(savedInstanceState)
        settings = SettingsStore(this)
        controller = TvRemoteController(this, settings)
        controller.start()
        setContent {
            val appSettings by settings.state.collectAsState()
            OttamoteTheme(appSettings.theme) {
                val dark = LocalDarkTheme.current
                LaunchedEffect(dark) {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                OttamoteApp(controller, settings, appSettings)
            }
        }
    }

    override fun onDestroy() {
        if (::controller.isInitialized) controller.close()
        super.onDestroy()
    }
}

@Composable
private fun OttamoteApp(
    controller: TvRemoteController,
    settings: SettingsStore,
    appSettings: AppSettings,
) {
    val state by controller.state.collectAsState()
    var screen by remember { mutableStateOf(Screen.HOME) }

    BackHandler(enabled = screen != Screen.HOME) {
        screen = if (screen == Screen.SUPPORT) Screen.SETTINGS else Screen.HOME
    }

    val ink = MaterialTheme.colorScheme.onBackground
    val page = MaterialTheme.colorScheme.background

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(page),
        color = page,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 20.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BrandMark(tint = ink, modifier = Modifier.size(30.dp))
                        Box(Modifier.background(ink).padding(horizontal = 10.dp, vertical = 4.dp)) {
                            Text(
                                "ottamote",
                                style = mono(MaterialTheme.typography.headlineSmall),
                                fontWeight = FontWeight.Bold,
                                color = page,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconAction(BrandGlyph.HEART, "Support") { screen = if (screen == Screen.SUPPORT) Screen.HOME else Screen.SUPPORT }
                        IconAction(BrandGlyph.SETTINGS, "Settings") { screen = if (screen == Screen.SETTINGS) Screen.HOME else Screen.SETTINGS }
                    }
                }
                Rule()

                when (screen) {
                    Screen.HOME -> {
                        if (state.stage == RemoteUiState.Stage.CONNECTED) {
                            RemoteScreen(
                                controller = controller,
                                state = state,
                                haptics = appSettings.haptics,
                                onSettings = { screen = Screen.SETTINGS },
                                onDisconnect = { controller.disconnect() },
                            )
                        } else {
                            SetupScreen(
                                controller = controller,
                                state = state,
                                onSettings = { screen = Screen.SETTINGS },
                            )
                        }
                    }
                    Screen.SETTINGS -> SettingsScreen(
                        state = state,
                        settings = appSettings,
                        onTheme = settings::setTheme,
                        onAutoConnect = controller::setAutoConnect,
                        onHaptics = settings::setHaptics,
                        onForget = controller::forgetTv,
                        onForgetAll = controller::forgetAll,
                        onBack = { screen = Screen.HOME },
                    )
                    Screen.SUPPORT -> SupportScreen(onBack = { screen = Screen.HOME })
                }

                Spacer(Modifier.size(8.dp))
                Text(
                    "ANDROID TV / GOOGLE TV  ·  LOCAL REMOTE",
                    style = mono(MaterialTheme.typography.labelSmall),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun IconAction(glyph: BrandGlyph, label: String, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onBackground
    val page = MaterialTheme.colorScheme.background
    Surface(
        onClick = onClick,
        shape = Square,
        color = page,
        modifier = Modifier
            .size(48.dp)
            .border(2.dp, ink, Square)
            .semantics { contentDescription = label },
    ) {
        Box(contentAlignment = Alignment.Center) {
            BrandIcon(glyph, ink, Modifier.size(22.dp))
        }
    }
}
