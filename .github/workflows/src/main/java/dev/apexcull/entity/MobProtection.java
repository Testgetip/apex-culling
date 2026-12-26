package dev.apexcull.entity;

import dev.apexcull.config.ApexCullConfig;
import net.minecraft.entity.Entity;
import net.minecraft.entity.Leashable;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.mob.ElderGuardianEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.WardenEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.HashSet;
import java.util.Set;

/**
 * Shared protection rules for both client Safe Mode rendering and server-side mob
 * throttling/freezing.
 *
 * <p>Protects bosses (Ender Dragon, Wither, Warden, Elder Guardian), players, glowing
 * entities, nametagged mobs, leashed mobs, mobs targeting a player, tamed pets, ridden
 * mobs, and any entity ID listed in {@link ApexCullConfig#entityProtectedIds}.
 */
public final class MobProtection {

    private static volatile Set<Identifier> protectedIds = Set.of();
    private static volatile Set<Identifier> whitelistIds = Set.of();

    private MobProtection() {
    }

    /** Rebuilds immutable fast-lookup sets whenever config is loaded or hot-reloaded. */
    public static void rebuildCaches(ApexCullConfig cfg) {
        Set<Identifier> prot = new HashSet<>();
        for (String raw : cfg.entityProtectedIds) {
            Identifier id = Identifier.tryParse(raw.trim());
            if (id != null) {
                prot.add(id);
            }
        }
        Set<Identifier> white = new HashSet<>();
        for (String raw : cfg.mobOptimizationWhitelist) {
            Identifier id = Identifier.tryParse(raw.trim());
            if (id != null) {
                white.add(id);
            }
        }
        protectedIds = Set.copyOf(prot);
        whitelistIds = Set.copyOf(white);
    }

    /**
     * Client-side Safe Mode guard: returns {@code true} if the entity must ALWAYS render
     * even when behind terrain or inside an enclosed underground cavity.
     */
    public static boolean isRenderProtected(Entity entity, ApexCullConfig cfg) {
        if (entity instanceof PlayerEntity) {
            return true;
        }
        if (entity.isGlowing()) {
            return true;
        }
        if (entity.hasCustomName()) {
            return true;
        }
        if (isBossEntity(entity)) {
            return true;
        }
        Identifier id = Registries.ENTITY_TYPE.getId(entity.getType());
        return protectedIds.contains(id);
    }

    /**
     * Server-side guard: returns {@code true} if the mob must NEVER be throttled or frozen.
     */
    public static boolean isTickProtected(MobEntity mob, ApexCullConfig cfg) {
        if (isBossEntity(mob)) {
            return true;
        }

        Identifier id = Registries.ENTITY_TYPE.getId(mob.getType());

        // Blacklist / protected IDs always win
        if (protectedIds.contains(id)) {
            return true;
        }

        // Optional whitelist: if non-empty, skip anything NOT explicitly listed
        Set<Identifier> white = whitelistIds;
        if (!white.isEmpty() && !white.contains(id)) {
            return true;
        }

        if (cfg.neverFreezeNametaggedMobs && mob.hasCustomName()) {
            return true;
        }
        if (cfg.neverFreezeLeashedMobs && isLeashedSafe(mob)) {
            return true;
        }
        if (cfg.neverFreezeAggroedMobs && mob.getTarget() instanceof PlayerEntity) {
            return true;
        }
        if (cfg.neverFreezeTamedOrRiddenMobs) {
            if (mob instanceof TameableEntity tame && tame.isTamed()) {
                return true;
            }
            if (mob.hasPassengers() || mob.hasVehicle()) {
                return true;
            }
        }

        return false;
    }

    private static boolean isBossEntity(Entity entity) {
        return entity instanceof EnderDragonEntity
                || entity instanceof WitherEntity
                || entity instanceof WardenEntity
                || entity instanceof ElderGuardianEntity;
    }

    private static boolean isLeashedSafe(MobEntity mob) {
        // In MC 1.21+, MobEntity implements Leashable
        return mob instanceof Leashable leashable && leashable.isLeashed();
    }
}
