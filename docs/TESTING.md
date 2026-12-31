# Development & Testing Guide

## Behavioral Boundaries

- **Client-only**: Fabric `environment=client`, NeoForge `@Mod(dist=CLIENT)`. Singleplayer worlds automatically bypass local fallback (`Minecraft.getInstance().getSingleplayerServer() != null`).
- **Local data scope**: Reads recipes from vanilla `ServerPacksSource` plus installed client mod resources only. World `datapacks/` and resource packs are not read.
- **Config lifecycle**: `config/uselocalrecipes.json` is loaded once at startup and cached (restart required after edits). Missing keys are backfilled atomically; negative `syncDelayTicks` is clamped to `0`; malformed JSON logs a warning and falls back to defaults without overwriting the file.
- **Server-authoritative merge**: Same-ID recipes always prefer the server. When `preferServerTypes=true`, any recipe type sent by the server suppresses all local recipes of that type; when `false`, non-duplicate local recipes of the same type are appended.
- **Optional JEI / EMI compatibility**: JEI is strictly optional (`@Pseudo` Mixins). Client-side `+` transfer activates only when `clientSideTransfer=true` and the server has no JEI transfer support. Other viewers listening to standard recipe sync events (such as EMI via Fabric `ClientRecipeSynchronizedEvent`) receive injected recipes automatically.

## Unit Tests

Run the JVM unit tests for config loading, local data tag application, and recipe merging:

```bash
gradle :common:test
```

## Isolated Test Harness

The repository includes test-only source sets (`testServer` and `testFixture`, never packaged into release jars) under `test-harness/` for testing remote recipe sync behaviors locally.

### 1. Start the Test Server (No JEI / No UseLocalRecipes)

```bash
# Fabric
gradle :fabric:runTestServer -Dulrtest.mode=A

# NeoForge
gradle :neoforge:runTestServer -Dulrtest.mode=A
```

Supported sync modes (configurable via `-Dulrtest.mode`, `-Dulrtest.delay`, `/ulrtest`, or `<loader>/runs/test-server/ulrtest-mode.txt` which reloads on every player join):

| Mode | Server Behavior |
| --- | --- |
| `A` | Blocks recipe sync completely (sends nothing on join) |
| `A_EMPTY` | Sends an empty recipe sync payload |
| `B` | Delays full recipe sync by `delayTicks` (default `120` > `60`) |
| `C` | Sends only 3 `minecraft:crafting` recipes (`oak_planks -> 8x`, `stick`, `crafting_table`) |
| `D` | Standard full sync of all server recipes |

### 2. Start the Test Client (with Fixture Mod)

```bash
# Fabric (includes ulr_test_fixture: custom tag recipe + 2 intentionally broken JSONs)
gradle :fabric:runTestClient

# NeoForge
gradle :neoforge:runTestClient
```

Connect to `localhost:25565`.

## Release Smoke Checklist

1. `gradle build` succeeds (including `:common:test`, `:fabric:build`, `:neoforge:build`).
2. Mode `A`: local fallback injects after `syncDelayTicks`, tags resolve, single chat notice shown, JEI/EMI displays recipes.
3. Mode `B` & `C`: delayed server sync overrides local recipes without duplicating chat notices; same-ID server custom recipe (`oak_planks -> 8x`) wins under both `preferServerTypes` settings.
4. No-JEI server transfer: 3×3 crafting table and 2×2 inventory `+` / Shift+`+` work cleanly, and 3×3 recipes in 2×2 fall back to JEI's error without moving items.
5. Lifecycle & no-JEI client: disconnecting from Mode `A` back to singleplayer resets session state cleanly; launching without JEI produces no `NoClassDefFoundError`.
6. `.github/workflows/release.yml` targets match the current Minecraft version range.
