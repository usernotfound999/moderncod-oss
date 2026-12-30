package com.whitefood.moderncod.gameroom.client;

import com.whitefood.moderncod.screen.ImageSelectionScreen;
import com.whitefood.moderncod.screen.ModernCodMenuScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

public class PlayerMainGUI extends ModernCodMenuScreen {
   private static final float WIDTH_RATIO = 0.6F;
   private static final float HEIGHT_RATIO = 0.7F;
   private static final float SPLIT_RATIO = 0.4F;
   private static final int PREVIEW_PADDING = 2;
   private int left;
   private int top;
   private int titleY;
   private int currentWidth;
   private int currentHeight;
   private int currentSplitWidth;
   private int modelScale;

   public PlayerMainGUI() {
      super(Component.translatable("gui.moderncod.menu.title"));
   }

   @Override
   protected void calculateLayout() {
      this.currentWidth = Math.max(50, (int)(this.width * WIDTH_RATIO));
      this.currentHeight = Math.max(35, (int)(this.height * HEIGHT_RATIO));
      this.currentSplitWidth = (int)(this.currentWidth * SPLIT_RATIO);
      this.left = (this.width - this.currentWidth) / 2;
      this.top = (this.height - this.currentHeight) / 2;
      this.titleY = this.top + (int)(this.currentHeight * 0.02F);
      int previewWidth = this.currentSplitWidth - 2 * PREVIEW_PADDING;
      int previewHeight = this.currentHeight - 2 * PREVIEW_PADDING;
      this.modelScale = Math.max(1, (int)Math.min(previewHeight * 0.4F, previewWidth * 0.875F));
   }

   @Override
   protected void initWidgets() {
      int buttonAreaX = this.left + this.currentSplitWidth + (int)(this.currentWidth * 0.02F);
      int buttonWidth = this.currentWidth - this.currentSplitWidth - (int)(this.currentWidth * 0.04F);
      int buttonHeight = (int)(this.currentHeight * 0.08F);
      int buttonSpacing = (int)(this.currentHeight * 0.03F);
      int buttonY = Math.max(this.top + (int)(this.currentHeight * 0.05F), this.titleY + this.font.lineHeight + 3);
      this.addRenderableWidget(
         Button.builder(Component.translatable("gui.moderncod.faction.title"), button -> this.openFactionGUI())
            .bounds(buttonAreaX, buttonY, buttonWidth, buttonHeight).build()
      );
      buttonY += buttonHeight + buttonSpacing;
      this.addRenderableWidget(
         Button.builder(Component.translatable("gui.moderncod.menu.loadouts"), button -> this.handleGunLoadout())
            .bounds(buttonAreaX, buttonY, buttonWidth, buttonHeight)
            .build()
      );
      buttonY += buttonHeight + buttonSpacing;
      this.addRenderableWidget(
         Button.builder(Component.translatable("gui.moderncod.card.title"), button -> this.openNameplateSelection())
            .bounds(buttonAreaX, buttonY, buttonWidth, buttonHeight)
            .build()
      );
      buttonY += buttonHeight + buttonSpacing;
      this.addRenderableWidget(
         Button.builder(Component.translatable("gui.moderncod.menu.statistics"), button -> this.handleStatistics())
            .bounds(buttonAreaX, buttonY, buttonWidth, buttonHeight)
            .build()
      );
      this.addRenderableWidget(
         Button.builder(Component.translatable("gui.moderncod.close"), button -> this.onClose())
            .bounds(buttonAreaX, this.top + this.currentHeight - (int)(this.currentHeight * 0.1F), buttonWidth, buttonHeight)
            .build()
      );
   }

   @Override
   protected void renderContent(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
      int split = this.left + this.currentSplitWidth;
      int bottom = this.top + this.currentHeight;
      gui.fill(this.left, this.top, split, bottom, -870704614);
      gui.fill(split, this.top, split + 2, bottom, -11184811);
      gui.drawCenteredString(this.font, this.getTitle(), this.left + this.currentWidth / 2, this.titleY, 0xFFFFFF);

      LocalPlayer player = this.minecraft.player;
      if (player != null) {
         InventoryScreen.renderEntityInInventoryFollowsMouse(
            gui, this.left + PREVIEW_PADDING, this.top + PREVIEW_PADDING, split - PREVIEW_PADDING, bottom - PREVIEW_PADDING,
            this.modelScale, 0.0625F, mouseX, mouseY, player
         );
      }
   }

   private void openFactionGUI() {
      this.minecraft.setScreen(new PlayerGameRoomGUI());
   }

   private void handleGunLoadout() {
      LocalPlayer player = this.minecraft.player;
      if (player != null) {
         player.sendSystemMessage(Component.translatable("gui.moderncod.menu.coming_soon",
            Component.translatable("gui.moderncod.menu.loadouts")));
      }
   }

   private void openNameplateSelection() {
      if (this.minecraft.player != null) {
         ImageSelectionScreen.open();
      }
   }

   private void handleStatistics() {
      LocalPlayer player = this.minecraft.player;
      if (player != null) {
         player.sendSystemMessage(Component.translatable("gui.moderncod.menu.coming_soon",
            Component.translatable("gui.moderncod.menu.statistics")));
      }
   }

   @Override
   public void onClose() {
      this.minecraft.setScreen(null);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
