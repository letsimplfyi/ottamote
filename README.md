# Ottamote

Licensed under the GLWTS Public License; see [LICENSE](LICENSE).

Ottamote is an independent Android/Google TV remote MVP. The first target is the connected FlipkartTV (Android 11) and devices that support Android TV Remote v2.

## Long press

Every remote button (D-pad, volume, playback, navigation) sends `START_LONG` when touch begins and `END_LONG` on release or gesture cancellation. Normal accessibility clicks send `SHORT`. Press events are serialized over the remote connection, and held keys are released when the control screen or connection is closed.

## Controls

- D-pad with `OK` and press-and-hold repeat
- `VOL-`, `MUTE`, `VOL+` with press-and-hold repeat
- `BACK`, `HOME`, `SETTINGS`, `POWER`
- `REW`, `PLAY` (play/pause), `FF`
- Live status bar with pair/link state, error callouts, haptic feedback, and a held-key readout
- Auto-reconnect to the last paired TV on launch

## Pairing and connecting

1. Connect the phone and TV to the same Wi-Fi network.
2. Enter the TV's IP address and tap **Pair TV**.
3. Read the six-character code shown on the TV and enter it in Ottamote.
4. Tap **Finish pairing**. The client identity and TV certificate pin are stored in Android encrypted preferences.
5. Reconnect with the same IP on later launches.

Pairing opens a visible code prompt on the TV. Keys are sent only after the user presses a remote control button.

## Visual style

The interface follows the reference at <https://brand.letsimpl.fyi/>: high-contrast monochrome, system monospace typography, square corners, and strong rules. No brand assets are reused.

## Scope

This cut covers manual-IP pairing, Android TV Remote v2 key injection, and hold/release semantics. It does not yet include discovery, casting, IR, or other TV-brand protocols.

## Build

The project uses Android Gradle Plugin, Kotlin, Compose, Bouncy Castle for a self-signed client certificate, and AndroidX Security Crypto for credential storage. Build with an Android SDK containing API 35:

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
