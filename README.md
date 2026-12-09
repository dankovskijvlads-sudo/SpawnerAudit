# SpawnerAudit 1.2

Client-side diagnostic mod for Minecraft Java 1.21.11 + Fabric.

## Controls

- **H**: start a one-second diagnostic and automatically request a client-side chunk-renderer reload (the same reload operation used by vanilla F3+A). Particle/event collection starts before the reload request.
- **B**: request the same chunk-renderer reload manually, as a standalone replacement shortcut for F3+A. Vanilla F3+A remains available.
- Both keys can be changed in **Options → Controls → Key Binds → SpawnerAudit**.

The mod does not synthesize keyboard input. It calls Minecraft's public `WorldRenderer.reload()` method directly. This avoids fragile fake key presses and performs the client-side renderer/chunk rebuild request.

## What is recorded

- Particle events observed by the client within the configured radius.
- Client chunk load/unload callbacks.
- Render-state invalidation callbacks.
- Whether the automatic or manual renderer reload was requested.
- A JSON report saved automatically to `spawneraudit/reports/`.

Particle sources are labelled unknown. Particle counts are not counts of spawners.

## Settings

After launch, edit `config/spawneraudit.properties`:

```properties
radius=48
durationSeconds=1
configVersion=2
```

Radius is clamped to 8–128 blocks. Duration is clamped to 1–20 seconds. Existing 1.1 configs are migrated to a one-second scan while preserving the radius. Restart Minecraft after editing.

## Important limitations

A one-second scan is shorter and may miss effects that appear later; it does not preserve the statistical coverage of a five-second scan. H triggers the reload and starts observation immediately before it, but the renderer rebuild may continue after the one-second observation window. The report describes only what the client actually observed.

This is a client observer, not a hidden-block scanner. It cannot read blocks withheld or replaced by server Anti-Xray. `NO_PARTICLE_EVENTS_OBSERVED` means no particle events were observed during this scan; it does not prove that no spawner exists.

## Build

- Java 21
- Run `./gradlew --no-daemon build` on Linux/macOS or `gradlew.bat build` on Windows.
- The distributable JAR is created in `build/libs/`.
- GitHub Actions builds the project on pushes, pull requests, or manual dispatch.
