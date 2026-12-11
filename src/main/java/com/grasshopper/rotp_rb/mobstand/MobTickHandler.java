package com.grasshopper.rotp_rb.mobstand;

import com.grasshopper.rotp_rb.RipplesAddon;

import net.minecraft.world.entity.Mob;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * The only place the mob Stand / flow AIs are ticked in this mod. Echoes used to do this from
 * its Cheap Trick handler; rotp_rb must be able to run on its own too.
 */
@EventBusSubscriber(modid = RipplesAddon.MOD_ID)
public final class MobTickHandler {

    private MobTickHandler() {}

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) {
            return;
        }
        MobStandAi.tick(mob);
        MobFlowAi.tick(mob);
    }
}
