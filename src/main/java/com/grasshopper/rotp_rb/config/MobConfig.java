package com.grasshopper.rotp_rb.config;

import com.github.standobyte.jojo.config.core.types.ConfigBool;
import com.github.standobyte.jojo.config.core.types.ConfigDouble;
import com.github.standobyte.jojo.config.core.types.ConfigInt;
import com.grasshopper.rotp_rb.RipplesAddon;

public final class MobConfig {

    public static final String ID = RipplesAddon.MOD_ID;




    public static final ConfigBool MOB_STANDS_ENABLED = new ConfigBool(true);
    public static final ConfigDouble MOB_STAND_CHANCE = new ConfigDouble(0.25D).initRange(0.0D, 1.0D);
    public static final ConfigDouble MOB_SPAWN_AWAKEN_CHANCE = new ConfigDouble(0.0D).initRange(0.0D, 1.0D);
    public static final ConfigBool MOB_STAND_AI = new ConfigBool(true);
    public static final ConfigBool MOB_STANDS_AGGRESSIVE = new ConfigBool(true);
    public static final ConfigDouble MOB_STAND_AGGRO_RANGE = new ConfigDouble(16.0D).initRange(4.0D, 64.0D);
    public static final ConfigBool USE_ALL_ABILITIES = new ConfigBool(true);
    public static final ConfigInt ABILITY_INTERVAL_MIN = new ConfigInt(15).initRange(5, 600);
    public static final ConfigInt ABILITY_INTERVAL_MAX = new ConfigInt(40).initRange(5, 600);
    public static final ConfigInt HOLD_RELEASE_MIN = new ConfigInt(30).initRange(5, 400);
    public static final ConfigInt HOLD_RELEASE_MAX = new ConfigInt(50).initRange(5, 400);

    // ---- the Living Arrow ------------------------------------------------------------------

    public static final ConfigDouble LIVING_ARROW_POTENTIAL_CHANCE = new ConfigDouble(0.05D).initRange(0.0D, 1.0D);

    /** Chance for a mob to awaken a flow power (Hamon / Spin / Vampirism) instead of a Stand. */
    public static final ConfigDouble MOB_FLOW_CHANCE = new ConfigDouble(0.05D).initRange(0.0D, 1.0D);

    static {
        MOB_STANDS_ENABLED.init("enableMobStands");
        MOB_STAND_CHANCE.init("mobStandChance");
        MOB_SPAWN_AWAKEN_CHANCE.init("mobSpawnAwakenChance");
        MOB_STAND_AI.init("mobStandAi");
        MOB_STANDS_AGGRESSIVE.init("mobStandsAggressive");
        MOB_STAND_AGGRO_RANGE.init("mobStandAggroRange");
        USE_ALL_ABILITIES.init("useAllAbilities");
        ABILITY_INTERVAL_MIN.init("abilityIntervalMin");
        ABILITY_INTERVAL_MAX.init("abilityIntervalMax");
        HOLD_RELEASE_MIN.init("holdReleaseMin");
        HOLD_RELEASE_MAX.init("holdReleaseMax");
        LIVING_ARROW_POTENTIAL_CHANCE.init("livingArrowPotentialChance");
        MOB_FLOW_CHANCE.init("mobFlowChance");
    }

    /**
     * The options that show up in the gameplay tab. The field names are what the config JSON
     * and the translation keys use, so they are deliberately camelCase.
     */
    public static final class Common {
        public final ConfigBool enableMobStands = MOB_STANDS_ENABLED;
        public final ConfigDouble mobStandChance = MOB_STAND_CHANCE;
        public final ConfigDouble mobSpawnAwakenChance = MOB_SPAWN_AWAKEN_CHANCE;
        public final ConfigBool mobStandAi = MOB_STAND_AI;
        public final ConfigBool mobStandsAggressive = MOB_STANDS_AGGRESSIVE;
        public final ConfigDouble mobStandAggroRange = MOB_STAND_AGGRO_RANGE;
        public final ConfigBool useAllAbilities = USE_ALL_ABILITIES;
        public final ConfigInt abilityIntervalMin = ABILITY_INTERVAL_MIN;
        public final ConfigInt abilityIntervalMax = ABILITY_INTERVAL_MAX;
        public final ConfigInt holdReleaseMin = HOLD_RELEASE_MIN;
        public final ConfigInt holdReleaseMax = HOLD_RELEASE_MAX;
        public final ConfigDouble livingArrowPotentialChance = LIVING_ARROW_POTENTIAL_CHANCE;
    public final ConfigDouble mobFlowChance = MOB_FLOW_CHANCE;
    }


    public static boolean mobStandsEnabled() {
        return MOB_STANDS_ENABLED.get();
    }

    public static double mobStandChance() {
        return MOB_STAND_CHANCE.get();
    }

    public static double mobSpawnAwakenChance() {
        return MOB_SPAWN_AWAKEN_CHANCE.get();
    }

    public static double mobFlowChance() {
        return MOB_FLOW_CHANCE.get();
    }

    public static boolean mobStandAi() {
        return MOB_STAND_AI.get();
    }

    public static boolean mobStandsAggressive() {
        return MOB_STANDS_AGGRESSIVE.get();
    }

    public static double mobStandAggroRange() {
        return MOB_STAND_AGGRO_RANGE.get();
    }

    public static boolean useAllAbilities() {
        return USE_ALL_ABILITIES.get();
    }

    public static int abilityIntervalMin() {
        return ABILITY_INTERVAL_MIN.get();
    }

    public static int abilityIntervalMax() {
        return Math.max(abilityIntervalMin(), ABILITY_INTERVAL_MAX.get());
    }

    public static int holdReleaseMin() {
        return HOLD_RELEASE_MIN.get();
    }

    public static int holdReleaseMax() {
        return Math.max(holdReleaseMin(), HOLD_RELEASE_MAX.get());
    }

    public static double livingArrowPotentialChance() {
        return LIVING_ARROW_POTENTIAL_CHANCE.get();
    }

    private MobConfig() {}
}
