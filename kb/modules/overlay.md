---
type: module
owner: overlay
updated: 2026-12-10
---
# Overlay module

Owns `app/src/main/java/com/bgtube/overlay/`. See [[decisions]] (item 4) and [[plan]].

## Code map
- Seam (orchestrator-owned, root package): `PlayerLauncher` is the only hand-off to the player: `open` (bubble, opens the screen) and `playAudio` (notification, no screen).
- `overlay/YouTubePlaybackDetector.kt` — pure: `SessionSnapshot` list → `DetectedVideo?` (YouTube pkg + PLAYING only).
- `overlay/YouTubePlaybackState.kt` — `StateFlow<DetectedVideo?>` singleton.
- `overlay/YouTubeListenerService.kt` — thin `NotificationListenerService`; tracks MediaSessions, never reads notifications; hosts the bubble and pauses YouTube.
- `overlay/BubbleController.kt` — detection → bubble, tap → hand-off. `BubbleVisibility.kt` (pure, hide delay), `BubblePlacement.kt` (pure geometry), `BubbleWindow.kt` (overlay windows, drag, message).
- "Play as audio" (#15): `AudioOffer.kt` (pure notification state), `AudioHandoff.kt` (pure tap decisions), `PlaybackPosition.kt` (pure position estimate), `AudioOfferController.kt` + `AudioOfferNotification.kt` (glue, `PlayAudioReceiver`).
- `overlay/Handoff.kt` — `VideoSearch` interface, timeout, result; `VideoMatcher.kt` — pure matching.
- `overlay/NewPipeVideoSearch.kt` + `SearchDownloader.kt` — the only network code here.
- `overlay/OverlayWiring.kt` — `App.onCreate` sets the `PlayerLauncher`.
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
- No foreground service: the system-bound listener hosts the bubble, so no background start can be refused. If a phone kills it anyway, a `specialUse` service is the fallback.
- A match needs equal title and channel and exactly one such video. Translated titles or ads end in "not found".
- `NewPipe.init` is process-global: only initialise when `getDownloader()` is null.
- Background activity start relies on "draw over other apps". Xiaomi/MIUI has an extra "pop-up while in background" permission; untested.
- Our audio-focus request pauses YouTube when loading starts, so a failure after that resumes it.
- The "Play as audio" notification needs notification access only. Without `POST_NOTIFICATIONS` (Android 13+) it is silently not shown.
- Granting overlay permission while a video keeps playing shows the bubble only at the next playback change.
