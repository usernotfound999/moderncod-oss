package com.whitefood.moderncod.gameroom.base;

import net.minecraft.network.chat.Component;

public class GameConfigurationException extends Exception {
   private final Component errorMessage;

   public GameConfigurationException(Component message) {
      this.errorMessage = message;
   }

   @Override
   public String getMessage() {
      return this.errorMessage.getString();
   }

   public Component getErrorMessage() {
      return this.errorMessage;
   }
}
