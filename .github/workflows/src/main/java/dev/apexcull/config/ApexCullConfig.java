package dev.apexcull.config;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration model serialized to {@code config/apexcull.json}.
 *
 * <p>Client-side rendering options and server/integrated-server mob optimization
 * options are intentionally kept clearly separated so that multiplayer clients
 * only apply render culling locally and never attempt to mutate server AI state.
 */
public final class ApexCullConfig {

    public enum MobOptimizationMode {
        /** Disable radius-based AI throttling and freezing on the server/integrated server. */
        OFF,
        /** Reduce AI/goal tick frequency for mobs beyond {@link #mobRadiusBlocks}. */
        THROTTLE,
        /** Skip AI, movement, and physics ticks beyond {@link #mobRadiusBlocks} with optional safety checks. */
        FREEZE
    }

    // -------------------------------------------------------------------------
    // Global
    // -------------------------------------------------------------------------

    /** Master switch for all ApexCull optimizations. */
    public boolean enabled = true;

    // -------------------------------------------------------------------------
    // 1. Frustum, Rear-Camera & Occlusion Culling (Client-Only)
    // -------------------------------------------------------------------------

    /** Skip rendering sub-chunks, entities, and block entities outside the active camera frustum. */
    public boolean frustumCullingEnabled = true;

    /** Skip rendering objects behind the camera view cone with a configurable FOV + margin buffer. */
    public boolean rearCullingEnabled = true;

    /** Base field-of-view cone angle (degrees) used for behind-camera culling. */
    public double rearFovDegrees = 90.0;

    /** Extra angular margin (degrees) added to each side of the cone so fast mouse turns never pop. */
    public double rearMarginDegrees = 30.0;

    /** Objects closer than this distance (blocks/meters) are never rear-culled. */
    public double rearSafeDistance = 6.0;

    /** Enable raycast/DDA voxel occlusion culling for entities and block entities behind solid opaque terrain. */
    public boolean occlusionCullingEnabled = true;

    /** Maximum raycast distance (blocks/meters) for solid-terrain visibility checks. */
    public double maxOcclusionDistance = 96.0;

    /**
     * Grace/hysteresis frames: keep rendering an object for this many consecutive occluded frames
     * before actually hiding it. Eliminates popping and flickering near block edges.
     */
    public int occlusionGraceFrames = 4;

    /** Number of frames to reuse a cached occlusion result before re-raycasting. */
    public int occlusionCacheFrames = 3;

    // -------------------------------------------------------------------------
    // 2. Underground & Cavity Culling (Client-Only)
    // -------------------------------------------------------------------------

    /**
     * Detect enclosed underground/cave regions disconnected from the player's air/sky exposure
     * or line-of-sight and skip rendering non-visible entities and block entities inside them.
     */
    public boolean undergroundCullingEnabled = true;

    /** Maximum radius (blocks/meters) scanned by the periodic camera cavity flood-fill. */
    public int cavityMaxRadius = 40;

    /** Minimum ticks between full cavity refreshes when the camera stays in the same chunk section. */
    public int cavityRefreshTicks = 10;

    /**
     * Safe Mode: always render glowing entities, bosses, nametagged mobs, and players even
     * if occlusion or underground cavity culling marks them hidden.
     */
    public boolean safeMode = true;

    /** Never cull beacons, end gateways, or conduits whose visual effects extend beyond their block. */
    public boolean protectBeamBlockEntities = true;

    // -------------------------------------------------------------------------
    // 3. Mob Radius Throttling & Freezing (Server / Integrated Server)
    // -------------------------------------------------------------------------

    /** Enable server/integrated-server mob optimization beyond {@link #mobRadiusBlocks}. */
    public boolean mobOptimizationEnabled = true;

    /**
     * Radius in blocks (in Minecraft, 1 block = 1 meter) measured from the nearest player.
     * Default: 50.0 blocks (50 meters).
     */
    public double mobRadiusBlocks = 50.0;

    /** Whether mobs beyond {@link #mobRadiusBlocks} are throttled, frozen, or left vanilla. */
    public MobOptimizationMode mobMode = MobOptimizationMode.THROTTLE;

    /** In {@link MobOptimizationMode#THROTTLE}, execute mob AI once every N ticks (e.g. 4 = 5 Hz). */
    public int mobThrottleIntervalTicks = 4;

    /**
     * Strictness safety: when frozen, still allow falling/gravity, fire/drowning/void checks,
     * and never freeze mobs below the world's minimum Y or currently falling.
     */
    public boolean preserveFallAndVoidSafety = true;

    /**
     * Optional client-side render-skip beyond {@link #mobRadiusBlocks} (visual only — does NOT
     * modify server AI or cause multiplayer desync).
     */
    public boolean clientRenderSkipBeyondRadius = false;

    /** Never throttle or freeze mobs currently targeting/aggroed on a player. */
    public boolean neverFreezeAggroedMobs = true;

    /** Never throttle or freeze mobs currently attached to a leash/lead. */
    public boolean neverFreezeLeashedMobs = true;

    /** Never throttle or freeze mobs with a custom nametag. */
    public boolean neverFreezeNametaggedMobs = true;

    /** Never throttle or freeze tamed pets or mobs riding/ridden by a player. */
    public boolean neverFreezeTamedOrRiddenMobs = true;

    /**
     * Entity IDs that must NEVER be throttled, frozen, or culled in safe mode (blacklist from optimization).
     * Uses namespaced IDs such as {@code minecraft:ender_dragon}.
     */
    public List<String> entityProtectedIds = new ArrayList<>(List.of(
            "minecraft:ender_dragon",
            "minecraft:wither",
            "minecraft:warden",
            "minecraft:elder_guardian",
            "minecraft:player"
    ));

    /**
     * Optional allowlist (whitelist). When non-empty, ONLY entity IDs in this list are eligible
     * for mob throttling/freezing. Empty means all non-protected mobs are eligible.
     */
    public List<String> mobOptimizationWhitelist = new ArrayList<>();

    // -------------------------------------------------------------------------
    // 4. Diagnostics & Mod Compatibility
    // -------------------------------------------------------------------------

    /** Toggleable in-game debug HUD overlay showing culling and mob-freeze counters. */
    public boolean showDebugHud = false;

    /**
     * Iris compatibility: automatically bypass rear-camera, occlusion, and cavity culling
     * during active Iris shadow passes so shadows behind the camera do not disappear.
     */
    public boolean disableOcclusionDuringIrisShadowPass = true;

    /**
     * Extra conservative Iris option: disable occlusion and cavity culling whenever any
     * Iris shader pack is active (not just during the shadow pass).
     */
    public boolean disableOcclusionWithIrisShaderPack = false;

    /** Clamps numeric ranges and ensures lists are non-null after deserialization or UI edits. */
    public void sanitize() {
        rearFovDegrees = clamp(rearFovDegrees, 40.0, 175.0);
        rearMarginDegrees = clamp(rearMarginDegrees, 0.0, 80.0);
        rearSafeDistance = clamp(rearSafeDistance, 0.0, 32.0);
        maxOcclusionDistance = clamp(maxOcclusionDistance, 8.0, 256.0);
        occlusionGraceFrames = clampInt(occlusionGraceFrames, 0, 30);
        occlusionCacheFrames = clampInt(occlusionCacheFrames, 1, 20);
        cavityMaxRadius = clampInt(cavityMaxRadius, 8, 96);
        cavityRefreshTicks = clampInt(cavityRefreshTicks, 2, 100);
        mobRadiusBlocks = clamp(mobRadiusBlocks, 8.0, 256.0);
        mobThrottleIntervalTicks = clampInt(mobThrottleIntervalTicks, 2, 40);

        if (mobMode == null) {
            mobMode = MobOptimizationMode.THROTTLE;
        }
        if (entityProtectedIds == null) {
            entityProtectedIds = new ArrayList<>();
        }
        if (mobOptimizationWhitelist == null) {
            mobOptimizationWhitelist = new ArrayList<>();
        }
    }

    /** Creates a deep copy for safe staging in config screens. */
    public ApexCullConfig copy() {
        ApexCullConfig c = new ApexCullConfig();
        c.enabled = this.enabled;
        c.frustumCullingEnabled = this.frustumCullingEnabled;
        c.rearCullingEnabled = this.rearCullingEnabled;
        c.rearFovDegrees = this.rearFovDegrees;
        c.rearMarginDegrees = this.rearMarginDegrees;
        c.rearSafeDistance = this.rearSafeDistance;
        c.occlusionCullingEnabled = this.occlusionCullingEnabled;
        c.maxOcclusionDistance = this.maxOcclusionDistance;
        c.occlusionGraceFrames = this.occlusionGraceFrames;
        c.occlusionCacheFrames = this.occlusionCacheFrames;
        c.undergroundCullingEnabled = this.undergroundCullingEnabled;
        c.cavityMaxRadius = this.cavityMaxRadius;
        c.cavityRefreshTicks = this.cavityRefreshTicks;
        c.safeMode = this.safeMode;
        c.protectBeamBlockEntities = this.protectBeamBlockEntities;
        c.mobOptimizationEnabled = this.mobOptimizationEnabled;
        c.mobRadiusBlocks = this.mobRadiusBlocks;
        c.mobMode = this.mobMode;
        c.mobThrottleIntervalTicks = this.mobThrottleIntervalTicks;
        c.preserveFallAndVoidSafety = this.preserveFallAndVoidSafety;
        c.clientRenderSkipBeyondRadius = this.clientRenderSkipBeyondRadius;
        c.neverFreezeAggroedMobs = this.neverFreezeAggroedMobs;
        c.neverFreezeLeashedMobs = this.neverFreezeLeashedMobs;
        c.neverFreezeNametaggedMobs = this.neverFreezeNametaggedMobs;
        c.neverFreezeTamedOrRiddenMobs = this.neverFreezeTamedOrRiddenMobs;
        c.entityProtectedIds = new ArrayList<>(this.entityProtectedIds);
        c.mobOptimizationWhitelist = new ArrayList<>(this.mobOptimizationWhitelist);
        c.showDebugHud = this.showDebugHud;
        c.disableOcclusionDuringIrisShadowPass = this.disableOcclusionDuringIrisShadowPass;
        c.disableOcclusionWithIrisShaderPack = this.disableOcclusionWithIrisShaderPack;
        return c;
    }

    private static double clamp(double value, double min, double max) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
