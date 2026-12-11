package com.grasshopper.rotp_rb.mobstand;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import com.github.standobyte.jojo.powersystem.ability.Ability;
import com.github.standobyte.jojo.powersystem.ability.condition.AvailableAbilities;
import com.github.standobyte.jojo.powersystem.ability.controls.InputMethod;
import com.github.standobyte.jojo.powersystem.ability.input.AbilityInput;
import com.github.standobyte.jojo.powersystem.playerpower.PlayerPower;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/**
 * Minimal combat AI for mobs that awakened a flow power (Hamon / Spin / Vampirism): aim at the
 * target and press whatever ability the power says is usable, with the same "get close first"
 * nudge the Stand AI uses. Third-party abilities that assume a player are caught and skipped.
 */
public final class MobFlowAi {

    private static final Map<UUID, Long> NEXT_ACTION = new ConcurrentHashMap<>();
    private static final double AGGRO_RANGE = 16.0D;

    private MobFlowAi() {}

    public static void tick(Mob mob) {
        if (mob.level().isClientSide()) {
            return;
        }
        PlayerPower power = PlayerPower.get(mob);
        if (power == null || !power.hasPower()) {
            NEXT_ACTION.remove(mob.getUUID());
            return;
        }
        if (!com.grasshopper.rotp_rb.config.MobConfig.mobStandsEnabled()) {
            return;
        }

        LivingEntity target = mob.getTarget();
        if (target == null) {
            target = findAggroTarget(mob);
            if (target != null) {
                mob.setTarget(target);
            }
        }
        if (target == null || !target.isAlive()) {
            return;
        }

        // Husks with the vampiric flow must not burn in sunlight.
        if (mob instanceof net.minecraft.world.entity.monster.Husk && mob.isOnFire()) {
            mob.clearFire();
        }
        // SBR Spin needs something in hand; pick up a dropped item so the mob can actually spin.
        pickUpItemForSpin(mob);

        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        long now = mob.level().getGameTime();
        if (now < NEXT_ACTION.getOrDefault(mob.getUUID(), 0L)) {
            return;
        }
        NEXT_ACTION.put(mob.getUUID(), now + 15L + mob.getRandom().nextInt(25));
        if (mob.distanceToSqr(target) > 64.0D && mob.tickCount % 10 == 0) {
            mob.getNavigation().moveTo(target, 1.2D);
        }

        // Use whatever is in the hand the same way a player would right-click it. RotP's helper
        // wraps the mob as a fake player, so items that need a Player (SBR steel balls, bows,
        // throwables) actually fire.
        if (!mob.getMainHandItem().isEmpty()) {
            try {
                com.github.standobyte.jojo.subsystems.entity_useitem.ServerSideLivingClick
                        .rightClick(mob, null, null, net.minecraft.world.InteractionHand.MAIN_HAND);
            } catch (Throwable ignored) {
            }
        }

        try {
            AvailableAbilities available = power.updateAvailableMoves();
            List<Ability> usable = new ArrayList<>(4);
            Ability charge = null;
            for (Map.Entry<String, Ability> entry : available.inMovesetAndCanBeUsed.entrySet()) {
                AvailableAbilities.AbilityConditionCheck check = available.getContextVariationContainer(entry.getKey());
                if (check == null || check.ability == null || !check.conditionCheck.positive()) {
                    continue;
                }
                usable.add(check.ability);
                String key = entry.getKey().toLowerCase(java.util.Locale.ROOT);
                // Hamon needs breathing up first; prefer the charge/breath move when it is ready.
                if (key.contains("breath") || key.contains("charge") || key.contains("spin")) {
                    charge = check.ability;
                }
            }
            if (usable.isEmpty()) {
                return;
            }
            Ability chosen = charge != null ? charge : usable.get(mob.getRandom().nextInt(usable.size()));
            AbilityInput.keyPressMob(chosen, mob,
                    new FriendlyByteBuf(Unpooled.buffer()), InputMethod.CLICK);
        } catch (Throwable ignored) {
            // Third-party flow abilities can assume a player context; never crash the server.
        }
    }

    /** SBR Spin needs something in the hand; a mob picks up a nearby dropped item for it. */
    private static void pickUpItemForSpin(Mob mob) {
        if (!mob.getMainHandItem().isEmpty()) {
            return;
        }
        net.minecraft.world.entity.item.ItemEntity item = mob.level()
                .getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        mob.getBoundingBox().inflate(8.0D),
                        e -> e.isAlive() && !e.getItem().isEmpty())
                .stream().findFirst().orElse(null);
        if (item != null) {
            mob.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, item.getItem().copy());
            item.discard();
        }
    }

    private static LivingEntity findAggroTarget(Mob mob) {        if (!(mob instanceof Enemy || mob instanceof NeutralMob)) {
            return null;
        }
        Player player = mob.level().getNearestPlayer(mob, AGGRO_RANGE);
        if (player == null || !player.isAlive() || player.isSpectator() || player.isCreative()) {
            return null;
        }
        return mob.canAttack(player) ? player : null;
    }
}
