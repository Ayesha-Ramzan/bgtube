---
type: decisions
owner: orchestrator
updated: 2026-12-09
---
# Decisions

1. **Native Android (Kotlin/Compose)**, not Flutter/React Native/PWA. Background playback, foreground service, overlay window and media-session listening are all platform APIs; a cross-platform layer adds risk for zero benefit here.
2. **NewPipeExtractor** (GPL-3.0, pure Java, no API key) resolves stream URLs; **Media3 ExoPlayer** plays them. yt-dlp rejected: needs Python runtime on the phone. WebView/IFrame embed rejected: pauses in background, no audio-only.
   - License note: NewPipeExtractor is GPLv3, so the app is GPLv3 if distributed. Fine for personal use; tell the owner before any store release.
   - YouTube breaks extractors periodically: bump the NewPipeExtractor version first when playback fails with extraction errors.
3. **Video/Audio mode** = same MediaSessionService; audio mode disables the video track (`TRACK_TYPE_VIDEO`) and prefers the best audio-only stream; position is preserved on switch.
4. **Floating icon** = NotificationListenerService + MediaSessionManager (state PLAYING on `com.google.android.youtube`) + `TYPE_APPLICATION_OVERLAY` bubble. Needs overlay permission and notification access (user-granted). Exact video id is not exposed by YouTube's session, so the hand-off resolves title/channel via search — best effort, documented as such.
5. minSdk 26, target current stable.
6. **Toolchain gap:** this machine has no JDK, Android SDK or Gradle (only yt-dlp, node). Install needs sudo (JDK 21, Android cmdline-tools, platform/build-tools); wait for the owner's OK.
