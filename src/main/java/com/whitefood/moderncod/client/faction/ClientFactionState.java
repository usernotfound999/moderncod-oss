package com.whitefood.moderncod.client.faction;

import com.whitefood.moderncod.faction.domain.FactionPreference;
import com.whitefood.moderncod.faction.domain.FactionSnapshot;

/** One instance per connection. A dimension transition invalidates the view but keeps the sequence. */
public final class ClientFactionState {
   private FactionSnapshot snapshot;
   private long lastSequence = -1;
   private FactionPreference submitted;

   public void accept(FactionSnapshot next, String dimension) {
      if (next.sequence() <= lastSequence || !next.dimension().equals(dimension)) return;
      snapshot = next;
      lastSequence = next.sequence();
   }

   public FactionSnapshot current(String dimension) {
      return snapshot != null && snapshot.dimension().equals(dimension) ? snapshot : null;
   }

   /** Synchronize once per connection or local change, including an explicit NONE. */
   public boolean shouldSubmit(FactionPreference local) {
      if (snapshot == null || local == submitted) return false;
      submitted = local;
      return local != null;
   }

   public void resetView() {
      snapshot = null;
   }
}
