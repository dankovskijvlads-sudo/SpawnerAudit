# SpawnerAudit 1.3

Client-side visible-particle marker for Minecraft Java 1.21.11 + Fabric.

## Controls

- **H**: observe particle events received by the client for one second.
- If particle events are observed, the mod prints **«Найдено: видимые частицы»** and places up to 24 bright client-side markers at distinct observed particle positions.
- If none are observed, it prints **«Не найдено: видимые частицы»**.

The key can be changed in **Options → Controls → Key Binds → SpawnerAudit**.

## Important limitation

This is a visible-particle indicator, not a spawner detector. The client particle API does not identify which block or entity produced a particle. A positive result does not prove a spawner is nearby, and a negative result does not prove that no spawner exists. The mod does not inspect or infer blocks hidden by server Anti-Xray.

## Build

- Java 21
- Run `./gradlew --no-daemon build` on Linux/macOS or `gradlew.bat build` on Windows.
- The distributable JAR is created in `build/libs/`.
- GitHub Actions builds the project on pushes, pull requests, or manual dispatch.
