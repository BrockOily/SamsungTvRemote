# Samsung TV Remote

A fast, no-cloud Android remote for Samsung Tizen smart TVs. It talks to the TV directly over your local network, so it responds instantly. There is no SmartThings account or cloud round-trip.

Built with Kotlin, Jetpack Compose and OkHttp. It was developed and tested on a 2025 Samsung QE65S85F (Tizen). Other 2016+ Tizen models should work, but results vary by model and firmware.

> **Not affiliated with Samsung.** Samsung and SmartThings are trademarks of their respective owners. This project uses the TV's local network interface, which Samsung does not officially document and may change in a firmware update.

## Features

- **Remote tab:** thumb-friendly layout with a large d-pad and OK at the bottom, volume and channel rockers, Home / Back / Menu, source, mute, power and media keys. Arrows, volume and channel repeat while held.
- **Apps tab:** one-tap app launcher, anchored at the bottom of the screen. Add, remove, or load apps from the TV.
- **Floating wheel:** an always-on-top arrow and OK wheel you can drag, resize and use over other apps.
- **Console:** type raw JSON messages or shortcut commands and see the TV's replies, which is useful for debugging and for finding app IDs.
- **Wake-on-LAN:** turn the TV on from standby (implemented, depends on your TV's network settings).
- Pairing token stored on the device, so the Allow prompt appears only once.

## Screenshots

<p>
  <img src="docs/screenshots/TvRemoteImage.png" width="230" alt="Remote tab">
</p>

## How it works

| Purpose | Mechanism |
|---|---|
| Key presses | WebSocket `wss://<tv>:8002/api/v2/channels/samsung.remote.control` (`ms.remote.control` messages) |
| Pairing | First connection shows an **Allow** prompt on the TV; the returned token is saved and reused |
| Launching apps | HTTP `POST http://<tv>:8001/api/v2/applications/<appId>` (default) or the WebSocket `ed.apps.launch` message |
| Checking an app ID | HTTP `GET http://<tv>:8001/api/v2/applications/<appId>` |
| Power on | Wake-on-LAN magic packet (UDP broadcast, port 9) |

On the tested 2025 model, the WebSocket app-launch message and the `ed.installedApp.get` app listing were ignored, while the HTTP launch worked. That is why **Launch apps over HTTP** is on by default.

## Setup on the TV

1. Give the TV a fixed IP, either with a DHCP reservation in your router or a static IP in the TV's network settings.
2. In **Settings → General → Network → Expert Settings**, make sure **IP Remote** is on.
3. For Wake-on-LAN, also turn on **Power On with Mobile** (a wired connection is the most reliable) and note the TV's MAC address.
4. Optionally enable **External Device Manager → Device Connection Manager → Access Notification** so you see the Allow prompt.

## Build the APK

Requirements: [Android Studio](https://developer.android.com/studio) (current stable). Gradle, the Android Gradle Plugin and dependencies are downloaded on first sync.

1. Open this folder in Android Studio and let Gradle sync finish.
2. Build with **Build → Generate App Bundles or APKs → Generate APKs** (or the Gradle task `assembleDebug`).
3. The APK is at `app/build/outputs/apk/debug/app-debug.apk`. Copy it to your phone and install it, allowing installs from that source when asked. Alternatively, connect a phone with USB debugging and press **Run**.

The build is a debug build signed with Android Studio's debug key. For a release build, use **Build → Generate Signed App Bundle / APK** with your own key. Never commit keystores to the repository (they are in `.gitignore`).

## Using the app

1. Open **Setup**, enter the TV's IP address and tap **Save & connect**.
2. Accept the **Allow** prompt on the TV the first time.
3. Use the **Remote** and **Apps** tabs.

### Floating wheel

In **Setup**, switch on **Floating wheel over other apps**. The first time, Android sends you to the "Display over other apps" permission screen. Allow it, return to the app and switch it on again. On Android 13 and newer it also asks for notification permission, which the required foreground service uses.

Drag the top bar to move the wheel, the grip in the bottom-right corner to resize it, and use **X** or the notification's **Stop** action to close it.

### Console commands

| Command | Action |
|---|---|
| `{json}` | Send a raw WebSocket message |
| `key KEY_MUTE` | Send a remote key |
| `launch <id>` | Launch an app (uses the current launch setting) |
| `info` | Fetch the TV's device information over HTTP |
| `status <id>` | Check whether an app ID exists on the TV (HTTP 200 + name = valid) |
| `rest <id>` | Launch an app over HTTP |
| `apps` | Ask the TV for installed apps over the WebSocket (many newer TVs ignore this) |
| `keys A,800,B` | Send keys with delays in ms between them |
| `wake` | Send Wake-on-LAN (needs the MAC address in Setup) |
| `connect`, `clear`, `help` | Reconnect, clear the log, show help |

Example raw message:

```json
{"method":"ms.channel.emit","params":{"event":"ed.installedApp.get","to":"host"}}
```

### Finding app IDs

There is no reliable way to list apps on newer TVs. Instead, test candidate IDs:

1. `status <id>` returns HTTP 200 with the app's name if the ID is valid on your TV.
2. `rest <id>` launches it.
3. Add it in the **Apps** tab (name + ID).

Community lists of Tizen app IDs (for example in the Home Assistant Samsung TV integrations) are a good source of candidates. An app "ID" that starts with `KEY_` is treated as a key macro such as `KEY_HOME,800,KEY_RIGHT,KEY_ENTER`, but IDs are more reliable than macros.

## Project structure

```
app/src/main/java/com/example/tvremote/
  MainActivity.kt     Compose UI: remote, apps, console, setup
  TvClient.kt         TV connection, key/launch/HTTP/Wake-on-LAN logic, console commands
  TvHolder.kt         Shared TvClient instance for the app and the overlay
  OverlayService.kt   Foreground service hosting the floating wheel
  OverlayView.kt      Drawn wheel with drag, resize and key handling
app/src/main/res/     Launcher icon (adaptive vector)
web-remote/           Experimental single-file browser remote
```

## Security, privacy and how to verify

This app is open source, so you can check what it does instead of taking my word for it. It is an unofficial hobby project: it is not audited, it is not affiliated with Samsung, and it is provided as-is under the MIT license. Please read the known risks below before using it.

### What it does and doesn't do
- It connects only to the IP address you enter, which should be your own TV on your local network. It doesn't contact any server of mine and has no analytics, ads or crash reporting.
- It doesn't collect or upload data. The TV's IP, MAC address, pairing token and your app list are stored in the app's private storage on your phone.
- It requests no contacts, location, camera, microphone, storage or SMS access.

### Permissions
See `app/src/main/AndroidManifest.xml`.

| Permission | Why |
|---|---|
| `INTERNET` | Talk to the TV over your network (Android's name for any network access) |
| `SYSTEM_ALERT_WINDOW` | Show the optional floating wheel over other apps. You grant it yourself, only if you turn the wheel on |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Keep the floating wheel running, which Android requires a notification for |
| `POST_NOTIFICATIONS` | Show that notification on Android 13 and newer |

### Known security risks
Most of these only matter if someone untrusted is already on your Wi-Fi or has your unlocked phone. For a normal home network the practical risk is low, but you should know about them.

| Risk | What it means | Mitigation |
|---|---|---|
| **TV identity isn't verified** | The app accepts any TLS certificate from the TV's address. Someone on your network who impersonates the TV (for example by ARP spoofing) could see your pairing token and send commands as the TV. | Keep your Wi-Fi secured, don't use the app on public or shared networks, and use "Forget token" if you suspect a problem. Certificate pinning isn't implemented yet. |
| **Unencrypted HTTP** | App launching and device info use plain HTTP on port 8001, as the TV offers no encrypted alternative. The "secure connection" switch can also be turned off, which sends the token over plain `ws://`. | Leave the secure connection on. Keep the TV on a trusted network. |
| **Anyone on your network can control the TV** | The TV's HTTP interface and Wake-on-LAN packets don't require a login. This is how the TV works and the app can't change it. | Use a guest or separate network for visitors. Never forward the TV's ports to the internet. |
| **Pairing token is stored unencrypted** | It sits in the app's private storage in plain text. Other apps can't read it on a normal phone, but it can be read on a rooted phone. | Don't root a phone you use for this. "Forget token" and removing the TV from the TV's device list invalidate it. |
| **Token appears in the in-app Console log** | The TV's "connected" message contains the token, and the Console shows every message. The log is kept in memory only and is not written to disk. | Don't share screenshots of the Console. |
| **Backups may include app data** | The manifest doesn't disable Android's backup, so settings and the token can end up in device or cloud backups. | Planned hardening: set `android:allowBackup="false"`. |
| **Debug-signed APKs are debuggable** | A debug build lets someone with USB debugging access to your phone read its private data without root. | Use a release build for daily use (see "Build the APK"), and turn off USB debugging when you aren't using it. |
| **Overlay permission is sensitive** | "Display over other apps" is a permission some malicious apps abuse. This app only draws its own small wheel and can't read other apps' screens or input. | Grant it only if you want the wheel, and revoke it in Android's settings otherwise. |
| **Unlocked phone, full control** | The Console can send arbitrary messages to the TV, and the app has no lock of its own. | Use your phone's screen lock. |
| **Dependencies** | The app uses AndroidX / Jetpack Compose and OkHttp (`app/build.gradle.kts`), and the versions aren't automatically kept current. | Check for newer versions when you build, or enable Dependabot on your fork. |
| **Samsung's interface can change or break** | The app uses an undocumented local interface. A firmware update could change its behaviour, including its security properties. | Treat it as a convenience, not a security product. |

### How to verify it yourself
1. **Read the code.** It's a handful of Kotlin files in `app/src/main/java/com/example/tvremote/`.
2. **Build it from source.** This is the safest way to run any app you find online. See "Build the APK".
3. **Check what's installed.** In Android's Settings → Apps → TV Remote → Permissions you should see nothing beyond the table above.
4. **If you download an APK from Releases,** compare its SHA-256 checksum with the one in the release notes (`sha256sum app-debug.apk` on Linux or Mac, `certutil -hashfile app-debug.apk SHA256` on Windows), and you can scan it at [VirusTotal](https://www.virustotal.com). Only install APKs from this repository.
5. **Watch the traffic.** A network monitor on your phone or router should show connections only to your TV's address.

### Reporting a vulnerability
Please open a GitHub issue, or use the repository's **Security → Report a vulnerability** option if it's enabled. Don't include your pairing token or real network details in a report.

## Known limitations

- Samsung can change or restrict the local interface in firmware updates.
- App listing and WebSocket app launching do not work on every model.
- Wake-on-LAN depends on the TV's settings and works most reliably over Ethernet.
- Some apps and secure screens block overlays, so the floating wheel will not appear on top of them.
- Some app IDs in the starter list are unverified and may differ by model or region.

## Contributing

Issues and pull requests are welcome, especially reports of which models and firmware versions work, and verified app IDs.

## License

MIT, see [LICENSE](LICENSE).
