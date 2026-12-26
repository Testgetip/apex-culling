package dev.apexcull.culling;

import dev.apexcull.compat.IrisCompat;
import dev.apexcull.config.ApexCullConfig;
import dev.apexcull.config.ConfigManager;
import dev.apexcull.entity.MobProtection;
import net.minecraft.block.entity.BeaconBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ConduitBlockEntity;
import net.minecraft.block.entity.EndGatewayBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Central client-side culling orchestrator combining:
 * <ol>
 *   <li>Iris shader shadow-pass safety bypass</li>
 *   <li>Frustum culling (entities, block entities, sub-chunks)</li>
 *   <li>Rear/behind-camera dot-product culling with FOV + margin buffer</li>
 *   <li>Underground/cavity exposure culling</li>
 *   <li>DDA solid-opaque voxel occlusion raycasting with hysteresis grace frames</li>
 *   <li>Optional client-side render-skip beyond the configured mob radius (visual only!)</li>
 * </ol>
 */
public final class CullingEngine {

    private static final RearCameraCuller REAR_CULLER = new RearCameraCuller();
    private static final OcclusionRaycaster OCCLUSION_RAYCASTER = new OcclusionRaycaster();
    private static final UndergroundCavityDetector CAVITY_DETECTOR = new UndergroundCavityDetector();

    private static Camera activeCamera;
    private static Frustum activeFrustum;
    private static Vec3d activeCameraPos = Vec3d.ZERO;
    private static BlockPos activeCameraBlockPos = BlockPos.ORIGIN;
    private static boolean bypassOcclusionThisFrame;

    private CullingEngine() {
    }

    /** Called once at the beginning of {@code WorldRenderer.render(...)}. */
    public static void beginFrame(Camera camera, Frustum frustum) {
        ApexCullConfig cfg = ConfigManager.get();
        activeCamera = camera;
        activeFrustum = frustum;

        if (camera != null) {
            activeCameraPos = camera.getCameraPos();
            activeCameraBlockPos = camera.getBlockPos();
        }

        boolean irisShadow = cfg.disableOcclusionDuringIrisShadowPass && IrisCompat.isRenderingShadowPass();
        boolean irisPack = cfg.disableOcclusionWithIrisShaderPack && IrisCompat.isShaderPackInUse();
        bypassOcclusionThisFrame = irisShadow || irisPack;

        REAR_CULLER.update(camera, cfg);
        OCCLUSION_RAYCASTER.beginFrame();
        CullingDiagnostics.beginRenderFrame(CAVITY_DETECTOR.isCameraUnderground(), bypassOcclusionThisFrame);
    }

    /** Refreshes Iris shadow-pass bypass flag for multi-pass shader frames. */
    public static void refreshIrisState() {
        ApexCullConfig cfg = ConfigManager.get();
        boolean irisShadow = cfg.disableOcclusionDuringIrisShadowPass && IrisCompat.isRenderingShadowPass();
        boolean irisPack = cfg.disableOcclusionWithIrisShaderPack && IrisCompat.isShaderPackInUse();
        bypassOcclusionThisFrame = irisShadow || irisPack;
    }

    /** Called every client tick to refresh the periodic underground cavity flood-fill. */
    public static void onClientTick(MinecraftClient client) {
        if (client.world == null || client.gameRenderer == null) {
            CAVITY_DETECTOR.invalidate();
            return;
        }
        Camera cam = client.gameRenderer.getCamera();
        if (cam == null) {
            return;
        }
        CAVITY_DETECTOR.onClientTick(client.world, cam.getBlockPos(), ConfigManager.get());
    }

    /** Invalidates cached occlusion and cavity state (called on config reload / world switch). */
    public static void invalidateCaches() {
        OCCLUSION_RAYCASTER.clear();
        CAVITY_DETECTOR.invalidate();
    }

    /** Invalidates only the cavity scan (e.g. when a chunk finishes rebuilding or block changes). */
    public static void invalidateCavity() {
        CAVITY_DETECTOR.invalidate();
    }

    /**
     * Evaluates whether a world sub-chunk (16×16×16 section) should be skipped during rendering.
     *
     * <p>During Iris shadow passes, returns {@code false} to avoid missing shadows cast by
     * off-camera geometry.
     */
    public static boolean shouldCullSubChunk(Box sectionBox, Frustum frustum) {
        ApexCullConfig cfg = ConfigManager.get();
        if (!cfg.enabled || bypassOcclusionThisFrame) {
            return false;
        }
        if (cfg.frustumCullingEnabled && frustum != null && !frustum.isVisible(sectionBox)) {
            CullingDiagnostics.recordSubChunkCulled();
            return true;
        }
        if (cfg.rearCullingEnabled && REAR_CULLER.shouldCull(sectionBox)) {
            CullingDiagnostics.recordSubChunkCulled();
            return true;
        }
        return false;
    }

    /**
     * Evaluates whether an entity should be skipped on the client render thread.
     *
     * <p>Never mutates entity state or server AI — strictly visual!
     */
    public static boolean shouldCullEntity(Entity entity, Frustum frustum, double camX, double camY, double camZ) {
        ApexCullConfig cfg = ConfigManager.get();
        if (!cfg.enabled) {
            return false;
        }

        CullingDiagnostics.recordEntityEvaluated();

        // Never cull the camera entity itself or players when safe mode is enabled
        MinecraftClient client = MinecraftClient.getInstance();
        if (entity == client.player || entity == client.getCameraEntity()) {
            return false;
        }

        // Safe Mode: always render glowing entities, bosses, nametagged mobs, and players
        if (cfg.safeMode && MobProtection.isRenderProtected(entity, cfg)) {
            return false;
        }

        // Keep rendering during Iris shadow pass so shadows don't vanish
        if (bypassOcclusionThisFrame) {
            return false;
        }

        Box box = entity.getBoundingBox();

        // 1. Optional client-side render-skip beyond configured mob radius (visual only)
        if (cfg.clientRenderSkipBeyondRadius && entity instanceof MobEntity) {
            double maxSq = cfg.mobRadiusBlocks * cfg.mobRadiusBlocks;
            if (entity.squaredDistanceTo(camX, camY, camZ) > maxSq) {
                CullingDiagnostics.recordEntityRadiusSkipped();
                return true;
            }
        }

        // 2. Frustum culling
        if (cfg.frustumCullingEnabled && frustum != null && !frustum.isVisible(box)) {
            CullingDiagnostics.recordEntityFrustumCulled();
            return true;
        }

        // 3. Rear / behind-camera cone culling
        if (cfg.rearCullingEnabled && REAR_CULLER.shouldCull(box)) {
            CullingDiagnostics.recordEntityRearCulled();
            return true;
        }

        ClientWorld world = client.world;
        if (world == null) {
            return false;
        }

        // 4. Underground cavity culling
        if (cfg.undergroundCullingEnabled && CAVITY_DETECTOR.isHiddenInCavity(
                world, activeCameraBlockPos, entity.getBlockPos(), cfg)) {
            CullingDiagnostics.recordEntityCavityCulled();
            return true;
        }

        // 5. DDA solid-terrain occlusion raycast with hysteresis grace frames
        if (cfg.occlusionCullingEnabled) {
            // Tag entity IDs into the lower 32 bits with high bit 0
            long key = ((long) entity.getId()) & 0xFFFFFFFFL;
            if (OCCLUSION_RAYCASTER.isOccluded(world, key, activeCameraPos, box, cfg)) {
                CullingDiagnostics.recordEntityOccluded();
                return true;
            }
        }

        return false;
    }

    /**
     * Evaluates whether a block entity should be skipped on the client render thread.
     */
    public static boolean shouldCullBlockEntity(BlockEntity blockEntity) {
        ApexCullConfig cfg = ConfigManager.get();
        if (!cfg.enabled || bypassOcclusionThisFrame) {
            return false;
        }

        // Protect beacons, end gateways, and conduits whose beams extend outside their 1x1x1 box
        if (cfg.protectBeamBlockEntities && (
                blockEntity instanceof BeaconBlockEntity
                        || blockEntity instanceof EndGatewayBlockEntity
                        || blockEntity instanceof ConduitBlockEntity)) {
            return false;
        }

        BlockPos pos = blockEntity.getPos();
        // Expand block entity box slightly to cover lid swings, banners, and enchanting books
        Box box = new Box(
                pos.getX() - 0.15, pos.getY() - 0.15, pos.getZ() - 0.15,
                pos.getX() + 1.15, pos.getY() + 1.15, pos.getZ() + 1.15
        );

        // 1. Frustum check (using the active world frustum)
        if (cfg.frustumCullingEnabled && activeFrustum != null && !activeFrustum.isVisible(box)) {
            CullingDiagnostics.recordBlockEntityCulled();
            return true;
        }

        // 2. Rear / behind-camera cone culling
        if (cfg.rearCullingEnabled && REAR_CULLER.shouldCull(box)) {
            CullingDiagnostics.recordBlockEntityCulled();
            return true;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        ClientWorld world = client.world;
        if (world == null) {
            return false;
        }

        // 3. Underground cavity culling
        if (cfg.undergroundCullingEnabled && CAVITY_DETECTOR.isHiddenInCavity(
                world, activeCameraBlockPos, pos, cfg)) {
            CullingDiagnostics.recordBlockEntityCulled();
            return true;
        }

        // 4. DDA solid-terrain occlusion raycast with hysteresis grace frames
        if (cfg.occlusionCullingEnabled) {
            // High bit set (or hash with marker) to avoid collisions with entity IDs
            long key = 0x8000_0000_0000_0000L ^ pos.asLong();
            if (OCCLUSION_RAYCASTER.isOccluded(world, key, activeCameraPos, box, cfg)) {
                CullingDiagnostics.recordBlockEntityOccluded();
                return true;
            }
        }

        return false;
    }

    public static Camera getActiveCamera() {
        return activeCamera;
    }

    public static Frustum getActiveFrustum() {
        return activeFrustum;
    }
}
