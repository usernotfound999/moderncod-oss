package com.whitefood.moderncod.config;

import com.whitefood.moderncod.faction.domain.FactionAssignmentEngine;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class FactionConfig {
   public static final ModConfigSpec SPEC;
   private static final ModConfigSpec.IntValue CAPACITY;

   static {
      ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
      builder.translation("moderncod.configuration.factions").push("factions");
      CAPACITY = builder.comment("Maximum online players per faction. Existing members keep their slots when lowered.")
         .translation("moderncod.configuration.maxPlayersPerFaction")
         .defineInRange("maxPlayersPerFaction", 6, 1, FactionAssignmentEngine.MAX_CAPACITY);
      builder.pop();
      SPEC = builder.build();
   }

   private FactionConfig() {}

   public static int capacity() {
      return CAPACITY.get();
   }
}
