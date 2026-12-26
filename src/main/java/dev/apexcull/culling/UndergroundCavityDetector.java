package dev.apexcull.culling;

import dev.apexcull.config.ApexCullConfig;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.world.LightType;

/**
 * Detects enclosed underground/cave regions disconnected from the player's current
 * air/sky exposure via a periodic, budget-limited 3D BFS flood-fill.
 *
 * <h3>How It Works</h3>
 * <ol>
 *   <li>Classifies whether the camera itself is exposed to sky light ({@link LightType#SKY} &gt; 0)
 *       or directly sky-visible.</li>
 *   <li>Runs a bounded flood-fill in chunk-section-compatible 2-block-stepped or 1-block-stepped
 *       open space (here: fast 2×2×2 coarse voxel grid cells inside {@link ApexCullConfig#cavityMaxRadius})
 *       recording every {@link ChunkSectionPos} reachable from the camera without passing through
 *       solid opaque full cubes.</li>
 *   <li>When querying a target entity or block entity:
 *     <ul>
 *       <li>If its section is in {@code reachableSections}, it is NEVER cavity-culled.</li>
 *       <li>If both camera AND target are sky-exposed, it is NEVER cavity-culled.</li>
 *       <li>If the camera is on the surface and the target is deep underground with zero sky light
 *           in a sealed section (not reachable from the camera), it IS marked cavity-culled.</li>
 *       <li>If the camera is underground inside a cave, sealed pockets/caves in non-reachable
 *           sections with zero sky light are culled.</li>
 *     </ul>
 *   </li>
 * </ol>
 *
 * <p>Coarse 2-block cells keep worst-case scan time sub-millisecond even at radius 40 blocks,
 * and scans only refresh on a timer or when the camera crosses into a new chunk section.
 */
public final class UndergroundCavityDetector {

    private static final int MAX_VISITED_CELLS = 4096;
    private static final int[][] CARDINAL_OFFSETS = {
            {1, 0, 0}, {-1, 0, 0},
            {0, 1, 0}, {0, -1, 0},
            {0, 0, 1}, {0, 0, -1}
    };

    private final LongOpenHashSet reachableSections = new LongOpenHashSet();
    private final LongOpenHashSet visitedCells = new LongOpenHashSet();
    private final LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
    private final BlockPos.Mutable mutablePos = new BlockPos.Mutable();

    private long lastCameraSection = Long.MIN_VALUE;
    private int ticksSinceLastScan = Integer.MAX_VALUE;
    private boolean cameraUnderground;
    private boolean hasValidScan;

    public void invalidate() {
        hasValidScan = false;
        ticksSinceLastScan = Integer.MAX_VALUE;
        lastCameraSection = Long.MIN_VALUE;
        reachableSections.clear();
    }

    public void onClientTick(ClientWorld world, BlockPos cameraBlockPos, ApexCullConfig cfg) {
        if (!cfg.enabled || !cfg.undergroundCullingEnabled || world == null || cameraBlockPos == null) {
            hasValidScan = false;
            cameraUnderground = false;
            return;
        }

        long camSection = ChunkSectionPos.asLong(
                cameraBlockPos.getX() >> 4,
                cameraBlockPos.getY() >> 4,
                cameraBlockPos.getZ() >> 4
        );

        ticksSinceLastScan++;
        if (hasValidScan && camSection == lastCameraSection && ticksSinceLastScan < cfg.cavityRefreshTicks) {
            return;
        }

        runFloodFill(world, cameraBlockPos, cfg.cavityMaxRadius);
        lastCameraSection = camSection;
        ticksSinceLastScan = 0;
        hasValidScan = true;
    }

    /**
     * Returns {@code true} if {@code targetPos} lies in an enclosed underground cavity
     * disconnected from the player's open air/sky exposure.
     */
    public boolean isHiddenInCavity(ClientWorld world, BlockPos cameraPos, BlockPos targetPos, ApexCullConfig cfg) {
        if (!hasValidScan || !cfg.undergroundCullingEnabled || world == null) {
            return false;
        }

        // Always keep objects within a tight personal radius (16 blocks) so thin cave walls never hide nearby mobs
        double distSq = targetPos.getSquaredDistance(cameraPos);
        if (distSq <= 256.0) {
            return false;
        }

        long targetSection = ChunkSectionPos.asLong(
                targetPos.getX() >> 4,
                targetPos.getY() >> 4,
                targetPos.getZ() >> 4
        );

        // If our flood-fill reached this section, it shares an open air/translucent passage with the player
        if (reachableSections.contains(targetSection)) {
            return false;
        }

        // Fail open if chunk isn't loaded
        if (!world.isChunkLoaded(targetPos.getX() >> 4, targetPos.getZ() >> 4)) {
            return false;
        }

        int targetSkyLight = world.getLightLevel(LightType.SKY, targetPos);
        boolean targetSkyExposed = targetSkyLight > 0 || world.isSkyVisible(targetPos);

        // Never cavity-cull surface targets visible to the sky while the player is also above ground
        if (!cameraUnderground && targetSkyExposed) {
            return false;
        }

        // Target has zero sky light (enclosed cave / deep underground) AND is in an unreachable section
        if (!targetSkyExposed) {
            return true;
        }

        // Player is deep underground with zero sky light; cull sky-only distant pockets not linked by air
        return cameraUnderground && targetPos.getY() > cameraPos.getY() + 20;
    }

    public boolean isCameraUnderground() {
        return cameraUnderground;
    }

    private void runFloodFill(ClientWorld world, BlockPos origin, int maxRadius) {
        reachableSections.clear();
        visitedCells.clear();
        queue.clear();

        int camSky = world.getLightLevel(LightType.SKY, origin);
        cameraUnderground = (camSky == 0 && !world.isSkyVisible(origin));

        // Always mark camera's own section and immediate 3x3x3 neighborhood? No — only camera section
        // plus any section truly reachable through open/translucent blocks (avoids leaking through solid floors).
        int ox = origin.getX() >> 1;
        int oy = origin.getY() >> 1;
        int oz = origin.getZ() >> 1;
        int maxCellRadius = Math.max(4, maxRadius >> 1);
        int maxCellRadiusSq = maxCellRadius * maxCellRadius;

        long startKey = BlockPos.asLong(ox, oy, oz);
        visitedCells.add(startKey);
        queue.enqueue(startKey);
        markSectionReachable(origin.getX(), origin.getY(), origin.getZ());

        int visitedCount = 0;
        while (!queue.isEmpty() && visitedCount < MAX_VISITED_CELLS) {
            long cellKey = queue.dequeueLong();
            visitedCount++;

            int cx = BlockPos.unpackLongX(cellKey);
            int cy = BlockPos.unpackLongY(cellKey);
            int cz = BlockPos.unpackLongZ(cellKey);

            for (int[] off : CARDINAL_OFFSETS) {
                int nx = cx + off[0];
                int ny = cy + off[1];
                int nz = cz + off[2];

                int dx = nx - ox;
                int dy = ny - oy;
                int dz = nz - oz;
                if (dx * dx + dy * dy + dz * dz > maxCellRadiusSq) {
                    continue;
                }

                long nextKey = BlockPos.asLong(nx, ny, nz);
                if (!visitedCells.add(nextKey)) {
                    continue;
                }

                int wx = nx << 1;
                int wy = ny << 1;
                int wz = nz << 1;

                if (!world.isChunkLoaded(wx >> 4, wz >> 4)) {
                    continue;
                }
                if (wy < world.getBottomY() || wy >= world.getTopYInclusive()) {
                    continue;
                }

                if (isCellPassable(world, wx, wy, wz)) {
                    markSectionReachable(wx, wy, wz);
                    queue.enqueue(nextKey);
                }
            }
        }
    }

    /**
     * A 2×2×2 coarse cell is passable if at least one block in its sampled corners is NOT an
     * opaque full cube (so narrow 1-block corridors, doors, water tunnels, and glass walls stay open).
     */
    private boolean isCellPassable(ClientWorld world, int wx, int wy, int wz) {
        for (int dy = 0; dy <= 1; dy++) {
            for (int dx = 0; dx <= 1; dx++) {
                for (int dz = 0; dz <= 1; dz++) {
                    mutablePos.set(wx + dx, wy + dy, wz + dz);
                    BlockState state = world.getBlockState(mutablePos);
                    if (state.isAir() || !state.isOpaqueFullCube()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void markSectionReachable(int wx, int wy, int wz) {
        reachableSections.add(ChunkSectionPos.asLong(wx >> 4, wy >> 4, wz >> 4));
    }
}
