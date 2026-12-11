package com.grasshopper.rotp_rb.mobstand;

import com.github.standobyte.jojo.powersystem.standpower.StandUtil;
import com.grasshopper.rotp_rb.config.MobConfig;
import com.grasshopper.rotp_rb.network.StandPotentialSyncPayload;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * "Stand potential": the state that makes an entity tremble, attracts the Living Arrow and
 * guarantees a Stand when the Living Arrow hits it.
 * <p>
 * Both players and mobs can have it. Players are rolled once (persisted), mobs are rolled when
 * they spawn. The flag lives in the entity's persistent data and is pushed to clients by a
 * packet rather than a mob effect, so a potential player never sees a stray buff icon.
 */
public final class StandPotential {

    private static final String POTENTIAL_KEY = "rotp_echoes_stand_potential";
    private static final String ROLLED_KEY = "rotp_echoes_potential_rolled";

    private StandPotential() {}

    public static boolean isPotential(LivingEntity entity) {
        return entity != null && entity.getPersistentData().getBoolean(POTENTIAL_KEY);
    }

    public static void markPotential(LivingEntity entity) {
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        entity.getPersistentData().putBoolean(POTENTIAL_KEY, true);
        sync(entity, true);
    }

    public static void consume(LivingEntity entity) {
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        if (entity.getPersistentData().getBoolean(POTENTIAL_KEY)) {
            entity.getPersistentData().putBoolean(POTENTIAL_KEY, false);
            sync(entity, false);
        }
    }

    /**
     * Rolls a mob exactly once, whenever it enters a level: natural spawn, spawn egg, /summon,
     * chunk load. The rolled flag means a loaded chunk never re-rolls its mobs.
     */
    public static void ensureMobRolled(Mob mob) {
        CompoundTag data = mob.getPersistentData();
        if (data.getBoolean(ROLLED_KEY)) {
            return;
        }
        data.putBoolean(ROLLED_KEY, true);
        double chance = MobConfig.livingArrowPotentialChance();
        if (chance > 0.0D && mob.getRandom().nextDouble() < chance
                && !StandUtil.isEntityStandUser(mob)) {
            data.putBoolean(POTENTIAL_KEY, true);
            sync(mob, true);
        }
    }

    /**
     * Rolls a player once. Called on login and on respawn; the second call only re-sends the
     * state to the clients, it never re-rolls.
     */
    public static void ensurePlayerRolled(ServerPlayer player) {        CompoundTag data = player.getPersistentData();
        if (!data.getBoolean(ROLLED_KEY)) {
            data.putBoolean(ROLLED_KEY, true);
            double chance = MobConfig.livingArrowPotentialChance();
            if (chance > 0.0D && player.getRandom().nextDouble() < chance
                    && !StandUtil.isEntityStandUser(player)) {
                data.putBoolean(POTENTIAL_KEY, true);
            }
        }
        // A player who got a Stand another way is no longer potential.
        if (StandUtil.isEntityStandUser(player)) {
            data.putBoolean(POTENTIAL_KEY, false);
        }
        boolean potential = data.getBoolean(POTENTIAL_KEY);
        sync(player, potential);
        // Make sure the player's own client has it before tracking settles.
        PacketDistributor.sendToPlayer(player, new StandPotentialSyncPayload(player.getUUID(), potential));
    }

    /** Carries the roll and the flag over to the respawned player, so death cannot re-roll it. */
    public static void copyAcrossDeath(net.minecraft.world.entity.player.Player original,
            net.minecraft.world.entity.player.Player replacement) {
        CompoundTag from = original.getPersistentData();
        CompoundTag to = replacement.getPersistentData();
        if (from.contains(ROLLED_KEY)) {
            to.putBoolean(ROLLED_KEY, from.getBoolean(ROLLED_KEY));
        }
        if (from.contains(POTENTIAL_KEY)) {
            to.putBoolean(POTENTIAL_KEY, from.getBoolean(POTENTIAL_KEY));
        }
    }

    /** Sends the flag to everyone tracking the entity, and to itself. */
    public static void sync(LivingEntity entity, boolean potential) {
        if (entity.level().isClientSide()) {
            return;
        }
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(entity,
                new StandPotentialSyncPayload(entity.getUUID(), potential));
    }
}
