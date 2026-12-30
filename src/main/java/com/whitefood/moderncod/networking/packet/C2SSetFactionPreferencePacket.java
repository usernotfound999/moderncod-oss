package com.whitefood.moderncod.networking.packet;

import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.faction.FactionManager;
import com.whitefood.moderncod.faction.domain.FactionPreference;
import com.whitefood.moderncod.networking.FactionCodecs;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record C2SSetFactionPreferencePacket(FactionPreference preference) implements CustomPacketPayload {
   public static final Type<C2SSetFactionPreferencePacket> TYPE = new Type<>(
      ResourceLocation.fromNamespaceAndPath(ModernCodMod.MODID, "faction_preference"));
   public static final StreamCodec<FriendlyByteBuf, C2SSetFactionPreferencePacket> STREAM_CODEC =
      FactionCodecs.PREFERENCE.map(C2SSetFactionPreferencePacket::new, C2SSetFactionPreferencePacket::preference);

   @Override
   public Type<C2SSetFactionPreferencePacket> type() {
      return TYPE;
   }

   public static void handle(C2SSetFactionPreferencePacket packet, IPayloadContext context) {
      // PayloadRegistrar dispatches to the main thread. The connection supplies the only player identity.
      if (context.player() instanceof ServerPlayer player) {
         FactionManager.get(player.serverLevel().getServer()).setPreference(player, packet.preference);
      }
   }
}
