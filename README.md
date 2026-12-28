# Ottamote

A clean-room, native Android/Google TV remote with automatic TV discovery and real press-and-hold key support. Licensed under the GLWTS Public License; see [LICENSE](LICENSE).

## What it does

- **No IP addresses.** Ottamote finds Android TV / Google TV devices on your Wi‑Fi via DNS‑SD/mDNS (`_androidtvremote2._tcp`) and shows them as a simple list. Tap **PAIR**, read the 6-character code on your TV, and you're in.
- **Multiple TVs, multiple networks.** Pair as many TVs as you like. Paired TVs are remembered by their certificate, not by a single hard-coded address, so the same app works on different Wi‑Fi networks with different TVs. When a paired TV appears on the current network, it connects automatically; you can switch TVs with one tap.
- **Manual fallback.** If your network blocks mDNS, **TV not showing up?** reveals an address field.
- **Feels like a remote.** A chunky tactile D-pad with a bold OK key, volume rocker, mute, back/home/settings/power, and playback buttons. Press-and-hold repeats; release (or cancel the gesture) stops cleanly. Optional haptics.
- **Settings.** Light / Dark / System theme, auto-connect toggle, haptics toggle, paired TV management, and support.
- **Support.** Donations use the same direct UPI link pattern as the other letsimplfyi apps: ₹20 / ₹50 / ₹100 / ₹500 or any amount, opening your own UPI app. Ottamote never touches money.

## Long press

Every remote button sends `START_LONG` on touch down and `END_LONG` on release or gesture cancellation. Accessibility clicks send `SHORT`. `KeyHoldTracker` guarantees that every accepted press is paired with exactly one release, including gesture cancellation and connection teardown.

## Visual style

The interface follows <https://brand.letsimpl.fyi/> as its stronger base: high-contrast monochrome, monospace typography, square corners, 2px ink rules, 24px square-cap stroke icons, and status colour encoded by icon plus an 8px left bar (never colour alone). Android edge-to-edge insets keep the `ottamote` wordmark clear of the status bar / notification edge, and the top bar uses 48dp Material touch targets.

Ottamote's mark is a bold round **O** that doubles as a circular remote body (D-pad, round OK button, two shortcut dots and signal arcs), drawn from scratch as vector resources: an adaptive launcher icon, theme-aware splash screen, and in-app brand mark. The full identity kit lives in the `letsimplfyi/brand` repo (`assets/ottamote/`).

## Pairing and connecting

1. Connect your phone and TV to the same Wi‑Fi network.
2. Ottamote scans for nearby Android TV / Google TV devices automatically (Wi‑Fi multicast lock is acquired for mDNS).
3. Tap **PAIR** on the TV you want, type the 6-character code shown on the TV, and tap **PAIR**.
4. The client identity and TV certificate pin are stored in Android encrypted preferences; subsequent launches reconnect automatically when that TV is on the network.

Keys are sent only over the local network after you press a remote button. No account, no cloud, no tracking.

## Build

The project uses Android Gradle Plugin, Kotlin, Compose, Bouncy Castle for a self-signed client certificate, and AndroidX Security Crypto for credential storage.

With Nix, `flake.nix` provides JDK 17 and a minimal Android SDK (API 35, build-tools 35.0.0, platform-tools, cmdline-tools — no emulator, NDK, or system images), plus an `ottamote-gradlew` wrapper that passes the NixOS AAPT2 override:

```sh
nix develop
ottamote-gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:bundleRelease
```

Without Nix, set `ANDROID_HOME` to an SDK with API 35 and run `./gradlew :app:testDebugUnitTest :app:assembleDebug`.

## CI and releases

`.github/workflows/android.yml` runs tests and builds debug + release APKs and a release AAB on every push, PR and manual dispatch. Pushing a `v*` tag (for example `v0.1.0`) publishes a GitHub Release with the release APK and AAB attached.

Production release signing is configured via repository secrets `OTTAMOTE_KEYSTORE_BASE64`, `OTTAMOTE_STORE_PASSWORD`, `OTTAMOTE_KEY_ALIAS` and `OTTAMOTE_KEY_PASSWORD`. Until those are set, release builds are signed with the CI debug key so artifacts remain installable.
