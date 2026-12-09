# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

**BGTube** — an Android app: paste a YouTube link, play it with **background playback** (home screen, screen off, other apps), a **Video / Audio mode** switch, and a **floating icon** that appears only while the YouTube app is playing something and opens that video in BGTube on tap.

## How we work

The owner writes Roman Urdu — reply in simple Roman Urdu with a clear recommendation. Code, docs,
issues, PRs and commits are in English.

**The team.** One **orchestrator** session (main checkout, `main`) and two module agents —
**player** and **overlay** — each its own Claude Code session in its own worktree
(`.claude/worktrees/<name>` on `agent/<name>`). An agent edits only the paths it owns
(`.claude/team/roster.json`, enforced by hooks) and reaches `main` only through a reviewed,
squash-merged PR on the private GitHub remote. Your SessionStart briefing says which role you are.
Protocol: `.claude/rules/team-protocol.md`.

**If you are the orchestrator:** your persona (`.claude/team/personas/orchestrator.md`) governs.
Talk to the owner and take product/architecture decisions with them; turn those into task packets
(`/assign-task`: goal, acceptance criteria, constraints — not the implementation plan). Agents plan,
code and test; you review (`/review-pr`), return findings, merge (`/merge-pr`) and improve the team
system. Do not write module code for an agent. Run `/orient` at session start.

**If you are a module agent:** the task packet *is* the approved plan — do not enter plan mode.
Follow `/task-start` → work → `/verify` → `/ship-pr`. When the packet is unclear or wrong, use
`/conflict-report` instead of guessing.

**Everyone:**

- **Correct bad requests, don't silently comply.** If a request conflicts with the architecture below,
  say so plainly and propose the better approach *before* implementing.
- **Verify light, don't loop.** Run the tests you touched plus your module's Verify commands once, report real output.
- **Durable knowledge goes in files** (`kb/`, PR text) — chat is lost at compaction.
  `kb/state/project-state.md` is the tracked state (orchestrator-edited).

## Current state
@kb/state/project-state.md

## Architecture (decided 2026-12-09, see `kb/decisions.md`)

Native **Android, Kotlin + Jetpack Compose**, single Gradle module `app/`, package `com.bgtube`.

| Package | Owner | What |
|---|---|---|
| `player/` | player | link parsing, NewPipeExtractor stream resolution, Media3 ExoPlayer inside a `MediaSessionService` (foreground, notification controls, audio focus), Video/Audio mode |
| `ui/` | player | Compose screens: paste link, player, mode toggle, settings/permissions entry |
| `overlay/` | overlay | `NotificationListenerService` reading YouTube's `MediaSession`, floating bubble (`TYPE_APPLICATION_OVERLAY`), hand-off of the detected video to `player/` |
| root (`App.kt`, `MainActivity.kt`, manifest, gradle) | orchestrator | shared scaffold and the interfaces between modules |

**Why not yt-dlp / a WebView embed:** yt-dlp needs Python on the phone; the official IFrame embed stops
when the app is backgrounded and has no audio-only mode. NewPipeExtractor (pure Java, no API key)
resolves direct stream URLs that ExoPlayer plays natively, which is what makes background + audio mode reliable.

**Honest limits:** YouTube changes its internals often, so the extractor dependency must be kept
updated (`kb/decisions.md`). The floating icon needs two user-granted permissions (draw over other apps,
notification access). Detecting the YouTube app's current video relies on its media notification metadata (title/channel);
the overlay agent resolves that to a video via search when the notification carries no URL.

## Commands

```bash
./gradlew :app:assembleDebug            # build the APK
./gradlew :app:testDebugUnitTest        # JVM unit tests
./gradlew :app:lintDebug                # lint
python3 .claude/team/tests/test_team_engine.py   # team guards (162)
.claude/team/bin/team status            # agents, worktrees, guard blocks
```

Toolchain (JDK 17+/21, Android SDK) is not installed by default on this machine — see `kb/decisions.md`.

## Style

Follow the surrounding code: comments explain *why*, especially for Android platform quirks (foreground service
types, overlay permission, OEM battery killers). Pure logic lives in plain Kotlin classes with JVM tests; Android
framework code stays thin.
