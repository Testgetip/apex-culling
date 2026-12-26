package dev.apexcull.culling;

import dev.apexcull.config.ApexCullConfig;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * High-speed, zero-allocation 3D DDA voxel occlusion raycaster with hysteresis grace frames.
 *
 * <h3>Design &amp; Edge Cases</h3>
 * <ul>
 *   <li><strong>Liquids &amp; Translucent Blocks:</strong> Uses {@link BlockState#isOpaqueFullCube()}
 *       exclusively instead of collision/outline raycasts so water, lava, glass, stained glass,
 *       ice, leaves, slabs, stairs, fences, and trapdoors NEVER falsely occlude entities or
 *       block entities behind them.</li>
 *   <li><strong>Multi-Point Sampling:</strong> Tests multiple points across the target AABB
 *       (center, top, bottom-center, and horizontal extremes for larger boxes) so partially
 *       peeking mobs/chests stay visible.</li>
 *   <li><strong>Hysteresis / Grace Frames:</strong> A newly occluded target keeps rendering for
 *       {@link ApexCullConfig#occlusionGraceFrames} consecutive occluded evaluations before being
 *       hidden. As soon as any ray succeeds, its occluded counter resets immediately to 0.</li>
 *   <li><strong>Cache TTL:</strong> Results are cached by a packed key (entity ID or block position
 *       hash) for {@link ApexCullConfig#occlusionCacheFrames} frames to minimize raycast overhead.</li>
 * </ul>
 */
public final class OcclusionRaycaster {

    private static final class CacheEntry {
        boolean rayOccluded;
        int consecutiveOccludedFrames;
        int lastCheckedFrame;
        int lastSeenFrame;
        double lastCamX;
        double lastCamY;
        double lastCamZ;
    }

    private static final int MAX_CACHE_SIZE = 4096;
    private static final int PRUNE_INTERVAL_FRAMES = 120;
    private static final double CAMERA_MOVE_INVALIDATE_SQ = 0.25; // 0.5 block move invalidates cached ray

    private final Long2ObjectOpenHashMap<CacheEntry> cache = new Long2ObjectOpenHashMap<>();
    private final BlockPos.Mutable cursor = new BlockPos.Mutable();

    private int frameCounter;

    public void beginFrame() {
        frameCounter++;
        if (frameCounter % PRUNE_INTERVAL_FRAMES == 0 || cache.size() > MAX_CACHE_SIZE) {
            pruneOldEntries();
        }
    }

    public void clear() {
        cache.clear();
    }

    /**
     * Evaluates whether a target entity/block-entity AABB is occluded by solid opaque terrain.
     *
     * @param world     client world to sample blocks from
     * @param cacheKey  unique key (positive for entities, tagged long for block entities)
     * @param camPos    current camera eye position
     * @param box       target axis-aligned bounding box in world coordinates
     * @param cfg       active configuration
     * @return {@code true} only after occlusion is confirmed AND hysteresis grace frames elapsed
     */
    public boolean isOccluded(ClientWorld world, long cacheKey, Vec3d camPos, Box box, ApexCullConfig cfg) {
        if (!cfg.occlusionCullingEnabled || world == null) {
            return false;
        }

        double centerX = (box.minX + box.maxX) * 0.5;
        double centerY = (box.minY + box.maxY) * 0.5;
        double centerZ = (box.minZ + box.maxZ) * 0.5;

        double dx = centerX - camPos.x;
        double dy = centerY - camPos.y;
        double dz = centerZ - camPos.z;
        double distSq = dx * dx + dy * dy + dz * dz;

        // Skip very close targets (prevents self-occlusion inside doorways/walls) and beyond max range
        double maxDist = cfg.maxOcclusionDistance;
        if (distSq < 9.0 || distSq > maxDist * maxDist) {
            return false;
        }

        CacheEntry entry = cache.get(cacheKey);
        if (entry == null) {
            entry = new CacheEntry();
            cache.put(cacheKey, entry);
        }

        double camMoveSq = sq(camPos.x - entry.lastCamX)
                + sq(camPos.y - entry.lastCamY)
                + sq(camPos.z - entry.lastCamZ);

        boolean needsRecheck = entry.lastCheckedFrame == 0
                || (frameCounter - entry.lastCheckedFrame) >= cfg.occlusionCacheFrames
                || camMoveSq > CAMERA_MOVE_INVALIDATE_SQ;

        entry.lastSeenFrame = frameCounter;

        if (needsRecheck) {
            boolean occludedNow = areSamplePointsOccluded(world, camPos.x, camPos.y, camPos.z, box);
            entry.rayOccluded = occludedNow;
            entry.lastCheckedFrame = frameCounter;
            entry.lastCamX = camPos.x;
            entry.lastCamY = camPos.y;
            entry.lastCamZ = camPos.z;

            if (occludedNow) {
                entry.consecutiveOccludedFrames++;
            } else {
                entry.consecutiveOccludedFrames = 0;
            }
        } else if (entry.rayOccluded) {
            entry.consecutiveOccludedFrames++;
        }

        // Hysteresis: require grace frames to elapse before hiding
        return entry.rayOccluded && entry.consecutiveOccludedFrames > cfg.occlusionGraceFrames;
    }

    /**
     * Checks whether all representative points on the target bounding box are blocked
     * by opaque full-cube terrain.
     */
    private boolean areSamplePointsOccluded(ClientWorld world, double sx, double sy, double sz, Box box) {
        double cx = (box.minX + box.maxX) * 0.5;
        double cy = (box.minY + box.maxY) * 0.5;
        double cz = (box.minZ + box.maxZ) * 0.5;

        // 1. Center point (fastest common exit when visible)
        if (!isRayBlocked(world, sx, sy, sz, cx, cy, cz)) {
            return false;
        }
        // 2. Top-center (e.g., head peeking over a wall or fence)
        if (!isRayBlocked(world, sx, sy, sz, cx, box.maxY - 0.05, cz)) {
            return false;
        }
        // 3. Near bottom (e.g., feet visible under an overhang)
        if (!isRayBlocked(world, sx, sy, sz, cx, box.minY + 0.08, cz)) {
            return false;
        }
        // 4. Diagonal horizontal shoulders for wide entities / double chests
        double width = Math.max(box.maxX - box.minX, box.maxZ - box.minZ);
        if (width > 0.65) {
            if (!isRayBlocked(world, sx, sy, sz, box.minX + 0.05, cy, box.minZ + 0.05)) {
                return false;
            }
            if (!isRayBlocked(world, sx, sy, sz, box.maxX - 0.05, cy, box.maxZ - 0.05)) {
                return false;
            }
            if (!isRayBlocked(world, sx, sy, sz, box.minX + 0.05, cy, box.maxZ - 0.05)) {
                return false;
            }
            if (!isRayBlocked(world, sx, sy, sz, box.maxX - 0.05, cy, box.minZ + 0.05)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 3D Amanatides &amp; Woo fast voxel traversal (DDA) from {@code (sx, sy, sz)} to {@code (ex, ey, ez)}.
     * Zero allocations; returns {@code true} on the first strictly intermediate opaque full cube.
     */
    private boolean isRayBlocked(
            ClientWorld world,
            double sx, double sy, double sz,
            double ex, double ey, double ez
    ) {
        int x = MathHelper.floor(sx);
        int y = MathHelper.floor(sy);
        int z = MathHelper.floor(sz);

        final int endX = MathHelper.floor(ex);
        final int endY = MathHelper.floor(ey);
        final int endZ = MathHelper.floor(ez);

        if (x == endX && y == endY && z == endZ) {
            return false;
        }

        double dirX = ex - sx;
        double dirY = ey - sy;
        double dirZ = ez - sz;

        int stepX = dirX > 0 ? 1 : (dirX < 0 ? -1 : 0);
        int stepY = dirY > 0 ? 1 : (dirY < 0 ? -1 : 0);
        int stepZ = dirZ > 0 ? 1 : (dirZ < 0 ? -1 : 0);

        double tDeltaX = stepX != 0 ? Math.abs(1.0 / dirX) : Double.MAX_VALUE;
        double tDeltaY = stepY != 0 ? Math.abs(1.0 / dirY) : Double.MAX_VALUE;
        double tDeltaZ = stepZ != 0 ? Math.abs(1.0 / dirZ) : Double.MAX_VALUE;

        double tMaxX = stepX > 0 ? (x + 1.0 - sx) * tDeltaX : (stepX < 0 ? (sx - x) * tDeltaX : Double.MAX_VALUE);
        double tMaxY = stepY > 0 ? (y + 1.0 - sy) * tDeltaY : (stepY < 0 ? (sy - y) * tDeltaY : Double.MAX_VALUE);
        double tMaxZ = stepZ > 0 ? (z + 1.0 - sz) * tDeltaZ : (stepZ < 0 ? (sz - z) * tDeltaZ : Double.MAX_VALUE);

        int maxSteps = Math.abs(endX - x) + Math.abs(endY - y) + Math.abs(endZ - z) + 2;

        for (int i = 0; i < maxSteps; i++) {
            if (tMaxX < tMaxY) {
                if (tMaxX < tMaxZ) {
                    x += stepX;
                    tMaxX += tDeltaX;
                } else {
                    z += stepZ;
                    tMaxZ += tDeltaZ;
                }
            } else {
                if (tMaxY < tMaxZ) {
                    y += stepY;
                    tMaxY += tDeltaY;
                } else {
                    z += stepZ;
                    tMaxZ += tDeltaZ;
                }
            }

            // Never let the target's own block occlude itself
            if (x == endX && y == endY && z == endZ) {
                return false;
            }

            cursor.set(x, y, z);
            // If chunk is not loaded, fail open (assume visible rather than popping)
            if (!world.isChunkLoaded(x >> 4, z >> 4)) {
                return false;
            }

            BlockState state = world.getBlockState(cursor);
            // Only opaque full cubes block sight!
            // Liquids (water/lava), glass, ice, leaves, fences, slabs, stairs are ignored.
            // Note: BlockState.isOpaqueFullCube() became 0-arg in MC 1.21.2+.
            if (!state.isAir() && state.isOpaqueFullCube()) {
                return true;
            }
        }
        return false;
    }

    private void pruneOldEntries() {
        int cutoff = frameCounter - 240;
        cache.long2ObjectEntrySet().removeIf(e -> e.getValue().lastSeenFrame < cutoff);
    }

    private static double sq(double v) {
        return v * v;
    }
}
