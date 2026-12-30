package com.whitefood.moderncod.faction.domain;

public enum FactionId {
   SPECIAL_OPERATIONS("special_operations", "faction.moderncod.special_operations"),
   TACTICAL_CORE("tactical_core", "faction.moderncod.tactical_core");

   public final String id;
   public final String translationKey;

   FactionId(String id, String translationKey) {
      this.id = id;
      this.translationKey = translationKey;
   }

   public static FactionId parse(String id) {
      for (FactionId faction : values()) {
         if (faction.id.equals(id)) return faction;
      }
      throw new IllegalArgumentException("Unknown faction: " + id);
   }

   public static String encode(FactionId faction) {
      return faction == null ? "" : faction.id;
   }

   public static FactionId decode(String id) {
      return id.isEmpty() ? null : parse(id);
   }
}
