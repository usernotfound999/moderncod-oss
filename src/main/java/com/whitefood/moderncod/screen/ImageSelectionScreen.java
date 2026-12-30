package com.whitefood.moderncod.screen;

import com.whitefood.moderncod.callingcard.CallingCard;
import com.whitefood.moderncod.callingcard.CallingCardError;
import com.whitefood.moderncod.client.CallingCardLibrary;
import com.whitefood.moderncod.client.CallingCardTextures;
import com.whitefood.moderncod.config.ModernCodConfig;
import com.whitefood.moderncod.gameroom.client.PlayerMainGUI;
import com.whitefood.moderncod.networking.ModMessages;
import com.whitefood.moderncod.networking.packet.C2SPlayerImagePacket;
import com.whitefood.moderncod.networking.packet.C2SUploadCallingCardPacket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * Calling card (nameplate) selection screen.
 *
 * <p>Shows the built-in images plus every valid image found in the configured calling card directory,
 * behind a draggable / wheel-driven scrollbar. Invalid custom files are shown as a red placeholder
 * with a warning instead of ever falling back to the purple/black missing texture.</p>
 */
public class ImageSelectionScreen extends ModernCodMenuScreen {
   private static final List<String> BUILTIN_IMAGES = Arrays.asList(
      "textures/gui/default_image.png",
      "textures/gui/image1.png",
      "textures/gui/image2.png",
      "textures/gui/image3.png",
      "textures/gui/image4.png",
      "textures/gui/image5.png",
      "textures/gui/image6.png",
      "textures/gui/image7.png",
      "textures/gui/image8.png",
      "textures/gui/image9.png",
      "textures/gui/image10.png",
      "textures/gui/image11.png",
      "textures/gui/image12.png",
      "textures/gui/image13.png"
   );
   private static final int MAX_COLUMNS = 2;
   private static final int CELL_WIDTH = 128;
   private static final int CELL_HEIGHT = 32;
   private static final int STEP_X = 138;
   private static final int STEP_Y = 42;
   private static final int GRID_TOP = 50;
   private static final int BOTTOM_MARGIN = 40;
   private static final int PANEL_GAP = 24;
   private static final int SELECTION_BORDER = 2;
   private static final int SCROLL_STEP = 20;
   private static final int SELECT_COLOR = -2130706688;
   private static final int WARNING_COLOR = 0xFFFF5555;
   private static final int PLACEHOLDER_COLOR = 0x80000000;

   private final List<CardEntry> entries = new ArrayList<>();
   private int selectedIndex = -1;
   private CallingCardError warning;
   private VerticalScrollBar scrollBar;
   private int columns;
   private int gridX;
   private int rightPanelX;
   private int viewportHeight;

   protected ImageSelectionScreen() {
      super(Component.translatable("gui.moderncod.card.title"));
   }

   @Override
   public void added() {
      super.added();
      this.loadEntries();
   }

   @Override
   protected void calculateLayout() {
      int gridSpace = this.width - CELL_WIDTH - PANEL_GAP - 8;
      this.columns = Math.clamp(gridSpace / STEP_X, 1, MAX_COLUMNS);
      int layoutWidth = this.columns * STEP_X + PANEL_GAP + CELL_WIDTH;
      this.gridX = (this.width - layoutWidth) / 2;
      this.rightPanelX = this.gridX + this.columns * STEP_X + PANEL_GAP;
      this.viewportHeight = Math.max(CELL_HEIGHT, this.height - BOTTOM_MARGIN - GRID_TOP);
   }

   @Override
   protected void initWidgets() {
      int scrollOffset = this.scrollBar == null ? 0 : this.scrollBar.scrollOffset();
      this.scrollBar = new VerticalScrollBar(
         this.gridX + this.columns * STEP_X + 4, GRID_TOP, 8, this.viewportHeight, 0, () -> { }
      );
      this.updateScrollBar(scrollOffset);
      this.addRenderableWidget(this.scrollBar);

      int buttonWidth = 100;
      int buttonHeight = 20;
      int buttonY = this.height / 2 + 20;
      this.addRenderableWidget(
         Button.builder(Component.translatable("gui.moderncod.card.confirm"), button -> this.confirmSelection())
            .bounds(this.rightPanelX, buttonY, buttonWidth, buttonHeight)
            .build()
      );
      buttonY += buttonHeight + 10;
      if (ModernCodConfig.customCardsEnabled()) {
         this.addRenderableWidget(
            Button.builder(Component.translatable("gui.moderncod.card.refresh"), button -> this.refreshCustom())
               .bounds(this.rightPanelX, buttonY, buttonWidth, buttonHeight)
               .build()
         );
         buttonY += buttonHeight + 10;
      }
      this.addRenderableWidget(
         Button.builder(Component.translatable("gui.moderncod.close"), button -> this.onClose())
            .bounds(this.rightPanelX, buttonY, buttonWidth, buttonHeight)
            .build()
      );
   }

   private void loadEntries() {
      this.entries.clear();
      for (String path : BUILTIN_IMAGES) {
         this.entries.add(new CardEntry(path, null, CallingCard.builtinTexture(path), CELL_WIDTH, CELL_HEIGHT, null));
      }
      if (!ModernCodConfig.customCardsEnabled()) {
         return;
      }
      for (CallingCardLibrary.Entry file : CallingCardLibrary.entries()) {
         CallingCardError error = file.error();
         ResourceLocation texture = null;
         int textureWidth = CELL_WIDTH;
         int textureHeight = CELL_HEIGHT;
         if (error == null) {
            byte[] data = file.data();
            String hash = CallingCard.hash(data);
            if (CallingCardTextures.register(hash, data)) {
               texture = CallingCardTextures.location(hash);
               int[] size = CallingCardTextures.size(hash);
               if (size != null) {
                  textureWidth = size[0];
                  textureHeight = size[1];
               }
            } else {
               error = CallingCardError.DECODE_FAILED;
            }
         }
         this.entries.add(new CardEntry(null, file, texture, textureWidth, textureHeight, error));
      }
   }

   private void updateScrollBar(int offset) {
      int rows = (this.entries.size() + this.columns - 1) / this.columns;
      int contentHeight = rows * STEP_Y;
      this.scrollBar.setContentHeight(contentHeight);
      this.scrollBar.visible = contentHeight > this.viewportHeight;
      this.scrollBar.setScrollOffset(offset);
   }

   private void refreshCustom() {
      CallingCardLibrary.invalidate();
      this.warning = null;
      this.selectedIndex = -1;
      this.loadEntries();
      this.updateScrollBar(0);
   }

   private void confirmSelection() {
      if (this.selectedIndex < 0 || this.selectedIndex >= this.entries.size()) {
         return;
      }
      CardEntry entry = this.entries.get(this.selectedIndex);
      if (entry.error != null) {
         this.warning = entry.error;
         return;
      }
      Player player = this.minecraft.player;
      if (player == null) {
         return;
      }
      String playerName = player.getGameProfile().getName();
      if (entry.builtinPath != null) {
         ModMessages.sendToServer(new C2SPlayerImagePacket(playerName, entry.builtinPath));
      } else {
         byte[] data = entry.file.data();
         CallingCardError error = CallingCard.validate(data, ModernCodConfig.maxUploadBytes());
         if (error != null) {
            this.warning = error;
            return;
         }
         ModMessages.sendToServer(new C2SUploadCallingCardPacket(playerName, entry.file.fileName(), data));
      }
      this.onClose();
   }

   @Override
   public void onClose() {
      this.minecraft.setScreen(new PlayerMainGUI());
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      if (this.scrollBar != null && this.scrollBar.visible) {
         this.scrollBar.setScrollOffset(this.scrollBar.scrollOffset() - (int)(scrollY * SCROLL_STEP));
         return true;
      }
      return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (button == 0 && mouseY >= GRID_TOP && mouseY < GRID_TOP + this.viewportHeight) {
         double x = mouseX - this.gridX;
         double y = mouseY - GRID_TOP + this.scrollBar.scrollOffset() - SELECTION_BORDER;
         if (x >= 0 && x < this.columns * STEP_X && y >= 0 && x % STEP_X < CELL_WIDTH && y % STEP_Y < CELL_HEIGHT) {
            int index = (int)(y / STEP_Y) * this.columns + (int)(x / STEP_X);
            if (index < this.entries.size()) {
               this.selectedIndex = index;
               this.warning = null;
               return true;
            }
         }
      }
      return super.mouseClicked(mouseX, mouseY, button);
   }

   @Override
   protected void renderContent(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
      int offset = this.scrollBar.scrollOffset();
      int firstRow = offset / STEP_Y;
      int endRow = (offset + this.viewportHeight + STEP_Y - 1) / STEP_Y;
      int end = Math.min(this.entries.size(), endRow * this.columns);
      guiGraphics.enableScissor(this.gridX - SELECTION_BORDER, GRID_TOP, this.gridX + this.columns * STEP_X, GRID_TOP + this.viewportHeight);
      try {
         for (int i = firstRow * this.columns; i < end; i++) {
            int x = this.gridX + (i % this.columns) * STEP_X;
            int y = GRID_TOP + SELECTION_BORDER - offset + (i / this.columns) * STEP_Y;
            if (i == this.selectedIndex) {
               guiGraphics.fill(x - SELECTION_BORDER, y - SELECTION_BORDER,
                  x + CELL_WIDTH + SELECTION_BORDER, y + CELL_HEIGHT + SELECTION_BORDER, SELECT_COLOR);
            }
            this.drawCard(guiGraphics, this.entries.get(i), x, y);
         }
      } finally {
         guiGraphics.disableScissor();
      }

      if (this.warning != null) {
         Component text = Component.translatable("gui.moderncod.card.warning", CallingCard.errorMessage(this.warning));
         int width = this.rightPanelX + CELL_WIDTH - this.gridX;
         var lines = this.font.split(text, width);
         int y = GRID_TOP - 5 - lines.size() * this.font.lineHeight;
         for (var line : lines) {
            guiGraphics.drawString(this.font, line, this.gridX, y, WARNING_COLOR, true);
            y += this.font.lineHeight;
         }
      }

      if (this.selectedIndex >= 0 && this.selectedIndex < this.entries.size()) {
         CardEntry selected = this.entries.get(this.selectedIndex);
         if (selected.texture != null) {
            this.drawCard(guiGraphics, selected, this.rightPanelX, this.height / 2 - 80);
         }
      }
   }

   private void drawCard(GuiGraphics guiGraphics, CardEntry entry, int x, int y) {
      if (entry.texture != null) {
         guiGraphics.blit(entry.texture, x, y, CELL_WIDTH, CELL_HEIGHT,
            0.0F, 0.0F, entry.textureWidth, entry.textureHeight, entry.textureWidth, entry.textureHeight);
      } else {
         // Never draw the missing texture: paint an explicit placeholder instead.
         guiGraphics.fill(x, y, x + CELL_WIDTH, y + CELL_HEIGHT, PLACEHOLDER_COLOR);
         guiGraphics.drawCenteredString(this.font, Component.translatable("gui.moderncod.card.unavailable"),
            x + CELL_WIDTH / 2, y + CELL_HEIGHT / 2 - 4, WARNING_COLOR);
      }
   }

   public static void open() {
      Minecraft minecraft = Minecraft.getInstance();
      if (!(minecraft.screen instanceof ImageSelectionScreen)) {
         minecraft.setScreen(new ImageSelectionScreen());
      }
   }

   private static final class CardEntry {
      private final String builtinPath;
      private final CallingCardLibrary.Entry file;
      private final ResourceLocation texture;
      private final int textureWidth;
      private final int textureHeight;
      private final CallingCardError error;

      private CardEntry(String builtinPath, CallingCardLibrary.Entry file,
                        ResourceLocation texture, int textureWidth, int textureHeight, CallingCardError error) {
         this.builtinPath = builtinPath;
         this.file = file;
         this.texture = texture;
         this.textureWidth = textureWidth;
         this.textureHeight = textureHeight;
         this.error = error;
      }
   }
}
