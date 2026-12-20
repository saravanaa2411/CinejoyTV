# Cinejoy TV — Android TV WebView app

Target: Xiaomi Mi Box 4, Android 9.

Home URL: https://cinejoy.pk

This is a generic Android TV WebView wrapper. It does not download, decrypt,
bypass DRM, or extract media. Playback depends on the website/player.

## Versions

- **v1.0** (`tag: v1.0`) — First frozen version. Floating left sidebar with HOME and BACK, opened by pressing Left twice.
- **v2.0** (`main`) — TV redesign. No sidebar. Native splash screen, loading bar and error screen with Retry. D-pad moves focus between cards and buttons inside the site. Menu panel on the MENU key.

## Remote controls (v2.0)

| Button | Action |
|---|---|
| Arrow keys | Move focus between cards, links, buttons and video controls |
| OK / Enter | Open the focused item |
| Back | Go back one page, close the menu, or leave fullscreen video |
| Back on the home page, twice | Exit the app |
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
