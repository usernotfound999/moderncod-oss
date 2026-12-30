package com.whitefood.moderncod.gameroom.client;

import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.gameroom.manager.TeamManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = ModernCodMod.MODID, value = Dist.CLIENT)
public class TeamPlayerNameRenderer {
   private static final Component TEAM_MARKER = Component.literal("▲ ").withStyle(ChatFormatting.GREEN);
   private static TeamManager teamManager;

   private TeamPlayerNameRenderer() {
   }

   public static void setTeamManager(TeamManager manager) {
      teamManager = manager;
   }

   @SubscribeEvent
   public static void onRenderNameTag(RenderNameTagEvent event) {
      if (teamManager == null || event.canRender().isFalse() || !(event.getEntity() instanceof Player targetPlayer)) {
         return;
      }
      Player localPlayer = Minecraft.getInstance().player;
      if (localPlayer == null || targetPlayer == localPlayer) {
         return;
      }
      String localTeam = teamManager.getPlayerTeam(localPlayer.getUUID());
      if (localTeam == null) {
         return;
      }
      String targetTeam = teamManager.getPlayerTeam(targetPlayer.getUUID());
      if (localTeam.equals(targetTeam)) {
         // Let vanilla apply visibility, distance and scoreboard rules to the marker and name together.
         event.setContent(Component.empty().append(TEAM_MARKER).append(event.getContent()));
      } else if (targetTeam == null || getRoomFromTeamName(localTeam).equals(getRoomFromTeamName(targetTeam))) {
         event.setCanRender(TriState.FALSE);
      }
   }

   private static String getRoomFromTeamName(String teamName) {
      int last = teamName.length() - 1;
      return last >= 0 && Character.isLetter(teamName.charAt(last)) ? teamName.substring(0, last) : teamName;
   }
}
