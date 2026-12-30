package com.whitefood.moderncod.faction;

import com.whitefood.moderncod.faction.domain.*;
import com.whitefood.moderncod.networking.FactionCodecs;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Run with the Minecraft 1.21.1 Mojmap and library classpath. Does not boot a world or load the mod.
 * On JDK 21, also run with {@code --limit-modules java.se,jdk.unsupported} to simulate
 * Android runtimes that omit {@code jdk.random}.
 */
public final class CheckFactionIO {
   private static void check(boolean ok, String message) {
      if (!ok) throw new AssertionError(message);
   }

   private static void roundTrip(FactionSnapshot snapshot) {
      var buf = new FriendlyByteBuf(Unpooled.buffer());
      try {
         FactionCodecs.SNAPSHOT.encode(buf, snapshot);
         check(snapshot.equals(FactionCodecs.SNAPSHOT.decode(buf)) && !buf.isReadable(), "snapshot " + snapshot.state());
      } finally {
         buf.release();
      }
   }

   public static void main(String[] args) {
      var factory = FactionSavedData.factory(32);
      var data = factory.constructor().get();
      var players = new ArrayList<UUID>();
      for (int i = 0; i < 65; i++) {
         UUID id = new UUID(0, i);
         data.engine.login(id, "Player" + i, i, i);
         players.add(id);
         var p = FactionPreference.values()[i % 3];
         roundTrip(FactionSnapshot.create(data.engine, id, i, "minecraft:overworld", players));
         data.engine.prefer(id, p);
         roundTrip(FactionSnapshot.create(data.engine, id, i + 1, "minecraft:overworld", players));
      }
      UUID first = players.getFirst();
      UUID second = players.get(1);
      check(data.engine.record(players.getLast()).state() == FactionMemberState.QUEUED, "capacity");
      data.engine.manage(first, FactionAssignmentMode.FORCED, data.engine.activeFaction(first));
      data.engine.manage(second, FactionAssignmentMode.SUSPENDED, null);
      roundTrip(FactionSnapshot.create(data.engine, second, 100, "minecraft:the_nether", players));
      var saved = data.save(new CompoundTag(), null);
      var restored = FactionSavedData.factory(6).deserializer().apply(saved, null);
      check(restored.engine.capacity() == 6, "current server capacity");
      for (var record : data.engine.records()) {
         check(record.equals(restored.engine.record(record.uuid())), "NBT record");
         check(restored.engine.activeFaction(record.uuid()) == null, "no offline slots");
      }
      var buf = new FriendlyByteBuf(Unpooled.buffer());
      try {
         buf.writeUtf("invalid");
         try {
            FactionCodecs.PREFERENCE.decode(buf);
            throw new AssertionError("invalid preference accepted");
         } catch (IllegalArgumentException expected) {
            check(!buf.isReadable(), "preference length");
         }
         buf.writeVarInt(1);
         try {
            FactionCodecs.SNAPSHOT.decode(buf);
            throw new AssertionError("old version accepted");
         } catch (IllegalArgumentException expected) {
            check(!buf.isReadable(), "version mismatch");
         }
      } finally {
         buf.release();
      }
      System.out.println("OK: protocol v2, 0–64 members, all states, invalid input and 65 NBT records");
   }
}
