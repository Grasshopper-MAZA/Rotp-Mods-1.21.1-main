package com.grasshopper.rotp_rb.client;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.world.entity.Entity;

/**
 * Client-side set of entity UUIDs that have Stand potential, kept up to date by
 * {@code StandPotentialSyncPayload}.
 */
public final class ClientStandPotential {

    private static final Set<UUID> POTENTIAL = ConcurrentHashMap.newKeySet();

    private ClientStandPotential() {}

    public static void set(UUID entityId, boolean potential) {
        if (potential) {
            POTENTIAL.add(entityId);
        } else {
            POTENTIAL.remove(entityId);
        }
    }

    public static boolean isPotential(Entity entity) {
        return entity != null && POTENTIAL.contains(entity.getUUID());
    }

    public static void clear() {
        POTENTIAL.clear();
    }
}
