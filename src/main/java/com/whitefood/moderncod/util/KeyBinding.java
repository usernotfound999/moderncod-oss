package com.whitefood.moderncod.util;

import com.whitefood.moderncod.ModernCodMod;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = ModernCodMod.MODID, value = Dist.CLIENT)
public class KeyBinding {
   private static final String CATEGORY = "key.categories.moderncod";
   public static final KeyMapping WHEEL_MENU_KEY = new KeyMapping("key.moderncod.wheel_menu", 52, CATEGORY);
   public static final KeyMapping SLIDE_KEY = new KeyMapping("key.moderncod.slide", 67, CATEGORY);
   public static final KeyMapping FPS_MENU_KEY = new KeyMapping("key.moderncod.fps_menu", 66, CATEGORY);

   public KeyBinding() {
   }

   @SubscribeEvent
   public static void registerKeys(RegisterKeyMappingsEvent event) {
      event.register(WHEEL_MENU_KEY);
      event.register(SLIDE_KEY);
      event.register(FPS_MENU_KEY);
   }
}
