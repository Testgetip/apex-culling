package dev.apexcull.mixin.client;

import net.minecraft.client.render.chunk.ChunkBuilder;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Accessor mixin exposing {@link ChunkBuilder.BuiltChunk#boundingBox} and {@code origin}
 * for sub-chunk frustum and rear-camera culling.
 *
 * <p>Yarn 1.21.11 target: {@code net.minecraft.client.render.chunk.ChunkBuilder$BuiltChunk}
 * (Intermediary: {@code net.minecraft.class_846$class_851}).
 */
@Mixin(ChunkBuilder.BuiltChunk.class)
public interface ChunkBuilderBuiltChunkAccessor {

    @Accessor("boundingBox")
    Box apexcull$getBoundingBox();

    @Accessor("origin")
    BlockPos.Mutable apexcull$getOrigin();
}
