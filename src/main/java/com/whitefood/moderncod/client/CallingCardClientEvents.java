package com.whitefood.moderncod.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

/**
 * Clears client-side calling-card state when a network connection ends. The same client can then
 * connect to another server without showing textures or pending hashes from the previous world.
 */
@EventBusSubscriber(modid = "moderncod", value = Dist.CLIENT)
public final class CallingCardClientEvents {
   private CallingCardClientEvents() {
   }

   @SubscribeEvent
   public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
      ClientImageDataManager.clear();
      CallingCardTextures.clear();
      CallingCardLibrary.invalidate();
   }
}
