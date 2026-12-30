package com.whitefood.moderncod.networking.packet;

import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.client.faction.ClientFactionEvents;
import com.whitefood.moderncod.faction.domain.FactionSnapshot;
import com.whitefood.moderncod.networking.FactionCodecs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record S2CFactionSnapshotPacket(FactionSnapshot snapshot) implements CustomPacketPayload {
   public static final Type<S2CFactionSnapshotPacket> TYPE = new Type<>(
      ResourceLocation.fromNamespaceAndPath(ModernCodMod.MODID, "faction_snapshot"));
   public static final StreamCodec<FriendlyByteBuf, S2CFactionSnapshotPacket> STREAM_CODEC =
      FactionCodecs.SNAPSHOT.map(S2CFactionSnapshotPacket::new, S2CFactionSnapshotPacket::snapshot);

   @Override
   public Type<S2CFactionSnapshotPacket> type() {
      return TYPE;
   }

   public static void handle(S2CFactionSnapshotPacket packet, IPayloadContext context) {
      ClientFactionEvents.receive(context.connection(), packet.snapshot);
   }
}
