# Cinejoy TV — Android TV WebView app

Target: Xiaomi Mi Box 4, Android 9.

Home URL: https://cinejoy.pk

This is a generic Android TV WebView wrapper. It does not download, decrypt,
bypass DRM, or extract media. Playback depends on the website/player.

## Versions

- **v1.0** (`tag: v1.0`) — First frozen version. Floating left sidebar with HOME and BACK, opened by pressing Left twice.
- **v2.0** (`main`) — TV redesign. No sidebar. Native splash screen, loading bar and error screen with Retry. D-pad focus navigation injected into the site.
- **v2.1** (`main`) — Back to the simple v1 WebView base (no splash screen, no zoom change, no heavy browser script). Sidebar removed. Light D-pad focus script with instant scroll and working OK click on popups. Menu panel on the MENU key or hold BACK.
- **v2.2** (`main`) — Player remote fix. The site player keeps its own keys: Left/Right seek 10 seconds, Up/Down change volume and show the controls, Space toggles play/pause. TV focus navigation only runs on pages and popups.

## Remote controls (v2.2)

| Button | Action |
|---|---|
| Arrow keys | Move focus between cards, links and buttons. In the player, Left/Right seek 10 seconds and Up/Down change volume. |
| OK / Enter | Click the focused item (including popup close buttons) |
| Back | Go back one page, close the menu, or leave fullscreen video |
| Back (hold) | Open the menu panel |
| Menu | Open the menu panel (Home, Reload, Exit) |

## Build without Android Studio

Use the included GitHub Actions workflow:

1. Open **Actions**.
2. Choose **Build Cinejoy TV APK**.
3. Click **Run workflow**.
4. When complete, open the run and download **CinejoyTV-debug-apk**.
5. Extract the downloaded artifact; the APK is `app-debug.apk`.

No Android Studio or emulator is required.
