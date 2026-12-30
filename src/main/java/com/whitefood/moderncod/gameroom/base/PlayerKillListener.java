package com.whitefood.moderncod.gameroom.base;

import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.faction.FactionManager;
import com.whitefood.moderncod.gameroom.manager.GameRoomManager;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = ModernCodMod.MODID)
public class PlayerKillListener {
   public PlayerKillListener() {
   }

   @SubscribeEvent
   public static void onPlayerDeath(LivingDeathEvent event) {
      if (!(event.getEntity() instanceof ServerPlayer victim) || !(event.getSource().getEntity() instanceof ServerPlayer killer)) return;
      UUID killerId = killer.getUUID();
      UUID victimId = victim.getUUID();
      ServerLevel level = killer.serverLevel();
      if (killerId.equals(victimId) || level != victim.serverLevel()) return;
      var factions = FactionManager.get(level.getServer());
      if (factions.getFaction(killerId) == null || factions.getFaction(victimId) == null) return;
      for (GameRoom room : GameRoomManager.getForLevel(level).getAllRooms()) {
         if (!room.isRunning() || !room.getPlayerUUIDs().contains(killerId) || !room.getPlayerUUIDs().contains(victimId)) continue;
         if (room.getGoal() != null) room.getGoal().onPlayerKill(killer, victim, room);
         return;
      }
   }
}
