package com.grasshopper.rotp_rb.network;

import java.util.UUID;

import com.grasshopper.rotp_rb.RipplesAddon;
import com.grasshopper.rotp_rb.client.ClientStandPotential;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Tells clients "this entity has Stand potential" without putting a mob effect on it - an
 * effect on a player would show up in the inventory effect list no matter what {@code showIcon}
 * says.
 */
public record StandPotentialSyncPayload(UUID entityId, boolean potential) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<StandPotentialSyncPayload> TYPE =
            new CustomPacketPayload.Type<>(RipplesAddon.resLoc("stand_potential"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StandPotentialSyncPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public StandPotentialSyncPayload decode(RegistryFriendlyByteBuf buf) {
                    return new StandPotentialSyncPayload(buf.readUUID(), buf.readBoolean());
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, StandPotentialSyncPayload payload) {
                    buf.writeUUID(payload.entityId());
                    buf.writeBoolean(payload.potential());
                }
            };

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, STREAM_CODEC, StandPotentialSyncPayload::handle);
    }

    private static void handle(StandPotentialSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientStandPotential.set(payload.entityId(), payload.potential()));
    }
}
