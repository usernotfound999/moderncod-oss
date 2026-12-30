package com.whitefood.moderncod.client.faction;

import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.faction.domain.FactionSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;
import org.joml.Matrix4f;
import org.joml.Vector4f;

@EventBusSubscriber(modid = ModernCodMod.MODID, value = Dist.CLIENT)
public final class FactionOverlayRenderer {
   private static final int BLUE = 0xFF4BAAFF;
   private static final int RED = 0xFFFF5353;
   private static final Matrix4f VIEW_PROJECTION = new Matrix4f();
   private static boolean frameReady;
   private static float partialTick;

   private FactionOverlayRenderer() {}

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public static void hideVanillaNames(RenderNameTagEvent event) {
      // Suppress names even while waiting for the first snapshot.
      if (event.getEntity() instanceof Player target && target != Minecraft.getInstance().player) {
         event.setCanRender(TriState.FALSE);
      }
   }

   @SubscribeEvent
   public static void captureWorld(RenderLevelStageEvent event) {
      if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
      VIEW_PROJECTION.set(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
      partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
      frameReady = true;
   }

   @SubscribeEvent
   public static void draw(RenderGuiEvent.Post event) {
      if (!frameReady) return;
      frameReady = false;
      Minecraft mc = Minecraft.getInstance();
      FactionSnapshot data = ClientFactionEvents.current();
      if (mc.level == null || mc.player == null || mc.options.hideGui || mc.player.isSpectator()
         || data == null || data.faction() == null || data.members().isEmpty()) return;
      var camera = mc.gameRenderer.getMainCamera();
      if (camera.getEntity() != mc.player) return;
      Player aimed = AimTargetResolver.resolve(mc.level, camera, VIEW_PROJECTION, partialTick);
      GuiGraphics gui = event.getGuiGraphics();
      for (Player target : mc.level.players()) {
         if (target == mc.player || !target.isAlive() || target.isInvisible() || target.isSpectator()) continue;
         FactionMarker marker = FactionMarker.select(data.faction(), data.members().get(target.getUUID()), target == aimed);
         if (marker == FactionMarker.HIDDEN) continue;
         Vec3 attachment = target.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, target.getViewYRot(partialTick));
         if (attachment == null) continue;
         Vec3 pos = target.getPosition(partialTick).add(attachment).add(0, 0.25, 0).subtract(camera.getPosition());
         Vector4f clip = VIEW_PROJECTION.transform(new Vector4f((float)pos.x, (float)pos.y, (float)pos.z, 1));
         if (clip.w <= 0 || Math.abs(clip.x) > clip.w || Math.abs(clip.y) > clip.w || Math.abs(clip.z) > clip.w) continue;
         int x = Math.round((1 + clip.x / clip.w) * gui.guiWidth() * 0.5F);
         int y = Math.round((1 - clip.y / clip.w) * gui.guiHeight() * 0.5F);
         // GUI coordinates are independent of world depth, so only the friendly dot survives occlusion.
         if (marker != FactionMarker.ENEMY_NAME) {
            gui.fill(x - 2, y - 1, x + 3, y + 2, BLUE);
            gui.fill(x - 1, y - 2, x + 2, y + 3, BLUE);
         }
         if (marker != FactionMarker.ALLY_DOT) {
            boolean ally = marker == FactionMarker.ALLY_NAME;
            gui.drawCenteredString(mc.font, target.getGameProfile().getName(), x,
               y - mc.font.lineHeight - (ally ? 4 : 0), ally ? BLUE : RED);
         }
      }
   }
}
