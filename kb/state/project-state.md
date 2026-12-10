---
type: state
owner: orchestrator
updated: 2026-12-09
---
# Project state
- Repo created, Jarvis team workflow adapted (agents: player, overlay). Guard tests 162/162.
- M0 done (2026-12-09): toolchain in `~/.local/opt` (no sudo), Compose scaffold, `PlayerLauncher` and `StreamExtractor` interfaces. `assembleDebug`, `testDebugUnitTest` (no sources yet) and `lintDebug` green.
- M1 merged (#8, 2026-12-10): paste and play in-app. Not yet run on a phone; test APK at `~/BGTube-test.apk`.
- In flight: M4 overlay (#3, PR #6). Needs a fix before merge: `ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS` is API 30, minSdk is 26. Manifest entries (#5) land after the merge.
- Next: owner phone test of M1, then M2/M3 (player) and M5 (overlay). One agent at a time (owner: keep CPU low).
