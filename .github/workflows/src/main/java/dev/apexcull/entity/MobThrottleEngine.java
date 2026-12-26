package dev.apexcull.entity;

import dev.apexcull.config.ApexCullConfig;
import dev.apexcull.config.ConfigManager;
import dev.apexcull.culling.CullingDiagnostics;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;

import java.util.List;

/**
 * Server / integrated-server mob radius optimization engine.
 *
 * <p>Strictly runs on {@link ServerWorld} instances so singleplayer integrated servers work
 * cleanly, dedicated servers can install ApexCull standalone, and multiplayer clients never
 * cause desyncs by trying to suppress entity ticks locally.
 *
 * <p>Distance unit note: in Minecraft, <strong>1 block = 1 meter</strong>. The default radius
 * is {@code 50.0} blocks (50 meters).
 */
public final class MobThrottleEngine {

    private MobThrottleEngine() {
    }

    /**
     * Checks whether a mob's full server tick ({@code ServerWorld.tickEntity}) should be
     * skipped in {@link ApexCullConfig.MobOptimizationMode#FREEZE} mode.
     *
     * @return {@code true} to skip the entity's AI, movement, and physics tick this server tick.
     */
    public static boolean shouldFreezeFullTick(ServerWorld world, Entity entity) {
        ApexCullConfig cfg = ConfigManager.get();
        if (!cfg.enabled || !cfg.mobOptimizationEnabled) {
            return false;
        }
        if (cfg.mobMode != ApexCullConfig.MobOptimizationMode.FREEZE) {
            return false;
        }
        if (!(entity instanceof MobEntity mob)) {
            return false;
        }
        if (MobProtection.isTickProtected(mob, cfg)) {
            return false;
        }
        if (isWithinPlayerRadius(world, mob, cfg.mobRadiusBlocks)) {
            return false;
        }

        // Fall/void/hazard safety: keep ticking mobs that are airborne, falling, near void, or taking damage
        if (cfg.preserveFallAndVoidSafety && needsSafetyTick(world, mob)) {
            return false;
        }

        CullingDiagnostics.recordMobFrozen();
        return true;
    }

    /**
     * Checks whether a mob's AI goal/brain tick ({@code MobEntity.mobTick(ServerWorld)}) should
     * be skipped this tick in {@link ApexCullConfig.MobOptimizationMode#THROTTLE} mode.
     *
     * <p>Staggers ticks using {@code (world.getTime() + mob.getId()) % interval != 0} so mob AI
     * load spreads evenly across ticks instead of spiking together every Nth tick!
     *
     * @return {@code true} to skip AI tick this frame while leaving gravity/physics/collisions intact.
     */
    public static boolean shouldThrottleAiTick(ServerWorld world, MobEntity mob) {
        ApexCullConfig cfg = ConfigManager.get();
        if (!cfg.enabled || !cfg.mobOptimizationEnabled) {
            return false;
        }
        if (cfg.mobMode != ApexCullConfig.MobOptimizationMode.THROTTLE) {
            return false;
        }
        if (MobProtection.isTickProtected(mob, cfg)) {
            return false;
        }
        if (isWithinPlayerRadius(world, mob, cfg.mobRadiusBlocks)) {
            return false;
        }

        int interval = Math.max(2, cfg.mobThrottleIntervalTicks);
        long phase = world.getTime() + (mob.getId() & 0x7FFF);
        if (phase % interval != 0) {
            CullingDiagnostics.recordMobThrottled();
            return true;
        }
        return false;
    }

    /**
     * Returns {@code true} when ANY non-spectating player in the same dimension is within
     * {@code radiusBlocks} (meters) of {@code entity}.
     */
    private static boolean isWithinPlayerRadius(ServerWorld world, Entity entity, double radiusBlocks) {
        List<ServerPlayerEntity> players = world.getPlayers();
        if (players.isEmpty()) {
            // No players in dimension -> safe to optimize all non-protected mobs
            return false;
        }
        double radiusSq = radiusBlocks * radiusBlocks;
        for (int i = 0, n = players.size(); i < n; i++) {
            ServerPlayerEntity player = players.get(i);
            if (player.isSpectator()) {
                continue;
            }
            if (player.squaredDistanceTo(entity) <= radiusSq) {
                return true;
            }
        }
        return false;
    }

    /**
     * Safety checks preserved even in FREEZE mode when {@link ApexCullConfig#preserveFallAndVoidSafety}
     * is enabled. Ensures mobs don't hang mid-air indefinitely or dodge void/fire/lava ticks.
     */
    private static boolean needsSafetyTick(ServerWorld world, MobEntity mob) {
        if (!mob.isOnGround() && !mob.hasNoGravity()) {
            return true;
        }
        if (mob.fallDistance > 0.0f) {
            return true;
        }
        if (mob.getY() < world.getBottomY() + 4) {
            return true;
        }
        if (mob.isOnFire() || mob.isInLava() || mob.hurtTime > 0) {
            return true;
        }
        return false;
    }
}
