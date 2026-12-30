package com.whitefood.moderncod.faction;

import com.whitefood.moderncod.faction.domain.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.saveddata.SavedData;

/** Only durable records are serialized. Online membership, timeouts and tracking are session-local. */
final class FactionSavedData extends SavedData {
   static final String KEY = "moderncod_factions";
   private static final int SCHEMA = 1;
   final FactionAssignmentEngine engine;

   static Factory<FactionSavedData> factory(int capacity) {
      return new Factory<>(() -> new FactionSavedData(capacity, List.of()),
         (tag, provider) -> load(capacity, tag), null);
   }

   private FactionSavedData(int capacity, List<FactionRecord> records) {
      // Some Android Java 21 runtimes omit jdk.random, which provides the default generator.
      engine = new FactionAssignmentEngine(capacity, new Random()::nextInt, records);
   }

   private static FactionSavedData load(int capacity, CompoundTag tag) {
      if (tag.getInt("Schema") != SCHEMA || !tag.contains("Players", Tag.TAG_LIST)) {
         throw new IllegalStateException("Unsupported moderncod_factions data");
      }
      List<FactionRecord> records = new ArrayList<>();
      ListTag players = tag.getList("Players", Tag.TAG_COMPOUND);
      for (int i = 0; i < players.size(); i++) {
         CompoundTag player = players.getCompound(i);
         records.add(new FactionRecord(player.getUUID("UUID"), player.getString("Name"),
            FactionPreference.parse(player.getString("Preference")), FactionId.decode(player.getString("Faction")),
            FactionAssignmentMode.valueOf(player.getString("Mode")), FactionMemberState.valueOf(player.getString("State")),
            player.getLong("LastSeen"), player.getLong("Sequence")));
      }
      return new FactionSavedData(capacity, records);
   }

   @Override
   public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
      tag.putInt("Schema", SCHEMA);
      ListTag players = new ListTag();
      for (FactionRecord record : engine.records()) {
         CompoundTag player = new CompoundTag();
         player.putUUID("UUID", record.uuid());
         player.putString("Name", record.name());
         player.putString("Preference", record.preference().id());
         player.putString("Faction", FactionId.encode(record.savedFaction()));
         player.putString("Mode", record.mode().name());
         player.putString("State", record.state().name());
         player.putLong("LastSeen", record.lastSeen());
         player.putLong("Sequence", record.sequence());
         players.add(player);
      }
      tag.put("Players", players);
      return tag;
   }
}
