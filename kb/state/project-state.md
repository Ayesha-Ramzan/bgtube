---
type: state
owner: orchestrator
updated: 2026-12-09
---
# Project state
- Repo created, Jarvis team workflow adapted (agents: player, overlay). Guard tests 162/162.
- M0 done (2026-12-09): toolchain in `~/.local/opt` (no sudo), Compose scaffold, `PlayerLauncher` and `StreamExtractor` interfaces. `assembleDebug`, `testDebugUnitTest` (no sources yet) and `lintDebug` green.
- In flight: M1 player (#2) and M4 overlay (#3), assigned 2026-12-09. Both will need dependency/manifest landings from the orchestrator (Media3, NewPipeExtractor, listener service, overlay permission).
- Next: land those on request, review PRs, then M2/M3 (player) and M5 (overlay).
