package com.grasshopper.rotp_rb.mobstand;

import java.util.Optional;

import com.github.standobyte.jojo.mechanics.standarrow.StandArrowItem;
import com.github.standobyte.jojo.mechanics.standdisc.StandDiscItem;
import com.github.standobyte.jojo.powersystem.PowerClass;
import com.github.standobyte.jojo.powersystem.standpower.StandInstance;
import com.github.standobyte.jojo.powersystem.standpower.StandPower;
import com.github.standobyte.jojo.powersystem.standpower.StandUtil;
import com.grasshopper.rotp_rb.RipplesAddon;
import com.grasshopper.rotp_rb.config.MobConfig;
import com.grasshopper.rotp_rb.network.StandPotentialSyncPayload;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The ways a mob gets a Stand outside the command, and the Stand-potential bookkeeping.
 * <ul>
 * <li>right-clicking a mob with a Stand disc (the disc's own {@code use} only ever looks at the
 * player holding it),</li>
 * <li>the natural awakening roll when a mob spawns, and the potential roll that makes a mob (or
 * a player) tremble and draws the Living Arrow,</li>
 * <li>archaeology: the Living Arrow replaces the vanilla Stand Arrow in a brushed suspicious
 * block, and comes in a small stack because the manga found several arrows at once.</li>
 * </ul>
 */
@EventBusSubscriber(modid = RipplesAddon.MOD_ID)
public class MobStandInteractions {

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof Mob mob) || event.getLevel().isClientSide()) {
            return;
        }
        if (!MobConfig.mobStandsEnabled()) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof StandDiscItem)) {
            return;
        }
        StandInstance instance = StandDiscItem.getStandInstance(stack);
        if (instance == null || !instance.standExists()) {
            return;
        }

        StandPower power = StandPower.get(mob);
        if (power == null) {
            power = PowerClass.STAND.attachGet(mob);
        }
        if (power == null) {
            return;
        }
        Optional<StandInstance> previous = power.getStandInstance();
        power.setStandInstance(Optional.of(instance.copy()));
        stack.shrink(1);
        if (previous.isPresent() && previous.get().standExists()) {
            ItemStack dropped = StandDiscItem.withStand(previous.get());
            mob.spawnAtLocation(dropped);
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    /**
     * Any mob that has a Stand fights back when someone hits it - including passive animals and
     * neutral creatures. Vanilla only gives neutral mobs a target, so the attacker is copied
     * onto the victim here; the TARGET is then what MobStandAi summons and attacks for.
     */
    @SubscribeEvent
    public static void onMobHurt(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) {
            return;
        }
        if (!MobConfig.mobStandsEnabled() || !MobConfig.mobStandAi()) {
            return;
        }
        StandPower power = StandPower.get(mob);
        if (power == null || !power.hasPower()) {
            return;
        }
        net.minecraft.world.entity.Entity attacker = event.getSource().getEntity();
        if (attacker instanceof com.github.standobyte.jojo.powersystem.standpower.entity.StandEntity stand) {
            attacker = stand.getUser();
        }
        if (attacker instanceof LivingEntity living && living != mob && living.isAlive()) {
            mob.setTarget(living);
            mob.setLastHurtByMob(living);
        }
    }

    /**
     * Every mob of every spawn kind (natural, spawn egg, command, spawner, chunk load) is
     * rolled once: first for a natural Stand awakening, then for Stand potential. The old
     * version only rolled natural spawns, so setting the chance to 100% still did nothing for
     * mobs placed with an egg or a command.
     */
    @SubscribeEvent
    public static void onEntityJoin(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob)) {
            return;
        }
        if (!MobConfig.mobStandsEnabled()) {
            return;
        }
        rollMobStand(mob);
        StandPotential.ensureMobRolled(mob);
    }

    private static void rollMobStand(Mob mob) {
        net.minecraft.nbt.CompoundTag data = mob.getPersistentData();
        String key = "rotp_echoes_stand_roll";
        if (data.getBoolean(key)) {
            return;
        }
        data.putBoolean(key, true);
        double chance = MobConfig.mobSpawnAwakenChance();
        if (chance > 0.0D && mob.getRandom().nextDouble() < chance
                && MobStandSupport.canReceiveStand(mob)) {
            MobStandSupport.awaken(mob);
            return;
        }
        // No Stand this time: maybe a flow power instead (Hamon / Spin / Vampirism for undead).
        double flowChance = MobConfig.mobFlowChance();
        if (flowChance > 0.0D && mob.getRandom().nextDouble() < flowChance
                && MobStandSupport.canReceiveStand(mob)) {
            MobFlowSupport.tryAwaken(mob);
        }
    }

    /**
     * Left-click with the Living Arrow in hand: stab the target and awaken it. Swinging the
     * arrow always costs a point of durability, whether or not the target can still awaken.
     */
    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            StandPotential.ensurePlayerRolled(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.isWasDeath() && event.getEntity() instanceof ServerPlayer player) {
            StandPotential.copyAcrossDeath(event.getOriginal(), player);
            StandPotential.ensurePlayerRolled(player);
        }
    }

    /** Late joiners need the potential flags of everything they start tracking. */
    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer tracker
                && event.getTarget() instanceof LivingEntity target
                && StandPotential.isPotential(target)) {
            PacketDistributor.sendToPlayer(tracker,
                    new StandPotentialSyncPayload(target.getUUID(), true));
        }
    }

    /** Clears a player's potential as soon as they get a Stand some other way. */
    @SubscribeEvent
    public static void onPlayerTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 100 == 0
                && StandPotential.isPotential(player) && StandUtil.isEntityStandUser(player)) {
            StandPotential.consume(player);
        }
    }

    /**
     * Archaeology. Runs after RotP has already decided a suspicious block gives a Stand Arrow;
     * with the configured chance that arrow is swapped for a small stack of Living Arrows.
     */
}
