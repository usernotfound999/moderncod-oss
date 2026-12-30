package com.whitefood.moderncod.client;

import com.whitefood.moderncod.ModernCodMod;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Queue;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderGuiEvent.Post;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = ModernCodMod.MODID, value = Dist.CLIENT)
public class ClientKillUIMessageHandler {
   private record KillMessage(UUID cardOwner, String name, Component text) {}
   private record KillStreak(UUID cardOwner, Component text) {}

   private static final Queue<KillMessage> messageQueue = new ArrayDeque<>();
   private static long displayUntil = 0L;
   private static KillMessage currentMessage;
   private static long animationStartTime = 0L;
   private static final long ANIMATION_DURATION = 500L;
   private static final int IMAGE_WIDTH = 128;
   private static final int IMAGE_HEIGHT = 32;
   private static final int PADDING = 10;
   private static final int TARGET_X_OFFSET = 20;
   private static KillStreak killStreakMessage;
   private static long killStreakMessageTime = 0L;
   private static boolean isKillStreakMessageActive = false;

   public ClientKillUIMessageHandler() {
   }

   public static void addMessages(String killerName, List<Component> messages) {
      UUID owner = cardOwner(killerName);
      for (Component msg : messages) {
         messageQueue.add(new KillMessage(owner, killerName, msg));
      }
   }

   public static void displayKillStreakMessage(int killStreak, String entityName) {
      killStreakMessage = new KillStreak(cardOwner(entityName), Component.translatable("message.moderncod.kill_count", killStreak));
      killStreakMessageTime = System.currentTimeMillis() + 3000L;
      isKillStreakMessageActive = false;
   }

   private static UUID cardOwner(String name) {
      // The connection's player list survives death and tracking changes. Resolve once when the
      // message arrives, but keep looking up the texture by UUID so late downloads still appear.
      var connection = Minecraft.getInstance().getConnection();
      var info = connection == null ? null : connection.getPlayerInfo(name);
      return info == null ? Util.NIL_UUID : info.getProfile().getId();
   }

   public static void clear() {
      messageQueue.clear();
      currentMessage = null;
      killStreakMessage = null;
      isKillStreakMessageActive = false;
   }

   @SubscribeEvent
   public static void onClientTick(ClientTickEvent.Post event) {
      if (event instanceof ClientTickEvent.Post) {
         tick();
      }
   }

   private static void tick() {
      if (currentMessage == null && !messageQueue.isEmpty()) {
         currentMessage = messageQueue.poll();
         animationStartTime = System.currentTimeMillis();
         displayUntil = System.currentTimeMillis() + 5000L;
      } else if (currentMessage != null && System.currentTimeMillis() > displayUntil) {
         currentMessage = null;
      }

      if (System.currentTimeMillis() > killStreakMessageTime) {
         isKillStreakMessageActive = false;
      }
   }

   @SubscribeEvent
   public static void onRenderGui(Post event) {
      render(event.getGuiGraphics());
   }

   @SubscribeEvent
   public static void onRenderGuiPre(Pre event) {
      if (isKillStreakMessageActive && event.getName().equals(VanillaGuiLayers.HOTBAR)) {
         event.setCanceled(true);
      }

      if (isKillStreakMessageActive && event.getName().equals(VanillaGuiLayers.EXPERIENCE_BAR)) {
         event.setCanceled(true);
      }

      if (isKillStreakMessageActive && event.getName().equals(VanillaGuiLayers.ARMOR_LEVEL)) {
         event.setCanceled(true);
      }
   }

   private static void render(GuiGraphics guiGraphics) {
      Minecraft mc = Minecraft.getInstance();
      Font font = mc.font;
      int screenWidth = mc.getWindow().getGuiScaledWidth();
      int screenHeight = mc.getWindow().getGuiScaledHeight();
      long currentTime = System.currentTimeMillis();
      int targetX = screenWidth - 128 - 20;
      if (currentMessage != null) {
         if (currentTime - animationStartTime < 500L) {
            float animationProgress = (float)(currentTime - animationStartTime) / 500.0F;
            float easedProgress = easeOutCubic(animationProgress);
            int startX = screenWidth;
            int distance = targetX - startX;
            int currentX = startX + (int)(distance * easedProgress);
            renderElements(guiGraphics, font, currentX, screenHeight / 4, targetX);
         } else if (displayUntil - currentTime < 500L) {
            float animationProgress = (float)(displayUntil - currentTime) / 500.0F;
            float easedProgress = easeInCubic(animationProgress);
            int endX = screenWidth;
            int distance = endX - targetX;
            int currentX = targetX + (int)(distance * (1.0F - easedProgress));
            renderElements(guiGraphics, font, currentX, screenHeight / 4, targetX);
         } else {
            renderElements(guiGraphics, font, targetX, screenHeight / 4, targetX);
         }
      }

      if (killStreakMessage != null && currentTime < killStreakMessageTime) {
         float scale = 0.6F;
         int scaledImageWidth = (int)(128.0F * scale);
         int scaledImageHeight = (int)(32.0F * scale);
         int totalHeight = 9 * 2 + 2 + scaledImageHeight;
         int startY = screenHeight - totalHeight - 10;
         int messageX = (screenWidth - font.width(killStreakMessage.text())) / 2;
         renderKillStreakMessage(guiGraphics, font, messageX, startY, scale);
      }
   }

   private static void renderKillStreakMessage(GuiGraphics guiGraphics, Font font, int x, int y, float scale) {
      Minecraft mc = Minecraft.getInstance();
      int screenWidth = mc.getWindow().getGuiScaledWidth();
      int screenHeight = mc.getWindow().getGuiScaledHeight();
      guiGraphics.drawString(font, killStreakMessage.text(), x, y, 16777215, true);
      y += 9 + 2;
      int scaledImageWidth = (int)(128.0F * scale);
      int scaledImageHeight = (int)(32.0F * scale);
      int imageX = (screenWidth - scaledImageWidth) / 2;
      int imageY = screenHeight - scaledImageHeight - 10;
      guiGraphics.pose().pushPose();
      guiGraphics.pose().translate(imageX, imageY, 0.0F);
      guiGraphics.pose().scale(scale, scale, 1.0F);
      renderPlayerCard(guiGraphics, killStreakMessage.cardOwner(), 0, 0);
      guiGraphics.pose().popPose();
   }

   private static void renderElements(GuiGraphics guiGraphics, Font font, int imageX, int baseY, int targetX) {
      if (currentMessage != null) {
         renderPlayerCard(guiGraphics, currentMessage.cardOwner(), imageX, baseY);
         String killerName = currentMessage.name();
         Component messageComponent = currentMessage.text();
         int nameWidth = font.width(killerName);
         int messageWidth = font.width(messageComponent);
         int maxTextWidth = Math.max(nameWidth, messageWidth);
         int textX = targetX - maxTextWidth - 10;
         int textOffset = imageX - targetX;
         int animatedTextX = textX + textOffset;
         int nameY = baseY;
         int messageY = nameY + 9 + 2;
         guiGraphics.drawString(font, killerName, animatedTextX, nameY, 16777215, true);
         guiGraphics.drawString(font, messageComponent, animatedTextX, messageY, 16777215, true);
      }
   }

   private static float easeOutCubic(float x) {
      return (float)(1.0 - Math.pow(1.0F - x, 3.0));
   }

   private static float easeInCubic(float x) {
      return x * x * x;
   }

   private static void renderPlayerCard(GuiGraphics guiGraphics, UUID owner, int x, int y) {
      ResourceLocation texture = ClientImageDataManager.getTexture(owner);
      int[] size = ClientImageDataManager.getTextureSize(owner);
      guiGraphics.blit(texture, x, y, IMAGE_WIDTH, IMAGE_HEIGHT, 0.0F, 0.0F, size[0], size[1], size[0], size[1]);
   }
}
