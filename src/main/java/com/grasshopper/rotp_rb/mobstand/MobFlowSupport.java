package com.grasshopper.rotp_rb.mobstand;

import com.github.standobyte.jojo.init.power.ModPlayerPowers;
import com.github.standobyte.jojo.powersystem.PowerClass;
import com.github.standobyte.jojo.powersystem.PowerData;
import com.github.standobyte.jojo.powersystem.playerpower.PlayerPower;
import com.github.standobyte.jojo.powersystem.playerpower.PlayerPowerType;

import net.minecraft.world.entity.Mob;

/**
 * Flow powers for mobs: Hamon and Spin, with the undead getting Vampirism instead of Hamon.
 * <p>
 * These are RotP {@code PlayerPower}s rather than Stands. The awakening chance is its own
 * config ({@code mobFlowChance}, 5% by default) and the AI lives in {@link MobFlowAi}.
 */
public final class MobFlowSupport {

    private MobFlowSupport() {}

    public static boolean tryAwaken(Mob mob) {
        if (mob == null || mob.level().isClientSide() || !mob.isAlive()) {
            return false;
        }
        PlayerPower power = PlayerPower.get(mob);
        if (power == null) {
            power = PowerClass.PLAYER_POWER.attachGet(mob);
        }
        if (power == null || power.hasPower()) {
            return false;
        }
        PlayerPowerType<?> type = pickType(mob);
        if (type == null) {
            return false;
        }
        power.setPowerType(type);
        if (!power.hasPower()) {
            return false;
        }
        unlockAllSkills(power);
        return true;
    }

    private static PlayerPowerType<?> pickType(Mob mob) {
        if (mob.isInvertedHealAndHarm()) {
            // Undead cannot use Hamon - it burns them. They get the vampiric flow instead.
            PlayerPowerType<?> vampirism = ModPlayerPowers.VAMPIRISM.get();
            return vampirism != null ? vampirism : spinType();
        }
        PlayerPowerType<?> hamon = ModPlayerPowers.HAMON.get();
        PlayerPowerType<?> spin = spinType();
        if (hamon == null) {
            return spin;
        }
        if (spin == null) {
            return hamon;
        }
        return mob.getRandom().nextBoolean() ? hamon : spin;
    }

    /** SBR's Spin is an optional addon, so it is resolved by reflection. */
    private static PlayerPowerType<?> spinType() {
        try {
            Class<?> addon = Class.forName("com.bocrc.ripples_balls.init.power.AddonPlayerPowers");
            Object supplier = addon.getField("SPIN").get(null);
            return (PlayerPowerType<?>) supplier.getClass().getMethod("get").invoke(supplier);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void unlockAllSkills(PlayerPower power) {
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
