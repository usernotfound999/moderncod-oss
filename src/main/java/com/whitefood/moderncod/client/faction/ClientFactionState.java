package com.whitefood.moderncod.client.faction;

import com.whitefood.moderncod.faction.domain.FactionSnapshot;

/** One instance per connection. A dimension transition invalidates the view but keeps the sequence. */
public final class ClientFactionState {
   private FactionSnapshot snapshot;
   private long lastSequence = -1;

   public void accept(FactionSnapshot next, String dimension) {
      if (next.sequence() <= lastSequence || !next.dimension().equals(dimension)) return;
      snapshot = next;
      lastSequence = next.sequence();
   }

   public FactionSnapshot current(String dimension) {
      return snapshot != null && snapshot.dimension().equals(dimension) ? snapshot : null;
   }

   public void resetView() {
      snapshot = null;
   }
}
