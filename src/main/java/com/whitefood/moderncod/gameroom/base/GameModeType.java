package com.whitefood.moderncod.gameroom.base;

import net.minecraft.network.chat.Component;

public enum GameModeType {
   TEAM,
   SOLO;

   public Component getDisplayName() {
      return switch (this) {
         case TEAM -> Component.translatable("gamemode.moderncod.team");
         case SOLO -> Component.translatable("gamemode.moderncod.solo");
      };
   }
}
