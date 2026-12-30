package com.whitefood.moderncod.gameroom.client.event;

import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.client.faction.ClientFactionEvents;
import com.whitefood.moderncod.gameroom.client.PlayerGameRoomGUI;
import com.whitefood.moderncod.gameroom.client.PlayerMainGUI;
import com.whitefood.moderncod.util.KeyBinding;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.InputEvent.Key;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = ModernCodMod.MODID, value = Dist.CLIENT)
public class KeyInputHandler {
   public KeyInputHandler() {
   }

   @SubscribeEvent
   public static void onKeyInput(Key event) {
      if (KeyBinding.FPS_MENU_KEY.consumeClick()) {
         Minecraft.getInstance().setScreen(ClientFactionEvents.needsChoice()
            ? new PlayerGameRoomGUI() : new PlayerMainGUI());
      }
   }
}
