---
paths:
  - "app/**"
  - "*.gradle.kts"
---

# Android (Kotlin) conventions

- Kotlin + Jetpack Compose, single `app` module, `minSdk 26`, `targetSdk` current stable. Versions live in `gradle/libs.versions.toml` (orchestrator-owned). Look up current AGP/Media3 APIs (context7 or official docs) instead of guessing.
- Build output, `.gradle/`, `.kotlin/`, `local.properties` and keystores are never committed.
- Logic in plain Kotlin classes with JVM unit tests; Android framework code (Activity/Service/Listener) stays thin.
- Foreground services declare the right `foregroundServiceType` (`mediaPlayback`, `specialUse` for the overlay) and post their notification immediately; Android 14+ crashes otherwise.
- Network input is untrusted: parse into typed models, bound sizes and timeouts; never log stream URLs, tokens or notification contents.
- Unit tests never touch the network; the extractor and the clock sit behind interfaces.
