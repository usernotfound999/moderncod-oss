package com.whitefood.moderncod.gameroom.goal;

import com.whitefood.moderncod.gameroom.base.GameModeType;
import com.whitefood.moderncod.gameroom.base.GameRoom;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public class SoloKillGoal implements GameGoal {
   private static final int REQUIRED_KILLS = 10;
   private final Map<UUID, Integer> playerKills = new HashMap<>();

   public SoloKillGoal() {
   }

   @Override
   public boolean isCompatibleWith(GameModeType mode) {
      return mode == GameModeType.SOLO;
   }

   @Override
   public MutableComponent getSummary() {
      return Component.translatable("goal.moderncod.solo",
         Component.literal(Integer.toString(REQUIRED_KILLS)).withStyle(ChatFormatting.RED));
   }

   @Override
   public Component getDescription() {
      MutableComponent desc = this.getSummary();
      if (!this.playerKills.isEmpty()) {
         desc.append("\n\n").append(Component.translatable("goal.moderncod.leaderboard").withStyle(ChatFormatting.YELLOW));
         this.playerKills
            .entrySet()
            .stream()
            .sorted(Entry.<UUID, Integer>comparingByValue().reversed())
            .forEach(
               entry -> {
                  ServerPlayer player = ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayer(entry.getKey());
                  if (player != null) {
                     desc.append("\n").append(
                        Component.translatable("goal.moderncod.entry", player.getName(), entry.getValue())
                           .withStyle(Style.EMPTY.withColor(this.getColorByRank(entry.getValue())))
                     );
                  }
               }
            );
      }

      return desc;
   }

   private TextColor getColorByRank(int kills) {
      if (kills >= REQUIRED_KILLS) {
         return TextColor.fromRgb(16733525);
      } else if (kills >= 8) {
         return TextColor.fromRgb(16755200);
      } else {
         return kills >= 5 ? TextColor.fromRgb(16777045) : TextColor.fromRgb(5635925);
      }
   }

   @Override
   public boolean isCompleted(GameRoom room) {
      return this.playerKills.values().stream().anyMatch(kills -> kills >= REQUIRED_KILLS);
   }

   @Override
   public void onPlayerKill(ServerPlayer killer, ServerPlayer victim, GameRoom room) {
      UUID killerId = killer.getUUID();
      this.playerKills.put(killerId, this.playerKills.getOrDefault(killerId, 0) + 1);
      int currentKills = this.playerKills.get(killerId);
      Component count = Component.translatable("message.moderncod.kill_count", currentKills)
         .withStyle(Style.EMPTY.withColor(this.getColorByRank(currentKills)));
      MutableComponent message = Component.translatable("goal.moderncod.kill", killer.getName(), victim.getName(), count);
      if (currentKills >= REQUIRED_KILLS) {
         message.append("\n")
            .append(
               Component.translatable("message.moderncod.room.player_won", killer.getName())
                  .withStyle(ChatFormatting.RED, ChatFormatting.BOLD)
            );
      }

      room.broadcastMessage(message);
   }

   @Override
   public void onTick(GameRoom room) {
      if (room.getTickCount() % 600 == 0) {
         room.broadcastMessage(this.getDescription());
      }
   }

   @Override
   public void onGameStart(GameRoom room) {
      this.playerKills.clear();
   }

   @Override
   public UUID getWinningPlayer(GameRoom room) {
      return this.playerKills.entrySet().stream().filter(entry -> entry.getValue() >= REQUIRED_KILLS).map(Entry::getKey).findFirst().orElse(null);
   }
}
