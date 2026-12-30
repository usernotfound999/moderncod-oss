package com.whitefood.moderncod.faction.domain;

public enum FactionPreference {
   NONE(null), SPECIAL_OPERATIONS(FactionId.SPECIAL_OPERATIONS), TACTICAL_CORE(FactionId.TACTICAL_CORE);

   public final FactionId target;

   FactionPreference(FactionId target) {
      this.target = target;
   }

   public String id() {
      return target == null ? "none" : target.id;
   }

   public String translationKey() {
      return target == null ? "faction.moderncod.none" : target.translationKey;
   }

   public static FactionPreference parse(String id) {
      for (FactionPreference preference : values()) {
         if (preference.id().equals(id)) return preference;
      }
      throw new IllegalArgumentException("Unknown faction preference: " + id);
   }
}
