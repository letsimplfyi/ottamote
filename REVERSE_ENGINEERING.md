# UniMote behavior notes

Static inspection of the supplied `Universal+TV+Remote+Control_1.8.1_APKPure.xapk` (package `sensustech.universal.tv.remote.control`, version 1.8.1). The APK was not installed or run. Decompiled output is kept outside this workspace in `/tmp/opencode/unimote-jadx`.

## Findings relevant to press-and-hold

- The standard remote screen wires its buttons through click listeners (`p8/p.java` → `p8/o.java`); its D-pad does not get a touch listener. These handlers dispatch one key command per click.
- The Android TV Remote v2 key sender (`I/a.java`) constructs a `RemoteProto.KeyInject` with direction `3` for every key. In the protocol schema, `3` means `SHORT`; UniMote's sender does not send `START_LONG` or `END_LONG` on this path.
- Android TV Remote v2 defines `START_LONG` (`1`), `END_LONG` (`2`), and `SHORT` (`3`). A hold-capable client can send the start when the finger goes down and the end on release. The release must also be sent on cancellation/disconnect so a key cannot remain logically down.
- UniMote's Roku D-pad is a notable exception: `p8/s.java` attaches a touch listener that routes down/up separately. It calls `p8/s.b()` on touch-down and `p8/s.c()` on touch-up. The generic remote does not follow that pattern.

## Independent implementation direction

Build a small native Android MVP for Android TV / Google TV Remote v2 first. Keep the implementation independent: use original UI/code and protocol-level facts, not UniMote source or assets. For D-pad controls, transmit press-start on down and press-end on up/cancel; preserve single `SHORT` actions for non-hold buttons where appropriate. Serialize network writes and release any held key when the connection closes.

The attached ADB device identifies as `FlipkartTV`, Android 11 (API 30), and has `com.google.android.tv.remote.service` installed. No pairing or remote key was sent during inspection. Live verification will require permission because pairing displays a prompt on the TV and key tests change its state.
