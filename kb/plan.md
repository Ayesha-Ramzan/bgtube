---
type: plan
owner: orchestrator
updated: 2026-12-09
---
# Development plan

| M | Goal | Owner | Done when |
|---|---|---|---|
| M0 | Toolchain + Gradle scaffold (empty Compose app builds, CI-less) | orchestrator | `./gradlew :app:assembleDebug` green |
| M1 | Link paste → resolve → play in-app (video) | player | unit tests + emulator play |
| M2 | MediaSessionService: background/screen-off, notification controls | player | verified on device/emulator with screen off |
| M3 | Audio mode toggle (position kept) | player | tests + device check |
| M4 | Detection of YouTube playing (listener) + permissions onboarding | overlay | tests + device check |
| M5 | Floating bubble + tap hand-off to player | overlay | bubble only while playing; opens video |
| M6 | Hardening: error states, battery-optimization hint, release APK | both | full manual checklist in kb/ |

M1+M4 run in parallel after M0 (interface `PlayerLauncher.open(context, url)` and extractor interface land in M0).
Not promised: "100%" — YouTube-side changes can break extraction; the plan includes a clear update path (decision 2).
