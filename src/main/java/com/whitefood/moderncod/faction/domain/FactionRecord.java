package com.whitefood.moderncod.faction.domain;

import java.util.UUID;

/** The saved faction is the last assignment (or forced target). Only an online ACTIVE player owns a slot. */
public record FactionRecord(UUID uuid, String name, FactionPreference preference, FactionId savedFaction,
                            FactionAssignmentMode mode, FactionMemberState state, long lastSeen, long sequence) {
   public FactionRecord {
      if ((state == FactionMemberState.ACTIVE || mode == FactionAssignmentMode.FORCED) && savedFaction == null
         || (mode == FactionAssignmentMode.SUSPENDED) != (state == FactionMemberState.SUSPENDED)
         || state == FactionMemberState.SUSPENDED && savedFaction != null) {
         throw new IllegalArgumentException("Invalid faction record for " + uuid);
      }
   }

   FactionRecord assigned(FactionId faction, FactionAssignmentMode mode, FactionMemberState state, long sequence) {
      return new FactionRecord(uuid, name, preference, faction, mode, state, lastSeen, sequence);
   }
}
