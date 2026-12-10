---
type: module
owner: overlay
updated: 2026-12-10
---
# Overlay module

Owns `app/src/main/java/com/bgtube/overlay/`. See [[decisions]] (item 4) and [[plan]].

## Code map
- Seam (orchestrator-owned, root package): `PlayerLauncher.open(context, url)` is the only hand-off to the player.
- `overlay/YouTubePlaybackDetector.kt` — pure: `SessionSnapshot` list → `DetectedVideo?` (YouTube pkg + PLAYING only).
- `overlay/YouTubePlaybackState.kt` — `StateFlow<DetectedVideo?>` singleton (M5 collects it).
- `overlay/YouTubeListenerService.kt` — thin `NotificationListenerService`; tracks MediaSessions, never reads notifications.
- `overlay/OverlayPermissions.kt` — pure permission state + `NotificationAccess` parser; `OverlayPermissionChecker.kt` — Android glue (check + settings intents).

## Public interfaces
- You call `PlayerLauncher`; you never import `player/` internals.
- `YouTubePlaybackState.detected: StateFlow<DetectedVideo?>`; `OverlayPermissionChecker.check(context): OverlayPermissions` (`canShowBubble`, `missing`, `RequiredPermission.why`) and `settingsIntent(context, permission)` for the UI to render.
- `DetectedVideo.title` may be null (no metadata); YouTube gives no video id, so hand-off is a best-effort search match.

## Verify
```bash
export JAVA_HOME=$HOME/.local/opt/jdk ANDROID_HOME=$HOME/.local/opt/android-sdk PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

## Gotchas
- No sudo on this machine: toolchain lives in `~/.local/opt` (see [[decisions]] item 6).
- Manifest entries (service, permissions) are orchestrator-owned: request them via `/conflict-report` with the exact XML.
- Never log notification contents (title/channel of other apps) or URLs.
- `ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS` is API 30; older versions only have the listener list (`NotificationSettingsScreen.forSdk`).
- Overlay service uses `foregroundServiceType="specialUse"`; post its notification immediately (Android 14+).
