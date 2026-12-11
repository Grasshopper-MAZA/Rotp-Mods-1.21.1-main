package com.grasshopper.rotp_rb.mobstand;

import com.github.standobyte.jojo.mechanics.standarrow.StandArrowItem;
import com.github.standobyte.jojo.powersystem.PowerClass;
import com.github.standobyte.jojo.powersystem.PowerData;
import com.github.standobyte.jojo.powersystem.standpower.StandPower;
import com.github.standobyte.jojo.powersystem.standpower.entity.StandEntity;
import com.github.standobyte.jojo.powersystem.standpower.type.StandType;
import com.grasshopper.rotp_rb.config.MobConfig;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * Lets ordinary mobs be Stand users.
 * <p>
 * RotP 1.21.1 can already hold a {@link StandPower} on any {@link LivingEntity} - what stopped
 * mobs was the Stand Arrow's own grant, which only accepts players and story characters (the
 * same hole the 1.16 MobsWithPowers addon filled by attaching the capability to every mob).
 * {@code StandArrowItem.giveStand} is redirected here for mobs; the combat side lives in
 * {@link MobStandAi}.
 */
public final class MobStandSupport {

    private MobStandSupport() {}

    public static boolean canReceiveStand(LivingEntity entity) {
        return entity instanceof Mob && !(entity instanceof StandEntity) && entity.isAlive();
    }

    /**
     * The mob-side copy of {@code StandArrowItem.giveStand}: pick a Stand the arrow is allowed
     * to hand out and give it to the mob, if the awakening roll passes.
     */
    public static boolean giveStand(LivingEntity entity) {
        if (!(entity instanceof Mob) || !MobConfig.mobStandsEnabled()) {
            return false;
        }
        double chance = MobConfig.mobStandChance();
        if (chance <= 0.0D || entity.getRandom().nextDouble() >= chance) {
            return false;
        }
        return forceAwaken(entity);
    }

    /** For natural spawning: the roll was already made by the caller, and any Stand may appear. */
    public static boolean awaken(LivingEntity entity) {
        return entity instanceof Mob && forceAwaken(entity, true);
    }

    /**
     * Grants a Stand with no roll at all. Used by the Living Arrow on a potential target (the
     * whole point is that it is guaranteed) and by natural awakening.
     */
    public static boolean forceAwaken(LivingEntity entity) {
        return forceAwaken(entity, false);
    }

    /**
     * @param anyStand {@code true} for natural awakening: pick from every registered Stand,
     *                 including ones the Stand Arrow is not allowed to hand out (Corpse Part,
     *                 story/special awakenings). {@code false} keeps the arrow's own pool.
     */
    public static boolean forceAwaken(LivingEntity entity, boolean anyStand) {
        if (entity == null || entity.level().isClientSide() || !entity.isAlive()) {
            return false;
        }
        StandPower power = StandPower.get(entity);
        if (power == null) {
            power = PowerClass.STAND.attachGet(entity);
        }
        if (power == null || power.hasPower()) {
            return false;
        }
        // Some registered stands are unfinished (no stats/summon data) and setStand leaves the
        // power empty. Retry a few times instead of silently giving the mob nothing.
        for (int attempt = 0; attempt < 8; attempt++) {
            StandType standToGive = anyStand ? pickAnyStand(entity) : StandArrowItem.pickStandToGive(entity);
            if (standToGive == null || MobStandAi.isBadStand(standToGive.getId())) {
                continue;
            }
            power.setStand(standToGive);
            if (power.hasPower()) {
                power.healingDamageFromArrow = true;
                unlockAllSkills(power);
                return true;
            }
        }
        if (anyStand) {
            // Last resort: the ordinary arrow pool still works.
            StandType fallback = StandArrowItem.pickStandToGive(entity);
            if (fallback != null && !MobStandAi.isBadStand(fallback.getId())) {
                power.setStand(fallback);
                if (power.hasPower()) {
                    power.healingDamageFromArrow = true;
                    unlockAllSkills(power);
                    return true;
                }
            }
        }
        return false;
    }

    private static StandType pickAnyStand(LivingEntity entity) {
        java.util.List<StandType> stands = StandType.getAllEnabledStands()
                .filter(stand -> stand != null
                        && stand.getId() != null
                        && stand.getStandStats() != null
                        // WIP / old / experimental / datapack discs are marked with a higher
                        // category priority and a translucent disc. They are not playable and
                        // must never be handed to a mob.
                        && stand.discCategoryPriority < 200
                        && !stand.translucentDisc
                        && stand.createdIn != com.github.standobyte.jojo.powersystem.standpower.type.StandCreationSource.DATAPACK
                        && !MobStandAi.isBadStand(stand.getId()))
                .toList();
        return stands.isEmpty() ? null : stands.get(entity.getRandom().nextInt(stands.size()));
    }

    /**
     * Mobs never earn Resolve, so every skill that needs experience would stay locked and the
     * mob would stand there with only starting punches. Unlock the whole tree outright.
     */
    public static void unlockAllSkills(StandPower power) {
        PowerData data = power.getCurTypeData();
        if (data == null) {
            return;
        }
        for (String skill : data.getAllSkills().keySet()) {
            if (!data.isSkillUnlocked(skill)) {
                data._setSkillUnlocked(skill, true);
            }
        }
    }
}
