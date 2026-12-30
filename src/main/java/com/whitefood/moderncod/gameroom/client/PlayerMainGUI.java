package com.whitefood.moderncod.gameroom.client;

import com.whitefood.moderncod.screen.ImageSelectionScreen;
import com.whitefood.moderncod.screen.ModernCodMenuScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.layouts.SpacerElement;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

public class PlayerMainGUI extends ModernCodMenuScreen {
   private SpacerElement preview;

   public PlayerMainGUI() {
      super(Component.translatable("gui.moderncod.menu.title"));
   }

   @Override
   protected void initWidgets() {
      LinearLayout row = centeredContent().addChild(LinearLayout.horizontal().spacing(12));
      row.defaultCellSetting().alignVerticallyMiddle();
      preview = row.addChild(new SpacerElement(96, Math.min(144, layout.getContentHeight())));
      LinearLayout buttons = row.addChild(LinearLayout.vertical().spacing(4));
      buttons.addChild(Button.builder(Component.translatable("gui.moderncod.faction.title"),
         button -> minecraft.setScreen(new PlayerGameRoomGUI())).build());
      buttons.addChild(Button.builder(Component.translatable("gui.moderncod.card.title"),
         button -> ImageSelectionScreen.open()).build());
      buttons.addChild(comingSoon(Component.translatable("gui.moderncod.menu.loadouts")));
      buttons.addChild(comingSoon(Component.translatable("gui.moderncod.menu.statistics")));
      addDoneButton();
   }

   private static Button comingSoon(Component label) {
      Button button = Button.builder(label, ignored -> {})
         .tooltip(Tooltip.create(Component.translatable("gui.moderncod.menu.coming_soon", label))).build();
      button.active = false;
      return button;
   }

   @Override
   protected void renderContent(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
      if (minecraft.player != null) {
         int x = preview.getX();
         int y = preview.getY();
         InventoryScreen.renderEntityInInventoryFollowsMouse(gui, x, y, x + preview.getWidth(), y + preview.getHeight(),
            (int)(preview.getHeight() * 0.4F), 0.0625F, mouseX, mouseY, minecraft.player);
      }
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
