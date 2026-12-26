package dev.apexcull.mixin.server;

import dev.apexcull.entity.MobThrottleEngine;
import net.minecraft.entity.Entity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Server / integrated-server full mob freezing hook for {@link ServerWorld#tickEntity(Entity)}.
 *
 * <h3>Minecraft 1.21.11 (Yarn) Target Notes</h3>
 * <ul>
 *   <li>Class: {@code net.minecraft.server.world.ServerWorld}
 *       (Intermediary: {@code net.minecraft.class_3218}).</li>
 *   <li>Method: {@code tickEntity(Lnet/minecraft/entity/Entity;)V}.</li>
 *   <li>Cancelling at {@code HEAD} skips AI, pathfinding, movement, and physics for mobs beyond
 *       {@code mobRadiusBlocks} (default 50.0 blocks / 50 meters) when {@code mobMode == FREEZE}.</li>
 * </ul>
 *
 * <h3>Safety &amp; Desync Notes</h3>
 * <ul>
 *   <li>Strictly server-side: never runs inside {@code ClientWorld}. On multiplayer servers without
 *       ApexCull installed, clients do not touch server entity ticks at all.</li>
 *   <li>When {@code preserveFallAndVoidSafety} is enabled, airborne mobs, mobs with active
 *       {@code fallDistance}, mobs near the bottom of the world (void risk), and burning/damaged
 *       mobs continue ticking normally.</li>
 *   <li>Protected entities (Ender Dragon, Wither, Warden, Elder Guardian, leashed, aggroed,
 *       nametagged, tamed/ridden, or IDs in {@code entityProtectedIds}) are never frozen.</li>
 * </ul>
 */
@Mixin(ServerWorld.class)
public abstract class ServerWorldMixin {

    @Inject(method = "tickEntity", at = @At("HEAD"), cancellable = true)
    private void apexcull$freezeDistantMob(Entity entity, CallbackInfo ci) {
        ServerWorld self = (ServerWorld) (Object) this;
        if (MobThrottleEngine.shouldFreezeFullTick(self, entity)) {
            ci.cancel();
        }
    }
}
