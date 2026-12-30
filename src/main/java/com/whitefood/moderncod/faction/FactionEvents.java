package com.whitefood.moderncod.faction;

import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.config.FactionConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

@EventBusSubscriber(modid = ModernCodMod.MODID)
public final class FactionEvents {
   private FactionEvents() {}

   @SubscribeEvent
   public static void start(ServerStartedEvent event) {
      FactionManager.get(event.getServer());
   }

   @SubscribeEvent
   public static void stop(ServerStoppedEvent event) {
      FactionManager.stop(event.getServer());
   }

   @SubscribeEvent
   public static void configChanged(ModConfigEvent.Reloading event) {
      if (event.getConfig().getSpec() != FactionConfig.SPEC) return;
      MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
      if (server != null) {
         server.execute(() -> FactionManager.get(server).resize(FactionConfig.capacity()));
      }
   }

   @SubscribeEvent
   public static void login(PlayerEvent.PlayerLoggedInEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) FactionManager.get(player.serverLevel().getServer()).login(player);
   }

   @SubscribeEvent
   public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) FactionManager.get(player.serverLevel().getServer()).logout(player.getUUID());
   }

   @SubscribeEvent
   public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) FactionManager.get(player.serverLevel().getServer()).refresh(player.getUUID());
   }

   @SubscribeEvent
   public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) FactionManager.get(player.serverLevel().getServer()).refresh(player.getUUID());
   }

   @SubscribeEvent
   public static void startTracking(PlayerEvent.StartTracking event) {
      if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target) {
         FactionManager.get(viewer.serverLevel().getServer()).track(viewer.getUUID(), target.getUUID(), true);
      }
   }

   @SubscribeEvent
   public static void stopTracking(PlayerEvent.StopTracking event) {
      if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target) {
         FactionManager.get(viewer.serverLevel().getServer()).track(viewer.getUUID(), target.getUUID(), false);
      }
   }

   @SubscribeEvent
   public static void tick(ServerTickEvent.Post event) {
      FactionManager.get(event.getServer()).endTick();
   }
}
