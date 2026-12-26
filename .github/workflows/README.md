# ApexCull (Minecraft 1.21.11 · Fabric · Yarn · Java 21)

**ApexCull** is a modular rendering and entity optimization mod for Minecraft Java Edition **1.21.11** built with Fabric, Yarn mappings, and Java 21.

---

## Features

1. **Frustum, Rear-Camera & Occlusion Culling (Client-Only)**
   - Skips rendering entities (`EntityRenderManager.shouldRender`), block entities (`BlockEntityRenderManager.getRenderState`), and sub-chunks (`WorldRenderer.renderBlockLayers`) outside the camera frustum.
   - **Rear/Behind-Camera Culling**: Evaluates the AABB's most forward-aligned corner against a configurable FOV + angular turn-margin buffer (plus a near-camera safety bubble) to prevent popping during fast mouse turns.
   - **3D DDA Occlusion Raycasting**: Zero-allocation Amanatides & Woo voxel traversal checking *only* `BlockState#isOpaqueFullCube()` — liquids (water/lava), glass, ice, leaves, slabs, stairs, and fences never falsely occlude targets behind them.
   - **Hysteresis / Grace Frames**: Keeps entities and block entities visible for a configurable number of consecutive occluded frames before hiding them to eliminate edge flickering.

2. **Underground & Cavity Culling (Client-Only)**
   - Periodic, budget-limited 3D BFS flood-fill over a coarse 2×2×2 passability grid combined with sky-light/sky-visibility checks (`LightType.SKY`, `isSkyVisible`).
   - Skips non-visible entities and block entities inside sealed underground pockets disconnected from the player's air/sky exposure.
   - **Safe Mode**: Always renders glowing entities, bosses (Ender Dragon, Wither, Warden, Elder Guardian), nametagged mobs, and players. Beacons, End Gateways, and Conduits are protected separately so beams never disappear.

3. **Configurable Mob Radius Throttling & Freezing (Default: 50.0 blocks / meters)**
   - In Minecraft, **1 block = 1 meter**. Beyond `mobRadiusBlocks` (default `50.0`), mobs can be:
     - `THROTTLE`: Staggered AI/goal tick reduction via `MobEntity.mobTick(ServerWorld)` while keeping gravity, physics, and sync intact.
     - `FREEZE`: Skips full entity ticks via `ServerWorld.tickEntity(Entity)` with optional `preserveFallAndVoidSafety` (keeps airborne, falling, near-void, burning, lava, and hurt mobs ticking).
   - **Clean Client/Server Separation**: Tick optimization runs exclusively on `ServerWorld` (integrated singleplayer server or dedicated server). Multiplayer clients never mutate server AI state. Optional `clientRenderSkipBeyondRadius` is visual-only.
   - **Protections**: Never freezes Ender Dragon, Wither, Warden, Elder Guardian, players, leashed mobs (`Leashable`), aggroed mobs targeting a player, nametagged mobs, or tamed/ridden mobs. Supports both `entityProtectedIds` (blacklist) and `mobOptimizationWhitelist` (empty = all non-protected mobs).

4. **Config, Hot-Reload, UI & Diagnostics**
   - Atomic JSON config at `config/apexcull.json` (backs up unreadable JSON to `apexcull.json.bak` instead of silently overwriting).
   - Optional **ModMenu** + **Cloth Config** integration (declared as `modCompileOnly` / `suggests`, completely optional). When Cloth Config is absent, ApexCull uses its built-in 4-tab vanilla widget screen (`ApexCullConfigScreen`).
   - Commands:
     - Server/Integrated (OP/Gamemaster permission via 1.21.11 `CommandManager.requirePermissionLevel`):
       - `/apexcull reload`
       - `/apexcull status`
       - `/apexcull toggle`
     - Client-only (safe on vanilla multiplayer servers):
       - `/apexcullc reload`
       - `/apexcullc hud`
       - `/apexcullc status`
       - `/apexcullc config`
   - Keybinds (Controls → **ApexCull**):
     - `H` — Toggle Debug HUD Overlay (registered via `HudElementRegistry`, F1/F3 aware)
     - `O` — Open Config Screen
     - Unbound — Toggle Master Switch
   - **Iris Shaders Compatibility**: Zero-dependency reflective hook against `net.irisshaders.iris.api.v0.IrisApi`. Automatically bypasses rear-camera, occlusion, and cavity culling during active Iris shadow passes (configurable).

---

## Project Layout

```text
ApexCull/
├── build.gradle
├── gradle.properties
├── settings.gradle
├── gradle/wrapper/gradle-wrapper.properties
├── LICENSE
└── src/main/
    ├── java/dev/apexcull/
    │   ├── ApexCullMod.java
    │   ├── ApexCullClient.java
    │   ├── config/{ApexCullConfig,ConfigManager}.java
    │   ├── command/{ApexCullCommands,ApexCullClientCommands}.java
    │   ├── compat/{IrisCompat,ModMenuIntegration,ClothConfigFactory}.java
    │   ├── culling/{CullingDiagnostics,CullingEngine,RearCameraCuller,OcclusionRaycaster,UndergroundCavityDetector}.java
    │   ├── entity/{MobProtection,MobThrottleEngine}.java
    │   ├── hud/DebugHudOverlay.java
    │   ├── screen/ApexCullConfigScreen.java
    │   └── mixin/
    │       ├── client/{ChunkBuilderBuiltChunkAccessor,WorldRendererMixin,EntityRenderManagerMixin,BlockEntityRenderManagerMixin}.java
    │       └── server/{MobEntityMixin,ServerWorldMixin}.java
    └── resources/
        ├── fabric.mod.json
        ├── apexcull.mixins.json
        └── assets/apexcull/{icon.png,lang/en_us.json}
```

---

## Build on GitHub (No Gradle Needed)

This project includes [`.github/workflows/build.yml`](.github/workflows/build.yml) so GitHub can compile the `.jar` automatically in the cloud:

1. Push/upload the `ApexCull` folder to a GitHub repository.
2. Open the **Actions** tab on your GitHub repo.
3. Click the latest **Build ApexCull** run (or click **Run workflow** to trigger one manually).
4. Under **Artifacts**, download **`ApexCull-1.21.11-Fabric-JAR`**, unzip it, and drop `apexcull-1.0.0+mc1.21.11.jar` into `.minecraft/mods/` alongside **Fabric API** for **1.21.11**.

*(Tip: Push a git tag like `v1.0.0` to automatically attach the `.jar` to a GitHub Release.)*

---

## Build Instructions (Local)

### Prerequisites
- **Java 21 JDK** (`java -version` should report 21.x)
- **Internet access** (to download Fabric Loom 1.14, Minecraft 1.21.11, Yarn mappings, and Fabric API from Maven)
- **Gradle 9.2+** (required by Fabric Loom 1.14; configured in `gradle/wrapper/gradle-wrapper.properties`)

### 1. Generate the Gradle Wrapper (first time only)
If `gradlew` / `gradle/wrapper/gradle-wrapper.jar` is not yet present in your copy of the project, run with Gradle 9.2+ installed locally (or copy the wrapper files from the official Fabric 1.21.11 template mod):

```bash
cd ApexCull
gradle wrapper --gradle-version 9.2.0
```

### 2. Build the Mod JAR
```bash
./gradlew build
```

The remapped, distributable mod JAR will be written to:
```text
build/libs/apexcull-1.0.0+mc1.21.11.jar
```

Drop it into `.minecraft/mods/` alongside **Fabric API** for Minecraft **1.21.11** (and optionally ModMenu / Cloth Config / Iris).

---

## Testing Guide

### Local Dev Runs
```bash
# Launch Minecraft 1.21.11 client with ApexCull loaded
./gradlew runClient

# Launch dedicated server with ApexCull loaded (verifies no client-class leaks)
./gradlew runServer
```

### Verification Checklist
1. **Debug HUD (`H` key)**: Confirm counters display live values for culled entities (`frus`, `rear`, `occ`, `cav`, `rad`), culled/occluded block entities, culled sub-chunks, and server frozen/throttled mobs. Confirm it hides under `F1` and `F3`.
2. **Rear-Camera Culling**: Spin the camera rapidly around a village or chest hall; increase `rearMarginDegrees` if anything pops on the screen edge.
3. **Occlusion & Translucent Blocks**: Stand behind a thick stone wall — entities/chests behind it should hide after `occlusionGraceFrames` (default `4`). Stand behind glass, water, lava, or fences — entities behind them must stay visible.
4. **Underground Cavity Culling**: On the surface above a sealed cave, confirm `Cave=OPEN` and underground mobs/spawners are culled. Dig through the cave ceiling — `WorldRendererMixin.apexcull$onUpdateBlock` invalidates the cavity scan and exposed mobs reappear.
5. **Safe Mode**: Give a mob `/effect give @e[type=zombie,limit=1] glowing 60` or name it with a nametag behind a wall — it must remain visible while `safeMode` is enabled.
6. **Mob Radius (50 blocks / meters)**: Spawn mobs > 55 blocks away and check `/apexcull status`. Switch `mobMode` between `THROTTLE` and `FREEZE`, run `/apexcull reload`, and confirm protected mobs (Warden, Wither, Ender Dragon, leashed sheep, aggroed zombies) keep ticking.
7. **Config UI & Fallbacks**:
   - Without ModMenu/Cloth Config: press `O` or run `/apexcullc config` → built-in 4-tab vanilla screen opens and saves `config/apexcull.json`.
   - With ModMenu only: ApexCull's config button opens `ApexCullConfigScreen`.
   - With ModMenu + Cloth Config: ApexCull's config button opens the Cloth Config UI with tooltips and entity ID lists.
8. **Vanilla Multiplayer Safety**: Join a vanilla 1.21.11 server with ApexCull installed only on the client — verify client culling and `/apexcullc` work with zero kicks/desyncs.
9. **Iris Shaders**: Load an Iris shader pack and verify shadows behind the camera remain intact (`Iris shadow-pass bypass: ACTIVE` on debug HUD during shadow pass).

---

## Notes on Mappings & Future Versions
- **Minecraft 1.21.11** is the final obfuscated Minecraft release supported by **Yarn** mappings. Versions `26.1+` are unobfuscated and use Mojang mappings via `net.fabricmc.fabric-loom`.
- Pinned versions in `gradle.properties`:
  - `minecraft_version=1.21.11`
  - `yarn_mappings=1.21.11+build.6`
  - `loader_version=0.18.4`
  - `loom_version=1.14.10`
  - `fabric_api_version=0.141.7+1.21.11`
  - `modmenu_version=17.0.0` (optional `modCompileOnly`)
  - `cloth_config_version=21.11.153` (optional `modCompileOnly`)
