package com.whitefood.moderncod.faction.domain;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Counts are global. The member map only covers the viewer's tracked players in this dimension. */
public record FactionSnapshot(long sequence, String dimension, int capacity, int special, int tactical,
                              FactionPreference preference, FactionId faction, FactionMemberState state,
                              Map<UUID, FactionId> members) {
   public FactionSnapshot {
      members = Map.copyOf(members);
      int max = FactionAssignmentEngine.MAX_CAPACITY;
      if (capacity < 1 || capacity > max || special < 0 || tactical < 0 || special > max || tactical > max
         || members.size() > 2 * max || (state == FactionMemberState.ACTIVE) != (faction != null)) {
         throw new IllegalArgumentException("Invalid faction snapshot");
      }
   }

   public static FactionSnapshot create(FactionAssignmentEngine engine, UUID viewer, long sequence,
                                        String dimension, Iterable<UUID> tracked) {
      FactionRecord self = engine.record(viewer);
      FactionId faction = engine.activeFaction(viewer);
      Map<UUID, FactionId> members = new HashMap<>();
      if (faction != null) {
         for (UUID target : tracked) {
            FactionId other = engine.activeFaction(target);
            if (other != null) members.put(target, other);
         }
      }
      return new FactionSnapshot(sequence, dimension, engine.capacity(), engine.count(FactionId.SPECIAL_OPERATIONS),
         engine.count(FactionId.TACTICAL_CORE), self.preference(), faction, self.state(), members);
   }
}
