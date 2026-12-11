# Local AI Scanner — Fabric 1.21.1

A client-only utility mod for single-player and local educational testing.

## Included functionality
- Right Shift opens/closes the in-game Local AI panel.
- Local smart-query commands: `find chest`, `find furnace`, `find bed`, `find base`, `find storage`, and `find work`.
- Incremental scan with a hard cap of 256 loaded block positions inspected per client tick.
- Heuristic activity scores from beds, storage blocks, crafting/workstation blocks, and nearby clusters of those indicators.
- Red world-space outline boxes for detected indicators and current query matches.
- No external AI, MCP, network scanning, packet manipulation, server bypass, or anti-cheat interaction.

The "AI" label describes a local query interface and deterministic heuristic search engine, not a generative LLM. A flagged location is only a heuristic indicator; ordinary builds may contain the same blocks.

## Build locally
Requires Java 21 and internet access for the first dependency download.

- Windows: run `gradlew.bat build`
- Linux/macOS: run `./gradlew build`

The JAR is written to `build/libs/`.

The included Gradle launcher scripts bootstrap the pinned Gradle 8.10.2 distribution on first use. The official Gradle wrapper JAR is not embedded; the launcher scripts perform the distribution bootstrap directly.

## GitHub Actions
Create a GitHub repository, upload the contents of this folder to its root, and push to `main` (or `master`). The workflow automatically compiles the mod and publishes a downloadable artifact named `local-ai-scanner-minecraft-1.21.1`.

To download: repository → Actions → latest successful **Build Local AI Scanner** run → Artifacts → `local-ai-scanner-minecraft-1.21.1`.

## Install
Use Minecraft 1.21.1 with Fabric Loader and Fabric API installed. Copy the built mod JAR into the instance's `mods` folder.
