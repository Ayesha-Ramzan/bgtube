---
type: state
owner: orchestrator
updated: 2026-12-09
---
# Project state
- Repo created, Jarvis team workflow adapted (agents: player, overlay). Guard tests 162/162.
- M0 done (2026-12-09): toolchain in `~/.local/opt` (no sudo), Compose scaffold, `PlayerLauncher` and `StreamExtractor` interfaces. `assembleDebug`, `testDebugUnitTest` (no sources yet) and `lintDebug` green.
- M1–M5 merged (2026-12-10, #6, #8, #11, #13); app icon added. 114 unit tests, lint green. APK: `~/BGTube.apk` (debug build).
- Phone check 2026-12-10 (OPPO CPH2001, Android 11, adb install): launch, playback, home and screen off, media-key pause OK; one ~20 s buffering stall early in a 1080p60 video. Audio mode, notification UI, floating icon and hand-off not yet checked. Installing from WhatsApp gave "App not installed" (cause unknown).
- Next (M6): owner phone test (play, home/screen off, notification controls, audio mode, permissions, floating icon, tap hand-off), then fix findings.
- Follow-ups: live streams unsupported; duplicate downloader in `overlay/` and `player/`; no signed release build.
- Build with one core (owner: keep CPU low): `taskset -c 0 nice -n 19 ./gradlew ...`.
