---
type: module
owner: player
updated: 2026-12-10
---
# Player module

Owns `app/src/main/java/com/bgtube/player/` and `ui/`. See [[decisions]] and [[plan]].

## Code map
- Seams (orchestrator-owned, root package): `PlayerLauncher`, `StreamExtractor`, `ResolvedStreams`.
- `player/YouTubeUrlParser`: untrusted link → `VideoRef` (id, start seconds).
- `player/NewPipeStreamExtractor`: `StreamExtractor` impl (validation, hard timeout, typed errors).
- `player/NewPipeSource` + `OkHttpDownloader`: the only network code for resolving.
- `player/StreamSelector`: pure choice of streams. `PlaybackError`: error enum and exception mapping.
- `player/PlaybackEngine` / `ExoPlaybackEngine`: ExoPlayer behind a fakeable interface.
- `player/BgTubePlayerLauncher`: `PlayerLauncher` impl (intent to `MainActivity`).
- `ui/PlayerViewModel` (state, owns the engine) and `ui/PlayerScreen`.

## Public interfaces
- `BgTubePlayerLauncher.open(context, url)`. Do not change the seam signatures: ask via `/conflict-report`.
- `ResolvedStreams`: `videoUrl == audioUrl` is one muxed stream; different URLs are merged; null `videoUrl` is audio only.

## Verify
```bash
export JAVA_HOME=$HOME/.local/opt/jdk ANDROID_HOME=$HOME/.local/opt/android-sdk PATH=$HOME/.local/opt/jdk/bin:$PATH
taskset -c 0 nice -n 19 ./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```
A full run takes about 9 minutes on one core.

## Gotchas
- No sudo on this machine: toolchain lives in `~/.local/opt` (see [[decisions]] item 6).
- Unit tests never touch the network; the extractor sits behind `StreamExtractor`.
- New dependencies go into `gradle/libs.versions.toml` via the orchestrator.
- Never log or keep extractor/HTTP exceptions: their messages carry URLs. `PlaybackException` drops the cause.
- A blocking socket read ignores coroutine cancellation, hence the separate scope in `NewPipeStreamExtractor`.
- Only progressive-delivery streams are used; live needs `media3-exoplayer-hls` (not a dependency yet).
- M1 is foreground only: `MainActivity.onStop` pauses. M2 moves the engine into a `MediaSessionService`.
- `VideoStream.isVideoOnly` field access is deprecated (compiler warning in `NewPipeSource`); use `isVideoOnly()` next time that file changes.
