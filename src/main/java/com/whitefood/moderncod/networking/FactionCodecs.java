package com.whitefood.moderncod.networking;

import com.whitefood.moderncod.faction.domain.*;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

public final class FactionCodecs {
   public static final int VERSION = 2;
   public static final StreamCodec<FriendlyByteBuf, FactionPreference> PREFERENCE = StreamCodec.of(
      (buf, preference) -> buf.writeUtf(preference.id(), 32), buf -> FactionPreference.parse(buf.readUtf(32)));
   public static final StreamCodec<FriendlyByteBuf, FactionSnapshot> SNAPSHOT =
      StreamCodec.of(FactionCodecs::encode, FactionCodecs::decode);

   private FactionCodecs() {}

   private static void encode(FriendlyByteBuf buf, FactionSnapshot data) {
      buf.writeVarInt(VERSION);
      buf.writeVarLong(data.sequence());
      buf.writeUtf(data.dimension(), 256);
      buf.writeVarInt(data.capacity());
      buf.writeVarInt(data.special());
      buf.writeVarInt(data.tactical());
      PREFERENCE.encode(buf, data.preference());
      buf.writeUtf(FactionId.encode(data.faction()), 32);
      buf.writeUtf(data.state().name(), 16);
      buf.writeVarInt(data.members().size());
      data.members().forEach((id, faction) -> {
         buf.writeUUID(id);
         buf.writeUtf(faction.id, 32);
      });
   }

   private static FactionSnapshot decode(FriendlyByteBuf buf) {
      if (buf.readVarInt() != VERSION) throw new IllegalArgumentException("Invalid faction protocol");
      long sequence = buf.readVarLong();
      String dimension = buf.readUtf(256);
      int capacity = buf.readVarInt();
      int special = buf.readVarInt();
      int tactical = buf.readVarInt();
      FactionPreference preference = PREFERENCE.decode(buf);
      FactionId faction = FactionId.decode(buf.readUtf(32));
      FactionMemberState state = FactionMemberState.valueOf(buf.readUtf(16));
      int size = buf.readVarInt();
      if (size < 0 || size > 2 * FactionAssignmentEngine.MAX_CAPACITY) {
         throw new IllegalArgumentException("Invalid faction roster size");
      }
      Map<UUID, FactionId> members = new HashMap<>();
      for (int i = 0; i < size; i++) {
         members.put(buf.readUUID(), FactionId.parse(buf.readUtf(32)));
      }
      return new FactionSnapshot(sequence, dimension, capacity, special, tactical, preference, faction, state, members);
   }
}
