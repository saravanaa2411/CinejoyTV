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
- **v2.3** (`main`) — Player menus work with the D-pad. Press Down (or OK) to focus the player controls. Left/Right move between the player buttons and OK clicks them. Down from the bottom row returns to watching, where Left/Right seek again. Player popups (Servers, Subtitles, Settings) are fully navigable, and Back closes a popup or leaves the controls.
- **v2.4** (`main`) — Player popups fit the TV screen. The Settings popup was taller than the 960×540 TV viewport, so its top was cut off. It now fits on screen and scrolls inside, and focus scrolls with the D-pad to show lower rows.
- **v2.5** (`main`) — Loading screen at app start. The screen shows a pulsing play logo, the app name and a progress bar that follows the page load. It fades out when the site is ready, with a short minimum time so the animation is visible.
- **v2.6** (`main`) — Loading screen waits for the real site content. The site loads in the background, but its page shell finishes before the poster rows appear. The loading screen now stays until the content is on screen (up to 40 seconds), and it hides at once on a network error. The progress bar stops at 92% until the content is ready.
- **v2.7** (`main`) — On-screen address prompt. If the saved website address does not load, the app asks you to type a new address, saves it in the app, and loads it. A menu option resets the address to the default. The address is saved on the device, so you are not asked again unless it fails.

## Remote controls (v2.6)

| Button | Action |
|---|---|
| Arrow keys | Move focus between cards, links and buttons. In the player with no control focused, Left/Right seek 10 seconds and Up/Down change volume. With the player controls focused, arrows move between the player buttons. |
| OK / Enter | Click the focused item. In the player with no control focused, open the control bar. |
| Back | Close a player popup, leave the player controls, go back one page, close the menu, or leave fullscreen video |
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
