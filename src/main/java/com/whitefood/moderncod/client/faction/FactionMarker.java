package com.whitefood.moderncod.client.faction;

import com.whitefood.moderncod.faction.domain.FactionId;

/** Each viewer sees their own side in blue, independent of either faction's ID. */
public enum FactionMarker {
   HIDDEN, ALLY_DOT, ALLY_NAME, ENEMY_NAME;

   public record Appearance(float scale, int color) {}

   /** Halfway between the near and far limits at 16 blocks. Keep distant labels readable. */
   public Appearance appearance(double distance) {
      float proximity = (float)(16.0 / (16.0 + distance));
      float scale = 0.6F + 0.8F * proximity;
      int alpha = Math.round(96 + 136 * proximity);
      int rgb = this == ENEMY_NAME ? 0xFF5353 : 0x4BAAFF;
      return new Appearance(scale, (alpha << 24) | rgb);
   }

   public static FactionMarker select(FactionId viewer, FactionId target, boolean aimedAndVisible) {
      if (viewer == null || target == null) return HIDDEN;
      if (viewer == target) return aimedAndVisible ? ALLY_NAME : ALLY_DOT;
      return aimedAndVisible ? ENEMY_NAME : HIDDEN;
   }
}
