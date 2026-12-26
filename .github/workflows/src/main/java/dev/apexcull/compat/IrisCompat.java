package dev.apexcull.compat;

import dev.apexcull.ApexCullMod;
import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Method;

/**
 * Zero-dependency reflective bridge to Iris Shaders ({@code net.irisshaders.iris.api.v0.IrisApi}).
 *
 * <p>Why reflective? Iris is completely optional; avoiding compile-time references guarantees
 * ApexCull loads cleanly on vanilla Fabric and Sodium-only setups. During Iris shadow passes,
 * entities and chunks behind the camera can still cast visible shadows into the viewport, so
 * rear-camera, occlusion, and cavity culling should be bypassed when {@link #isRenderingShadowPass()}
 * returns {@code true}.
 */
public final class IrisCompat {

    private static boolean initialized;
    private static Object irisApiInstance;
    private static Method isShaderPackInUseMethod;
    private static Method isRenderingShadowPassMethod;

    private IrisCompat() {
    }

    private static void ensureInit() {
        if (initialized) {
            return;
        }
        initialized = true;
        if (!FabricLoader.getInstance().isModLoaded("iris")) {
            return;
        }
        try {
            Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Method getInstance = apiClass.getMethod("getInstance");
            irisApiInstance = getInstance.invoke(null);
            isShaderPackInUseMethod = apiClass.getMethod("isShaderPackInUse");
            isRenderingShadowPassMethod = apiClass.getMethod("isRenderingShadowPass");
            ApexCullMod.LOGGER.info("[ApexCull] Detected Iris Shaders — shadow-pass safety hook active.");
        } catch (ReflectiveOperationException ex) {
            ApexCullMod.LOGGER.warn("[ApexCull] Iris detected but IrisApi reflection failed: {}", ex.getMessage());
            irisApiInstance = null;
        }
    }

    /** Returns {@code true} if Iris is installed and a shader pack is actively loaded. */
    public static boolean isShaderPackInUse() {
        ensureInit();
        if (irisApiInstance == null || isShaderPackInUseMethod == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(isShaderPackInUseMethod.invoke(irisApiInstance));
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }

    /** Returns {@code true} while Iris is rendering the directional shadow map pass. */
    public static boolean isRenderingShadowPass() {
        ensureInit();
        if (irisApiInstance == null || isRenderingShadowPassMethod == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(isRenderingShadowPassMethod.invoke(irisApiInstance));
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }
}
