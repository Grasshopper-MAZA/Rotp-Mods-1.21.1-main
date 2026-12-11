package com.grasshopper.rotp_rb.mobstand;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nullable;

import com.github.standobyte.jojo.powersystem.ability.Ability;
import com.github.standobyte.jojo.powersystem.ability.AbilityUsageGroup;
import com.github.standobyte.jojo.powersystem.ability.condition.AvailableAbilities;
import com.github.standobyte.jojo.powersystem.ability.controls.InputMethod;
import com.github.standobyte.jojo.powersystem.ability.input.AbilityInput;
import com.github.standobyte.jojo.powersystem.entityaction.EntityActionInputState.HeldInputEntry;
import com.github.standobyte.jojo.powersystem.entityaction.EntityActionInstance;
import com.github.standobyte.jojo.powersystem.entityaction.LivingComponentAction;
import com.github.standobyte.jojo.powersystem.entityaction.netcode.SyncType;
import com.github.standobyte.jojo.powersystem.standpower.StandPower;
import com.github.standobyte.jojo.powersystem.standpower.entity.StandEntity;
import com.github.standobyte.jojo.powersystem.standpower.type.StandType;
import com.github.standobyte.jojo.subsystems.target.ActionTarget;
import com.github.standobyte.jojoimpl.stands._entitybase.StandEntityBarrageAbility;
import com.github.standobyte.jojoimpl.stands._entitybase.StandEntityGrabAbility;
import com.github.standobyte.jojoimpl.stands._entitybase.StandEntityGrabReleaseAbility;
import com.github.standobyte.jojoimpl.stands._entitybase.StandEntityGrabThrowAbility;
import com.github.standobyte.jojoimpl.stands._entitybase.StandEntityHeavyPunchAbility;
import com.github.standobyte.jojoimpl.stands._entitybase.StandEntityHeavyPunchChargedAbility;
import com.github.standobyte.jojoimpl.stands._entitybase.StandEntityManualControlToggle;
import com.github.standobyte.jojoimpl.stands._entitybase.StandEntityPunchAbility;
import com.grasshopper.rotp_rb.RipplesAddon;
import com.grasshopper.rotp_rb.config.MobConfig;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Makes a mob that owns a Stand actually fight with it.
 * <p>
 * It drives RotP's own input path instead of inventing a second combat system: it keeps the
 * Stand aimed at whatever the mob is attacking (the aim the punch abilities read first), then
 * presses a combat ability through {@link AbilityInput#keyPressMob} exactly the way a client
 * would press a key. That gives mob Stands the real animations, damage, cooldowns and stamina
 * costs. Hold moves (barrage, charged punch) get released after a moment so they do not lock
 * the mob in one action forever.
 * <p>
 * The mob's own AI still walks it towards the target; the Stand follows its user, so no manual
 * movement is needed.
 */
public final class MobStandAi {

    private static final Map<UUID, Brain> BRAINS = new ConcurrentHashMap<>();

    /**
     * Stand types that blew up while a mob tried to use them (player-only attribute lookups,
     * unfinished actions, ...). Excluded for the rest of the session and stripped off any mob
     * that already has one.
     */
    private static final Set<net.minecraft.resources.ResourceLocation> BAD_STANDS =
            ConcurrentHashMap.newKeySet();

    /** How far the Stand body can be from the target before it is allowed to swing (5 blocks). */
    private static final double MAX_ABILITY_RANGE_SQR = 25.0D;

    private static final class Brain {
        long nextAction;
        long nextSummon;
        short heldKey = -1;
        long releaseAt;
    }

    private MobStandAi() {}

    /** Drops the per-mob timers when the mob dies or loses its Stand. */
    public static void forget(Mob mob) {
        BRAINS.remove(mob.getUUID());
    }

    public static void tick(Mob mob) {
        if (mob.level().isClientSide()) {
            return;
        }
        StandPower power = StandPower.get(mob);
        if (power == null || !power.hasPower()) {
            BRAINS.remove(mob.getUUID());
            return;
        }
        // Mobs have no stamina economy of their own. Stamina-gated moves (Emperor's gun costs
        // 35, for instance) would otherwise fail silently and the mob would look idle.
        power.setStamina(power.getMaxStamina());
        if (mob.tickCount % 100 == 0) {
            refillCreamStarter(mob);
        }
        // A mob that already has a Stand cannot be a Living Arrow target any more.
        if (StandPotential.isPotential(mob)) {
            StandPotential.consume(mob);
        }
        // Mobs have no experience, so skills that need it would stay locked forever. Retry now
        // and then for stands granted before this rule existed.
        if (mob.tickCount % 100 == 0) {
            MobStandSupport.unlockAllSkills(power);
        }
        StandType type = power.getPowerType();
        if (type == null || "rotp_echoes:cheap_trick".equals(type.getId().toString())) {
            return;
        }
        if (isBadStand(type.getId())) {
            // This Stand crashed the AI once. Strip it so it can never be tried again.
            if (power.isSummoned()) {
                type.forceUnsummon(mob, power);
            }
            if (power.hasPower()) {
                power.setStand(null);
            }
            return;
        }
        if (!MobConfig.mobStandAi()) {
            return;
        }

        LivingEntity target = mob.getTarget();
        if (target == null && MobConfig.mobStandsAggressive()) {
            target = findAggroTarget(mob);
            if (target != null) {
                mob.setTarget(target);
            }
        }

        Brain brain = BRAINS.computeIfAbsent(mob.getUUID(), id -> new Brain());
        long now = mob.level().getGameTime();

        StandEntity stand = power.getSummonedStandEntity();
        boolean summoned = power.isSummoned();

        if (target != null && target.isAlive()) {
            if (!summoned && now >= brain.nextSummon) {
                boolean ok;
                try {
                    ok = type.summon(mob, power);
                } catch (Throwable t) {
                    markBad(type, t);
                    return;
                }
                if (!ok) {
                    RipplesAddon.LOGGER.debug("[mob_stand] {} could not summon {}", mob.getName().getString(), type.getId());
                }
                stand = power.getSummonedStandEntity();
                summoned = power.isSummoned();
                brain.nextSummon = now + 40;
            }
            if (stand != null && !stand.isRemoved()) {
                mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
                LivingComponentAction.getComponent(stand).entityAim.setTarget(new ActionTarget(target));
                // A melee Stand is useless if the mob's own AI keeps its distance (a pillager
                // with a crossbow stops at ten blocks). Nudge the body in so the Stand can swing.
                if (stand.distanceToSqr(target) > 9.0D && mob.tickCount % 10 == 0) {
                    mob.getNavigation().moveTo(target, 1.2D);
                }
            } else if (summoned) {
                // Aura Stands (Emperor, Cream Starter) have no StandEntity: the mob's own body
                // is the performer, so the abilities are pressed from it.
                mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
                if (mob.distanceToSqr(target) > 9.0D && mob.tickCount % 10 == 0) {
                    mob.getNavigation().moveTo(target, 1.2D);
                }
            }
        } else if (summoned && mob.tickCount % 100 == 0) {
            type.forceUnsummon(mob, power);
            clearAuraItems(mob);
            stand = null;
            summoned = false;
        }

        if (target == null || !target.isAlive() || !summoned) {
            return;
        }
        if (stand != null && stand.isRemoved()) {
            return;
        }

        if ("ripples_balls".equals(type.getId().getNamespace())) {
            maybeSwitchSbrAct(mob, power);
        }

        releaseIfDue(mob, brain, now);
        if (now < brain.nextAction) {
            return;
        }
        useAbility(mob, power, stand, target, brain, now);
    }


    /**
     * Steel Ball Run Acts (Tusk) live in the addon's own ActDataStandEffect. The addon is not a
     * compile dependency, so drive it by reflection; the compat mixin makes canChangeAct true
     * for mobs so the chosen Act is not reset on the next tick.
     */
    private static void maybeSwitchSbrAct(Mob mob, StandPower power) {
        if (mob.tickCount % 80 != 0 || mob.getRandom().nextFloat() > 0.35F) {
            return;
        }
        try {
            Class<?> dataClass = Class.forName(
                    "com.bocrc.ripples_balls.powersystem.standpower.act.ActDataStandEffect");
            Object data = dataClass.getMethod("get", StandPower.class).invoke(null, power);
            if (data == null) {
                return;
            }
            int max = Math.min((Integer) dataClass.getMethod("getMaxAct").invoke(data), 3);
            if (max <= 1) {
                return;
            }
            int next = 1 + mob.getRandom().nextInt(max);
            int current = (Integer) dataClass.getMethod("getCurrentAct").invoke(data);
            if (next == current) {
                return;
            }
            StandEntity stand = power.getSummonedStandEntity();
            Class<?> actedClass = Class.forName(
                    "com.bocrc.ripples_balls.powersystem.standpower.act.ActedStandEntity");
            if (stand != null && actedClass.isInstance(stand)) {
                actedClass.getMethod("setAct", int.class).invoke(stand, next);
            } else {
                dataClass.getMethod("setCurrentAct", int.class).invoke(data, next);
            }
            dataClass.getMethod("resync").invoke(data);
        } catch (Throwable ignored) {
        }
    }

    /**
     * Emperor's gun and Cream Starter's tube are aura items the addon hands to the user. On a
     * mob nothing ticks them away when the Stand is unsummoned, so the mob would keep waving a
     * gun with no Stand behind it. Take them back.
     */
    private static void clearAuraItems(Mob mob) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = mob.getItemInHand(hand);
            if (stack.isEmpty()) {
                continue;
            }
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            String path = id.getPath();
            if (path.contains("emperor") || path.contains("cream_starter")) {
                mob.setItemInHand(hand, ItemStack.EMPTY);
            }
        }
    }

    private static void releaseIfDue(Mob mob, Brain brain, long now) {
        if (brain.heldKey >= 0 && now >= brain.releaseAt) {
            AbilityInput.keyRelease(brain.heldKey, mob);
            brain.heldKey = -1;
        }
    }

    private static void useAbility(Mob mob, StandPower power, StandEntity stand, LivingEntity target,
            Brain brain, long now) {
        AvailableAbilities available;
        try {
            available = power.updateAvailableMoves();
        } catch (Throwable t) {
            // Third-party ability conditions can assume a player (SBR's ChaseEntityAbility reads
            // PLAYER_ENTITY_INTERACTION_RANGE, which a mob does not have). Exclude the whole
            // Stand rather than take the server thread down.
            markBad(power.getPowerType(), t);
            return;
        }
        boolean allAbilities = MobConfig.useAllAbilities();
        double distanceSqr = stand != null ? stand.distanceToSqr(target) : mob.distanceToSqr(target);

        List<Ability> combat = new ArrayList<>(4);
        List<Ability> others = new ArrayList<>(4);
        for (Map.Entry<String, Ability> entry : available.inMovesetAndCanBeUsed.entrySet()) {
            String name = entry.getKey();
            Ability base = entry.getValue();
            if (base == null || isForbiddenMove(name, base) || isUnsafeAbility(base)) {
                continue;
            }
            // Melee moves only when the Stand can actually reach; ranged/utility abilities are
            // left to their own condition checks.
            if (isMeleeAbility(base) && distanceSqr > MAX_ABILITY_RANGE_SQR) {
                continue;
            }
            boolean isCombat = base.getAbilityUsageCategory() == AbilityUsageGroup.COMBAT;
            if (!isCombat && !allAbilities) {
                continue;
            }
            if (isMeleeAbility(base)) {
                continue;
            }
            AvailableAbilities.AbilityConditionCheck check = available.getContextVariationContainer(name);
            if (check == null || check.ability == null || !check.conditionCheck.positive()) {
                continue;
            }
            if (isDisabled(name, check.ability)) {
                continue;
            }
            (isCombat ? combat : others).add(check.ability);
        }

        if (combat.isEmpty() && others.isEmpty()) {
            // Everything is on cooldown or out of stamina - still swing if the target is close.
            if (distanceSqr <= 9.0D) {
                if (stand != null) {
                    stand.doHurtTarget(target);
                } else {
                    mob.doHurtTarget(target);
                }
            }
            brain.nextAction = now + 20L;
            return;
        }

        List<Ability> pool;
        if (combat.isEmpty()) {
            pool = others;
        } else if (others.isEmpty()) {
            pool = combat;
        } else {
            // Mostly fight, sometimes pull out a trick.
            pool = mob.getRandom().nextFloat() < 0.6F ? combat : others;
        }
        if (stand != null && distanceSqr <= 9.0D && mob.getRandom().nextFloat() < 0.45F) {
            stand.doHurtTarget(target);
            brain.nextAction = now + randomBetween(mob, MobConfig.abilityIntervalMin(), MobConfig.abilityIntervalMax());
            return;
        }

        Ability chosen = pool.get(mob.getRandom().nextInt(pool.size()));
        // An empty buffer instead of null: some non-action abilities read their extra input and
        // check isReadable() rather than null.
        HeldInputEntry pressed = null;
        try {
            pressed = AbilityInput.keyPressMob(chosen, mob,
                    new FriendlyByteBuf(Unpooled.buffer()), InputMethod.CLICK);
        } catch (Exception e) {
            // Third-party abilities can assume a context a mob does not have (Crazy Diamond's
            // fix action NPEs on a mob with no hand items, for instance). Never let that take
            // the server thread down.
            RipplesAddon.LOGGER.warn("[mob_stand] {} could not use {}: {}",
                    mob.getName().getString(), chosen.getAbilityId(), e.toString());
            LivingComponentAction component = LivingComponentAction.getExistingComponent(stand);
            if (component != null) {
                try {
                    component.setAction(null, SyncType.NO_SYNC);
                } catch (Exception ignored) {
                }
            }
        }
        if (pressed != null
                && pressed.action instanceof EntityActionInstance action
                && action.buttonHoldingPhase != null) {
            // Hold-type move (barrage, charged punch): keep it held for a moment, then let go.
            brain.heldKey = pressed.keyId;
            brain.releaseAt = now + randomBetween(mob, MobConfig.holdReleaseMin(), MobConfig.holdReleaseMax());
        }
        brain.nextAction = now + randomBetween(mob, MobConfig.abilityIntervalMin(), MobConfig.abilityIntervalMax());
    }

    /**
     * Abilities known to blow up without a player-like context. They are excluded outright so
     * the log does not fill with the same exception every few seconds.
     */
    private static boolean isUnsafeAbility(Ability ability) {
        String className = ability.getClass().getName();
        return className.contains("CrazyDBrokenFixableEntityFix")
                || className.contains("CrazyDBlockAnchorMove")
                || className.contains("CrazyDRepair");
    }

    /**
     * Moves the AI must never pick: a grab leaves a mob holding a victim with no follow-up, and
     * manual control means nothing for a mob.
     */
    private static boolean isForbiddenMove(@Nullable String name, Ability ability) {
        if (name != null && (name.equals("select_act") || name.equals("sound_select")
                || name.equals("onomatopoeia_select"))) {
            // Client-menu moves: a mob pressing them only opens a screen on nearby players.
            return true;
        }
        if (ability instanceof StandEntityGrabAbility
                || ability instanceof StandEntityGrabReleaseAbility
                || ability instanceof StandEntityGrabThrowAbility
                || ability instanceof StandEntityManualControlToggle) {
            return true;
        }
        if (name == null) {
            return false;
        }
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.contains("grab") || lower.contains("manual_control");
    }

    /** A move the player switched off in the ability blacklist screen. */
    private static boolean isDisabled(@Nullable String key, Ability ability) {
        if (key != null && MobAbilityBlacklist.isDisabled(key)) {
            return true;
        }
        String nameInMoveset = ability.getAbilityId().nameInMoveset();
        return nameInMoveset != null && !nameInMoveset.equals(key) && MobAbilityBlacklist.isDisabled(nameInMoveset);
    }

    /**
     * Punch/barrage/heavy moves are the ones with a hard melee reach; everything else (guns,
     * projectiles, form switches) decides its own range.
     */
    private static boolean isMeleeAbility(Ability ability) {
        // Only RotP's own Stand body melee actions. Addon abilities that happen to be called
        // "barrage" (Emperor's bullet barrage) are ranged and must not be gated to 5 blocks.
        return ability instanceof StandEntityPunchAbility
                || ability instanceof StandEntityBarrageAbility
                || ability instanceof StandEntityHeavyPunchAbility
                || ability instanceof StandEntityHeavyPunchChargedAbility;
    }

    /**
     * Cream Starter's shot costs meat, and a mob starts with an empty tube: every condition is
     * negative, so the Stand looks dead. The addon is optional, so the component is topped up
     * by reflection instead of a compile-time dependency.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void refillCreamStarter(Mob mob) {
        for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand.values()) {
            ItemStack stack = mob.getItemInHand(hand);
            if (stack.isEmpty()) {
                continue;
            }
            net.minecraft.resources.ResourceLocation id =
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (!"ripples_balls".equals(id.getNamespace()) || !id.getPath().contains("cream_starter")) {
                continue;
            }
            try {
                Class<?> components = Class.forName("com.bocrc.ripples_balls.init.AddonItemComponents");
                net.minecraft.core.component.DataComponentType<?> type =
                        (net.minecraft.core.component.DataComponentType<?>) components.getField("CREAM_STARTER").get(null);
                Object data = stack.get(type);
                if (data != null) {
                    data.getClass().getMethod("setMeat", int.class).invoke(data, 600);
                    stack.set((net.minecraft.core.component.DataComponentType) type, data);
                }
            } catch (Throwable ignored) {
                return;
            }
        }
    }

    /** True once this Stand type has thrown while a mob used it; it is never handed out again. */
    public static boolean isBadStand(net.minecraft.resources.ResourceLocation id) {
        return id != null && BAD_STANDS.contains(id);
    }

    private static void markBad(@Nullable StandType type, Throwable t) {
        if (type != null && type.getId() != null) {
            BAD_STANDS.add(type.getId());
            RipplesAddon.LOGGER.warn("[mob_stand] excluding stand {}: {}", type.getId(), t.toString());
        }
    }

    @Nullable
    private static LivingEntity findAggroTarget(Mob mob) {
        if (!(mob instanceof Enemy || mob instanceof NeutralMob)) {
            return null;
        }
        Player player = mob.level().getNearestPlayer(mob, MobConfig.mobStandAggroRange());
        if (player == null || !player.isAlive() || player.isSpectator() || player.isCreative()) {
            return null;
        }
        return mob.canAttack(player) ? player : null;
    }

    private static int randomBetween(Mob mob, int min, int max) {
        if (max <= min) {
            return min;
        }
        return min + mob.getRandom().nextInt(max - min + 1);
    }
}

