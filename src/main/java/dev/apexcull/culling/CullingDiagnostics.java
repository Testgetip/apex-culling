package dev.apexcull.culling;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Lightweight, lock-free diagnostic counters for the debug HUD overlay and
 * {@code /apexcull status} commands.
 *
 * <p>Client render counters accumulate during a frame and rotate into the immutable
 * snapshot at frame start; server mob counters accumulate during a server tick and
 * rotate at tick end. This prevents flicker/zeroing between render frames and server ticks.
 */
public final class CullingDiagnostics {

    /** Immutable point-in-time snapshot read by the HUD and chat commands. */
    public record Snapshot(
            int totalEntitiesEvaluated,
            int frustumCulledEntities,
            int rearCulledEntities,
            int occludedEntities,
            int cavityCulledEntities,
            int radiusSkippedEntities,
            int culledBlockEntities,
            int occludedBlockEntities,
            int culledSubChunks,
            int frozenMobs,
            int throttledMobs,
            boolean cameraUnderground,
            boolean irisShadowBypassActive
    ) {
        public int culledEntitiesTotal() {
            return frustumCulledEntities + rearCulledEntities + occludedEntities
                    + cavityCulledEntities + radiusSkippedEntities;
        }
    }

    // Current frame accumulators (client thread)
    private static int curEntitiesEvaluated;
    private static int curFrustumCulledEntities;
    private static int curRearCulledEntities;
    private static int curOccludedEntities;
    private static int curCavityCulledEntities;
    private static int curRadiusSkippedEntities;
    private static int curCulledBlockEntities;
    private static int curOccludedBlockEntities;
    private static int curCulledSubChunks;
    private static boolean curCameraUnderground;
    private static boolean curIrisShadowBypass;

    // Last completed frame snapshot fields (volatile published via record swap)
    private static volatile int lastEntitiesEvaluated;
    private static volatile int lastFrustumCulledEntities;
    private static volatile int lastRearCulledEntities;
    private static volatile int lastOccludedEntities;
    private static volatile int lastCavityCulledEntities;
    private static volatile int lastRadiusSkippedEntities;
    private static volatile int lastCulledBlockEntities;
    private static volatile int lastOccludedBlockEntities;
    private static volatile int lastCulledSubChunks;
    private static volatile boolean lastCameraUnderground;
    private static volatile boolean lastIrisShadowBypass;

    // Server tick accumulators (integrated or dedicated server thread)
    private static final AtomicInteger curFrozenMobs = new AtomicInteger();
    private static final AtomicInteger curThrottledMobs = new AtomicInteger();
    private static volatile int lastFrozenMobs;
    private static volatile int lastThrottledMobs;

    private CullingDiagnostics() {
    }

    /** Called at the beginning of each client world render frame. */
    public static void beginRenderFrame(boolean cameraUnderground, boolean irisBypass) {
        lastEntitiesEvaluated = curEntitiesEvaluated;
        lastFrustumCulledEntities = curFrustumCulledEntities;
        lastRearCulledEntities = curRearCulledEntities;
        lastOccludedEntities = curOccludedEntities;
        lastCavityCulledEntities = curCavityCulledEntities;
        lastRadiusSkippedEntities = curRadiusSkippedEntities;
        lastCulledBlockEntities = curCulledBlockEntities;
        lastOccludedBlockEntities = curOccludedBlockEntities;
        lastCulledSubChunks = curCulledSubChunks;
        lastCameraUnderground = curCameraUnderground;
        lastIrisShadowBypass = curIrisShadowBypass;

        curEntitiesEvaluated = 0;
        curFrustumCulledEntities = 0;
        curRearCulledEntities = 0;
        curOccludedEntities = 0;
        curCavityCulledEntities = 0;
        curRadiusSkippedEntities = 0;
        curCulledBlockEntities = 0;
        curOccludedBlockEntities = 0;
        curCulledSubChunks = 0;
        curCameraUnderground = cameraUnderground;
        curIrisShadowBypass = irisBypass;
    }

    /** Called at the end of each server/integrated-server tick. */
    public static void onEndServerTick() {
        lastFrozenMobs = curFrozenMobs.getAndSet(0);
        lastThrottledMobs = curThrottledMobs.getAndSet(0);
    }

    public static void recordEntityEvaluated() {
        curEntitiesEvaluated++;
    }

    public static void recordEntityFrustumCulled() {
        curFrustumCulledEntities++;
    }

    public static void recordEntityRearCulled() {
        curRearCulledEntities++;
    }

    public static void recordEntityOccluded() {
        curOccludedEntities++;
    }

    public static void recordEntityCavityCulled() {
        curCavityCulledEntities++;
    }

    public static void recordEntityRadiusSkipped() {
        curRadiusSkippedEntities++;
    }

    public static void recordBlockEntityCulled() {
        curCulledBlockEntities++;
    }

    public static void recordBlockEntityOccluded() {
        curCulledBlockEntities++;
        curOccludedBlockEntities++;
    }

    public static void recordSubChunkCulled() {
        curCulledSubChunks++;
    }

    public static void recordMobFrozen() {
        curFrozenMobs.incrementAndGet();
    }

    public static void recordMobThrottled() {
        curThrottledMobs.incrementAndGet();
    }

    public static Snapshot snapshot() {
        return new Snapshot(
                lastEntitiesEvaluated,
                lastFrustumCulledEntities,
                lastRearCulledEntities,
                lastOccludedEntities,
                lastCavityCulledEntities,
                lastRadiusSkippedEntities,
                lastCulledBlockEntities,
                lastOccludedBlockEntities,
                lastCulledSubChunks,
                lastFrozenMobs,
                lastThrottledMobs,
                lastCameraUnderground,
                lastIrisShadowBypass
        );
    }
}
