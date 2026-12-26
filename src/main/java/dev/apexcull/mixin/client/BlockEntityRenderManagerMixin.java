package dev.apexcull.mixin.client;

import dev.apexcull.culling.CullingEngine;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.render.block.entity.BlockEntityRenderManager;
import net.minecraft.client.render.block.entity.state.BlockEntityRenderState;
import net.minecraft.client.render.command.ModelCommandRenderer;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-side block entity culling hook into the 1.21.11 {@code BlockEntityRenderState} pipeline.
 *
 * <h3>Minecraft 1.21.11 (Yarn) Target Notes</h3>
 * <ul>
 *   <li>Class: {@code net.minecraft.client.render.block.entity.BlockEntityRenderManager}
 *       (Intermediary: {@code net.minecraft.class_824}).</li>
 *   <li>Method: {@code getRenderState(BlockEntity, float, CrumblingOverlayCommand)}
 *       returning {@code @Nullable BlockEntityRenderState}.</li>
 *   <li>Returning {@code null} from {@code getRenderState} cleanly skips adding the block entity
 *       to {@code WorldRenderState.blockEntityRenderStates} inside
 *       {@code WorldRenderer.fillBlockEntityRenderStates} (Intermediary: {@code method_74314})
 *       with zero extra allocations or command queue entries.</li>
 * </ul>
 *
 * <h3>Edge Cases &amp; Compatibility</h3>
 * <ul>
 *   <li><strong>Beacons, End Gateways &amp; Conduits:</strong> Always exempt when
 *       {@code protectBeamBlockEntities} is enabled because their beams project hundreds of blocks
 *       outside the base block's bounding box.</li>
 *   <li><strong>Block Breaking Overlay:</strong> When {@code crumblingOverlay != null}, we keep
 *       rendering so players always see crack progress if actively mining a block entity.</li>
 *   <li><strong>Translucent Blocks &amp; Liquids:</strong> Occlusion raycaster only treats
 *       {@code BlockState#isOpaqueFullCube()} blocks as occluders, so chests behind glass, stained
 *       glass, water, or lava remain visible.</li>
 *   <li><strong>Iris Shaders:</strong> Automatically bypassed during active shadow passes.</li>
 * </ul>
 */
@Mixin(BlockEntityRenderManager.class)
public abstract class BlockEntityRenderManagerMixin {

    @Inject(method = "getRenderState", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity, S extends BlockEntityRenderState> void apexcull$cullBlockEntity(
            E blockEntity,
            float tickProgress,
            @Nullable ModelCommandRenderer.CrumblingOverlayCommand crumblingOverlay,
            CallbackInfoReturnable<@Nullable S> cir
    ) {
        if (blockEntity == null || crumblingOverlay != null) {
            return;
        }
        if (CullingEngine.shouldCullBlockEntity(blockEntity)) {
            cir.setReturnValue(null);
        }
    }
}
