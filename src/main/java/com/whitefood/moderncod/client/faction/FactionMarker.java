package com.whitefood.moderncod.client.faction;

import com.whitefood.moderncod.faction.domain.FactionId;

/** Each viewer sees their own side in blue, independent of either faction's ID. */
public enum FactionMarker {
   HIDDEN, ALLY_DOT, ALLY_NAME, ENEMY_NAME;

   public static FactionMarker select(FactionId viewer, FactionId target, boolean aimedAndVisible) {
      if (viewer == null || target == null) return HIDDEN;
      if (viewer == target) return aimedAndVisible ? ALLY_NAME : ALLY_DOT;
      return aimedAndVisible ? ENEMY_NAME : HIDDEN;
   }
}
