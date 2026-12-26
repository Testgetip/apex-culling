package dev.apexcull.mixin.server;

import dev.apexcull.entity.MobThrottleEngine;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Server / integrated-server AI throttling hook for {@link MobEntity#mobTick(ServerWorld)}.
 *
 * <h3>Minecraft 1.21.11 (Yarn) Target Notes</h3>
 * <ul>
 *   <li>Class: {@code net.minecraft.entity.mob.MobEntity}
 *       (Intermediary: {@code net.minecraft.class_1308}).</li>
 *   <li>Method: {@code mobTick(Lnet/minecraft/server/world/ServerWorld;)V} —
 *       in MC 1.21.2+, {@code mobTick} takes a {@link ServerWorld} parameter directly.</li>
 *   <li>Runs exclusively on server worlds (integrated singleplayer server or dedicated server).
 *       Because movement, gravity, and physics run outside {@code mobTick}, throttled mobs still
 *       fall naturally, take lava/void damage, and keep exact position sync with clients.</li>
 * </ul>
 *
 * <h3>Edge Cases</h3>
 * <ul>
 *   <li>Bosses (Ender Dragon, Wither, Warden, Elder Guardian), leashed mobs, nametagged mobs,
 *       tamed/ridden mobs, and mobs targeting a player are protected via
 *       {@code MobProtection#isTickProtected}.</li>
 *   <li>Ticks are staggered using {@code (world.getTime() + mob.getId()) % interval} to avoid
 *       periodic CPU spikes across hundreds of mobs.</li>
 * </ul>
 */
@Mixin(MobEntity.class)
public abstract class MobEntityMixin {

    @Inject(method = "mobTick", at = @At("HEAD"), cancellable = true)
    private void apexcull$throttleMobAi(ServerWorld world, CallbackInfo ci) {
        MobEntity self = (MobEntity) (Object) this;
        if (MobThrottleEngine.shouldThrottleAiTick(world, self)) {
            ci.cancel();
        }
    }
}
