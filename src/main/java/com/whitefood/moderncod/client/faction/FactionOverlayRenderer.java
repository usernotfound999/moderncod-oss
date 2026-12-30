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
         float x = (1 + clip.x / clip.w) * gui.guiWidth() * 0.5F;
         float y = (1 - clip.y / clip.w) * gui.guiHeight() * 0.5F;
         var appearance = marker.appearance(pos.length());
         gui.pose().pushPose();
         try {
            gui.pose().translate(x, y, 0);
            gui.pose().scale(appearance.scale(), appearance.scale(), 1);
            if (marker != FactionMarker.ALLY_DOT) {
               gui.drawCenteredString(mc.font, target.getGameProfile().getName(), 0,
                  -mc.font.lineHeight - (marker == FactionMarker.ALLY_NAME ? 4 : 0), appearance.color());
            }
            if (marker != FactionMarker.ENEMY_NAME) {
               // Non-overlapping strips keep the translucent dot evenly shaded.
               gui.pose().translate(-0.5F, -0.5F, 0);
               gui.fill(-1, -2, 2, -1, appearance.color());
               gui.fill(-2, -1, 3, 2, appearance.color());
               gui.fill(-1, 2, 2, 3, appearance.color());
            }
         } finally {
            gui.pose().popPose();
         }
      }
   }
}
