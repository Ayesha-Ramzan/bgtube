---
type: module
owner: player
updated: 2026-12-09
---
# Player module

Owns `app/src/main/java/com/bgtube/player/` and `ui/`. See [[decisions]] and [[plan]].

## Code map
- Seams (orchestrator-owned, root package): `PlayerLauncher`, `StreamExtractor`, `ResolvedStreams`.
- Nothing in `player/` or `ui/` yet (M0 scaffold only).

## Public interfaces
- You implement `PlayerLauncher` and `StreamExtractor`. Do not change their signatures: ask via `/conflict-report`.

## Verify
```bash
export JAVA_HOME=$HOME/.local/opt/jdk ANDROID_HOME=$HOME/.local/opt/android-sdk PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

## Gotchas
- No sudo on this machine: toolchain lives in `~/.local/opt` (see [[decisions]] item 6).
- Unit tests never touch the network; the extractor sits behind `StreamExtractor`.
- New dependencies (Media3, NewPipeExtractor, coroutines) go into `gradle/libs.versions.toml` via the orchestrator: list exact coordinates in the PR or a conflict report.
