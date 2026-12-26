package dev.apexcull.culling;

import dev.apexcull.config.ApexCullConfig;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

/**
 * Fast behind-camera (rear-view) dot-product culler with configurable FOV and margin buffer.
 *
 * <p>To prevent popping for large entities or block entities (e.g., dragons, banners, chests)
 * straddling the camera plane or during fast mouse flicks, this culler tests the bounding box's
 * <em>most forward-aligned corner</em> along the camera look vector rather than only its center.
 */
public final class RearCameraCuller {

    private double camX;
    private double camY;
    private double camZ;
    private double forwardX;
    private double forwardY;
    private double forwardZ;
    private double minCosThreshold;
    private double safeDistanceSq;
    private boolean active;

    /** Updates the cached camera basis once per frame to avoid per-entity trig calls. */
    public void update(Camera camera, ApexCullConfig cfg) {
        if (!cfg.rearCullingEnabled || camera == null) {
            this.active = false;
            return;
        }
        Vec3d pos = camera.getCameraPos();
        this.camX = pos.x;
        this.camY = pos.y;
        this.camZ = pos.z;

        // Convert Minecraft camera yaw/pitch (degrees) into a normalized forward look vector.
        // In MC coordinates: yaw=0 faces +Z, yaw=90 faces -X, pitch=+90 faces -Y.
        double yawRad = Math.toRadians(camera.getYaw());
        double pitchRad = Math.toRadians(camera.getPitch());
        double cosPitch = Math.cos(pitchRad);

        this.forwardX = -Math.sin(yawRad) * cosPitch;
        this.forwardY = -Math.sin(pitchRad);
        this.forwardZ = Math.cos(yawRad) * cosPitch;

        // Half-angle = (FOV / 2) + turn margin buffer; clamp below 180 deg.
        double halfConeDeg = Math.min(179.0, (cfg.rearFovDegrees * 0.5) + cfg.rearMarginDegrees);
        this.minCosThreshold = Math.cos(Math.toRadians(halfConeDeg));
        this.safeDistanceSq = cfg.rearSafeDistance * cfg.rearSafeDistance;
        this.active = true;
    }

    /**
     * Returns {@code true} if the entire axis-aligned box lies strictly behind the camera
     * cone (plus margin buffer) and outside {@link ApexCullConfig#rearSafeDistance}.
     */
    public boolean shouldCull(Box box) {
        if (!active) {
            return false;
        }

        // 1. Near safety bubble check using closest point on the AABB to camera
        double nearX = clamp(camX, box.minX, box.maxX) - camX;
        double nearY = clamp(camY, box.minY, box.maxY) - camY;
        double nearZ = clamp(camZ, box.minZ, box.maxZ) - camZ;
        double nearDistSq = nearX * nearX + nearY * nearY + nearZ * nearZ;
        if (nearDistSq <= safeDistanceSq) {
            return false;
        }

        // 2. Support vertex (corner of AABB maximizing dot(corner - cam, forward))
        double bestX = (forwardX >= 0.0 ? box.maxX : box.minX) - camX;
        double bestY = (forwardY >= 0.0 ? box.maxY : box.minY) - camY;
        double bestZ = (forwardZ >= 0.0 ? box.maxZ : box.minZ) - camZ;

        double lenSq = bestX * bestX + bestY * bestY + bestZ * bestZ;
        if (lenSq < 1e-6) {
            return false;
        }

        double dot = bestX * forwardX + bestY * forwardY + bestZ * forwardZ;

        // Fast reject: if threshold is <= 0 (half cone >= 90 deg), compare squared dot conservatively
        // Exact cosine check: dot / sqrt(lenSq) < minCosThreshold
        if (minCosThreshold <= 0.0) {
            if (dot >= 0.0) {
                return false;
            }
            return (dot * dot) > (minCosThreshold * minCosThreshold * lenSq);
        } else {
            if (dot <= 0.0) {
                return true;
            }
            return (dot * dot) < (minCosThreshold * minCosThreshold * lenSq);
        }
    }

    public boolean isActive() {
        return active;
    }

    public double getCamX() {
        return camX;
    }

    public double getCamY() {
        return camY;
    }

    public double getCamZ() {
        return camZ;
    }

    private static double clamp(double value, double min, double max) {
        return value < min ? min : Math.min(value, max);
    }
}
