package com.whitefood.moderncod.networking.data;

import com.whitefood.moderncod.faction.domain.FactionId;

public class GenericKillMessageData {
   private final String killerName;
   private final String deadName;
   private final String weaponId;
   private final boolean isHeadKill;
   private final FactionId killerTeam;
   private final FactionId deadTeam;

   public GenericKillMessageData(String killerName, String deadName, String weaponId, boolean isHeadKill, FactionId killerTeam, FactionId deadTeam) {
      this.killerName = killerName;
      this.deadName = deadName;
      this.weaponId = weaponId;
      this.isHeadKill = isHeadKill;
      this.killerTeam = killerTeam;
      this.deadTeam = deadTeam;
   }

   public String getKillerName() {
      return this.killerName;
   }

   public String getDeadName() {
      return this.deadName;
   }

   public String getWeaponId() {
      return this.weaponId;
   }

   public boolean isHeadKill() {
      return this.isHeadKill;
   }

   public FactionId getKillerTeam() {
      return this.killerTeam;
   }

   public FactionId getDeadTeam() {
      return this.deadTeam;
   }
}
