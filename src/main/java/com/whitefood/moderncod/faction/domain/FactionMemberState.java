package com.whitefood.moderncod.faction.domain;

public enum FactionMemberState {
   PENDING("faction.moderncod.pending"),
   ACTIVE("faction.moderncod.active"),
   QUEUED("faction.moderncod.queued"),
   SUSPENDED("faction.moderncod.suspended");

   public final String translationKey;

   FactionMemberState(String translationKey) {
      this.translationKey = translationKey;
   }
}
