package dev.apexcull.mixin.client;

import dev.apexcull.culling.CullingEngine;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.SectionRenderState;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.BlockView;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-side {@link WorldRenderer} hooks for frame initialization, lossless sub-chunk
 * frustum/rear-camera culling, and cavity cache invalidation.
 *
 * <h3>Minecraft 1.21.11 (Yarn) Target Notes</h3>
 * <ul>
 *   <li>Class: {@code net.minecraft.client.render.WorldRenderer}
 *       (Intermediary: {@code net.minecraft.class_761})</li>
 *   <li>{@code updateCamera(Camera, Frustum, boolean)}
 *       (Intermediary: {@code method_74752}) — updates the active camera position/look cone
 *       and frustum once per frame and rotates diagnostic snapshots.</li>
 *   <li>{@code renderBlockLayers(Matrix4fc, double, double, double)}
 *       (Intermediary: {@code method_72157}) — temporarily removes rear-culled/outside-frustum
 *       sub-chunks from {@code builtChunks} for the duration of the draw call and restores them
 *       immediately at {@code RETURN} so rapid mouse turns or shadow passes never lose chunks.</li>
 *   <li>{@code updateBlock(BlockView, BlockPos, BlockState, BlockState, int)} — invalidates
 *       the underground cavity scan whenever a block toggles between opaque full-cube and
 *       transparent/air (e.g., digging open a cave wall, placing glass, or flooding a tunnel).</li>
 *   <li>{@code setWorld(ClientWorld)} (Intermediary: {@code method_3244}) — clears all
 *       per-entity and cavity caches cleanly on world/dimension switches.</li>
 * </ul>
 *
 * <h3>Edge Cases &amp; Compatibility</h3>
 * <ul>
 *   <li><strong>Chunk Rebuilds:</strong> Restoring {@code apexcull$removedSubChunks} at
 *       {@code renderBlockLayers} exit ensures {@code builtChunks} stays complete for
 *       chunk rebuild scheduling, translucency sorting, and block-entity collection.</li>
 *   <li><strong>Iris Shaders:</strong> When Iris renders its shadow pass,
 *       {@link CullingEngine#shouldCullSubChunk} returns {@code false}, preserving shadows
 *       cast by terrain behind the player.</li>
 *   <li><strong>Sodium:</strong> Sodium replaces parts of terrain section rendering;
 *       if {@code builtChunks} is empty under Sodium, this loop is a zero-cost no-op while
 *       entity and block-entity culling continue working seamlessly.</li>
 *   <li><strong>Liquids &amp; Translucent Blocks:</strong> Cavity invalidation only triggers
 *       when {@link BlockState#isOpaqueFullCube()} changes, avoiding wasted BFS runs when
 *       water/lava flows inside an already open chamber.</li>
 * </ul>
 */
@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {

    @Shadow
    @Final
    private ObjectArrayList<ChunkBuilder.BuiltChunk> builtChunks;

    @Unique
    private final ObjectArrayList<ChunkBuilder.BuiltChunk> apexcull$removedSubChunks = new ObjectArrayList<>();

    @Inject(method = "updateCamera", at = @At("HEAD"))
    private void apexcull$onUpdateCamera(Camera camera, Frustum frustum, boolean spectator, CallbackInfo ci) {
        CullingEngine.beginFrame(camera, frustum);
    }

    @Inject(method = "renderBlockLayers", at = @At("HEAD"))
    private void apexcull$cullSubChunksBeforeDraw(
            Matrix4fc matrix,
            double cameraX,
            double cameraY,
            double cameraZ,
            CallbackInfoReturnable<SectionRenderState> cir
    ) {
        apexcull$removedSubChunks.clear();
        CullingEngine.refreshIrisState();
        Frustum frustum = CullingEngine.getActiveFrustum();
        if (this.builtChunks.isEmpty() || frustum == null) {
            return;
        }

        // Remove in-place using swap-independent reverse scan or compacted list to preserve sort order
        int writeIdx = 0;
        int size = this.builtChunks.size();
        for (int i = 0; i < size; i++) {
            ChunkBuilder.BuiltChunk chunk = this.builtChunks.get(i);
            Box sectionBox = ((ChunkBuilderBuiltChunkAccessor) chunk).apexcull$getBoundingBox();
            if (sectionBox != null && CullingEngine.shouldCullSubChunk(sectionBox, frustum)) {
                apexcull$removedSubChunks.add(chunk);
            } else {
                if (writeIdx != i) {
                    this.builtChunks.set(writeIdx, chunk);
                }
                writeIdx++;
            }
        }
        if (writeIdx < size) {
            this.builtChunks.removeElements(writeIdx, size);
        }
    }

    @Inject(method = "renderBlockLayers", at = @At("RETURN"))
    private void apexcull$restoreSubChunksAfterDraw(
            Matrix4fc matrix,
            double cameraX,
            double cameraY,
            double cameraZ,
            CallbackInfoReturnable<SectionRenderState> cir
    ) {
        if (!apexcull$removedSubChunks.isEmpty()) {
            this.builtChunks.addAll(apexcull$removedSubChunks);
            apexcull$removedSubChunks.clear();
        }
    }

    @Inject(method = "updateBlock", at = @At("TAIL"))
    private void apexcull$onUpdateBlock(
            BlockView world,
            BlockPos pos,
            BlockState oldState,
            BlockState newState,
            int flags,
            CallbackInfo ci
    ) {
        // Only invalidate cavity BFS when opacity changes (ignores water flow / glass tint / redstone)
        if (oldState.isOpaqueFullCube() != newState.isOpaqueFullCube()) {
            CullingEngine.invalidateCavity();
        }
    }

    @Inject(method = "setWorld", at = @At("HEAD"))
    private void apexcull$onSetWorld(ClientWorld world, CallbackInfo ci) {
        apexcull$removedSubChunks.clear();
        CullingEngine.invalidateCaches();
    }
}
