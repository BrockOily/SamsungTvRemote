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

## Security and privacy

- All traffic stays on your local network. Nothing is sent to Samsung or any third party by this app.
- The TV's self-signed certificate is accepted, but only for the IP address you enter.
- The pairing token and your settings are stored in the app's private storage on the phone. The app allows plain HTTP traffic because the TV's HTTP API on port 8001 is unencrypted.
- Anyone on your network who can reach the TV can send it commands. Keep your Wi-Fi secured.

## Known limitations

- Samsung can change or restrict the local interface in firmware updates.
- App listing and WebSocket app launching do not work on every model.
- Wake-on-LAN depends on the TV's settings and works most reliably over Ethernet.
- Some apps and secure screens block overlays, so the floating wheel will not appear on top of them.
- Some app IDs in the starter list are unverified and may differ by model or region.

## Contributing

Issues and pull requests are welcome, especially reports of which models and firmware versions work, and verified app IDs.

## License

MIT, see [LICENSE](LICENSE). Replace the placeholder name in the license with your own before publishing.
