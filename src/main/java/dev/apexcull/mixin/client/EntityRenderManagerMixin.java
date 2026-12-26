package dev.apexcull.mixin.client;

import dev.apexcull.culling.CullingEngine;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-side entity culling hook into {@link EntityRenderManager#shouldRender}.
 *
 * <h3>Minecraft 1.21.11 (Yarn) Target Notes</h3>
 * <ul>
 *   <li>Class: {@code net.minecraft.client.render.entity.EntityRenderManager}
 *       (Intermediary: {@code net.minecraft.class_898}) — renamed from
 *       {@code EntityRenderDispatcher} in Yarn 1.21.11.</li>
 *   <li>Method: {@code shouldRender(Entity, Frustum, double, double, double)Z}
 *       (Intermediary: {@code method_3950}).</li>
 *   <li>Invoked inside {@code WorldRenderer.fillEntityRenderStates} before allocating/updating
 *       an {@code EntityRenderState} or queuing draw commands into {@code OrderedRenderCommandQueue}.
 *       Skipping early here saves both CPU state-extraction AND GPU submission overhead.</li>
 * </ul>
 *
 * <h3>Edge Cases &amp; Compatibility</h3>
 * <ul>
 *   <li><strong>Vanilla Frustum First:</strong> Injected at {@code RETURN} with {@code cancellable = true};
 *       if vanilla already returned {@code false}, we don't waste a raycast or cavity query.</li>
 *   <li><strong>Safe Mode:</strong> Glowing entities, bosses (Ender Dragon, Wither, Warden, Elder Guardian),
 *       nametagged mobs, and players bypass occlusion and underground cavity culling when Safe Mode is on.</li>
 *   <li><strong>Multiplayer Safety:</strong> Strictly visual — never modifies entity tick/AI state.</li>
 *   <li><strong>Iris Shaders:</strong> Automatically bypassed during active shadow passes so entities
 *       behind the camera still cast shadows.</li>
 * </ul>
 */
@Mixin(EntityRenderManager.class)
public abstract class EntityRenderManagerMixin {

    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private <E extends Entity> void apexcull$cullEntity(
            E entity,
            Frustum frustum,
            double x,
            double y,
            double z,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (!cir.getReturnValueZ()) {
            return;
        }
        if (CullingEngine.shouldCullEntity(entity, frustum, x, y, z)) {
            cir.setReturnValue(false);
        }
    }
}
