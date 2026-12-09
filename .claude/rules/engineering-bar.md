# Engineering Bar (all modules)

- A task is done only when its acceptance criteria pass with automated tests. Compiling is not evidence.
- New behavior → new tests. Bug fix → regression test first. Never delete or weaken a test to get green.
- Report device-only behavior honestly: what ran on an emulator/phone and what was only reasoned about. Never claim "works" for something unrun.
- Prefer the smallest correct change. No speculative abstractions, no unrelated refactors in a task PR.
- Comments explain *why*, especially an Android/OEM quirk; name the failure it prevents.
- New third-party dependency → justify it in the PR (maintenance, license, size, alternatives); the orchestrator lands the version in `libs.versions.toml`.
- Library/API usage: when unsure of a current API, look it up (context7 MCP or official docs) instead of guessing.
- Verify light, don't loop: run the tests you touched plus your module's Verify commands once, then report.
- Privacy: no secrets in code; never log URLs of streams or other apps' notification contents.
