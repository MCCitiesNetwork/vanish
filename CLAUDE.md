# Vanish

Paper plugin that makes staff undetectable to ordinary players. Spec:
`docs/superpowers/specs/2026-11-01-vanish-paper-plugin-design.md`. Plans: `docs/superpowers/plans/`.

Follows `paper-plugin-playbook`.

## Build

- `./gradlew build`: everything, Checkstyle included
- `./gradlew test`: every module's tests
- `./gradlew :platform:paper-plugin:runServer`: Paper 26.3 test server with PacketEvents

Java 25, Paper 26.3, PacketEvents 2.14.0 or later (required, not shaded).

## Modules

| Module | Holds |
|---|---|
| `api` | `VanishApi` and events. Depends on Paper |
| `core` | Rules with no Paper dependency |
| `platform:paper-plugin` | The plugin. Jar: `vanish-paper-<version>.jar` |
