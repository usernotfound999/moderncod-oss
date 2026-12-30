package com.whitefood.moderncod.client.faction;

import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.faction.domain.FactionMemberState;
import com.whitefood.moderncod.faction.domain.FactionSnapshot;
import com.whitefood.moderncod.util.KeyBinding;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = ModernCodMod.MODID, value = Dist.CLIENT)
public final class ClientFactionEvents {
   private static ClientFactionState state = new ClientFactionState();

   private ClientFactionEvents() {}

   public static void receive(Connection connection, FactionSnapshot snapshot) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.getConnection() != null && mc.getConnection().getConnection() == connection && mc.level != null) {
         boolean initial = current() == null;
         state.accept(snapshot, mc.level.dimension().location().toString());
         if (initial && current() == snapshot && snapshot.state() == FactionMemberState.PENDING && mc.player != null) {
            mc.player.displayClientMessage(Component.translatable("gui.moderncod.faction.prompt",
               KeyBinding.FPS_MENU_KEY.getTranslatedKeyMessage()), true);
         }
      }
   }

   public static FactionSnapshot current() {
      var level = Minecraft.getInstance().level;
      return level == null ? null : state.current(level.dimension().location().toString());
   }

   @SubscribeEvent
   public static void login(ClientPlayerNetworkEvent.LoggingIn event) {
      state = new ClientFactionState();
   }

   @SubscribeEvent
   public static void respawn(ClientPlayerNetworkEvent.Clone event) {
      state.resetView();
   }

   @SubscribeEvent
   public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
      state = new ClientFactionState();
   }
}
