package com.whitefood.moderncod.screen;

import com.whitefood.moderncod.callingcard.CallingCard;
import com.whitefood.moderncod.callingcard.CallingCardError;
import com.whitefood.moderncod.client.CallingCardLibrary;
import com.whitefood.moderncod.client.CallingCardTextures;
import com.whitefood.moderncod.client.ClientImageDataManager;
import com.whitefood.moderncod.config.ModernCodConfig;
import com.whitefood.moderncod.gameroom.client.PlayerMainGUI;
import com.whitefood.moderncod.networking.ModMessages;
import com.whitefood.moderncod.networking.packet.C2SPlayerImagePacket;
import com.whitefood.moderncod.networking.packet.C2SUploadCallingCardPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.navigation.CommonInputs;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Vanilla selection list with a full-size preview in each row. */
public class ImageSelectionScreen extends ModernCodMenuScreen {
   private static final int CARD_WIDTH = 128;
   private static final int CARD_HEIGHT = 32;
   private static final int WARNING_COLOR = 0xFFFF5555;
   private CardList cards;
   private Button confirm;

   protected ImageSelectionScreen() {
      super(Component.translatable("gui.moderncod.card.title"));
   }

   @Override
   protected void initWidgets() {
      LinearLayout buttons = layout.addToFooter(LinearLayout.horizontal().spacing(4));
      boolean custom = ModernCodConfig.customCardsEnabled();
      int buttonWidth = custom ? 96 : Button.DEFAULT_WIDTH;
      confirm = buttons.addChild(Button.builder(Component.translatable("gui.moderncod.card.confirm"),
         button -> confirmSelection()).width(buttonWidth).build());
      if (custom) {
         buttons.addChild(Button.builder(Component.translatable("gui.moderncod.card.refresh"), button -> {
            CallingCardLibrary.invalidate();
            cards.reload();
         }).width(buttonWidth).build());
      }
      buttons.addChild(Button.builder(CommonComponents.GUI_CANCEL, button -> onClose()).width(buttonWidth).build());

      if (cards == null) {
         cards = new CardList();
         cards.reload();
      } else {
         cards.updateSize(width, layout);
         confirm.active = cards.canConfirm();
      }
      layout.addToContents(cards);
   }

   private void confirmSelection() {
      CardEntry entry = cards.getSelected();
      if (entry == null || entry.error != null || minecraft.player == null) return;
      String playerName = minecraft.player.getGameProfile().getName();
      if (entry.file == null) {
         ModMessages.sendToServer(new C2SPlayerImagePacket(playerName, entry.texture.getPath()));
      } else {
         byte[] data = entry.file.data();
         entry.error = CallingCard.validate(data, ModernCodConfig.maxUploadBytes());
         if (entry.error != null) {
            confirm.active = false;
            return;
         }
         ModMessages.sendToServer(new C2SUploadCallingCardPacket(playerName, entry.file.fileName(), data));
      }
      onClose();
   }

   @Override
   public void onClose() {
      minecraft.setScreen(new PlayerMainGUI());
   }

   public static void open() {
      Minecraft minecraft = Minecraft.getInstance();
      if (!(minecraft.screen instanceof ImageSelectionScreen)) {
         minecraft.setScreen(new ImageSelectionScreen());
      }
   }

   private final class CardList extends ObjectSelectionList<CardEntry> {
      CardList() {
         super(ImageSelectionScreen.this.minecraft, ImageSelectionScreen.this.width,
            layout.getContentHeight(), layout.getHeaderHeight(), CARD_HEIGHT + 8);
      }

      void reload() {
         setFocused(null);
         clearEntries();
         addEntry(new CardEntry(Component.translatable("gui.moderncod.card.default"), CallingCard.DEFAULT_IMAGE));
         for (int i = 1; i <= 13; i++) {
            addEntry(new CardEntry(Component.translatable("gui.moderncod.card.builtin", i),
               CallingCard.builtinTexture("textures/gui/image" + i + ".png")));
         }
         if (ModernCodConfig.customCardsEnabled()) {
            for (var file : CallingCardLibrary.entries()) addEntry(new CardEntry(file));
         }
         ResourceLocation equipped = equippedTexture();
         setSelected(children().stream().filter(entry -> equipped.equals(entry.texture)).findFirst().orElse(null));
         if (getSelected() != null) centerScrollOn(getSelected());
         else setScrollAmount(0);
      }

      @Override
      public int getRowWidth() {
         return Math.min(310, getWidth() - 36);
      }

      @Override
      public void setSelected(CardEntry entry) {
         super.setSelected(entry);
         confirm.active = canConfirm();
      }

      boolean canConfirm() {
         return getSelected() != null && getSelected().error == null;
      }
   }

   private ResourceLocation equippedTexture() {
      return minecraft.player == null ? CallingCard.DEFAULT_IMAGE : ClientImageDataManager.getTexture(minecraft.player.getUUID());
   }

   private final class CardEntry extends ObjectSelectionList.Entry<CardEntry> {
      private final Component label;
      private final CallingCardLibrary.Entry file;
      private ResourceLocation texture;
      private int textureWidth = CARD_WIDTH;
      private int textureHeight = CARD_HEIGHT;
      private CallingCardError error;

      CardEntry(Component label, ResourceLocation texture) {
         this.label = label;
         this.file = null;
         this.texture = texture;
      }

      CardEntry(CallingCardLibrary.Entry file) {
         this.label = Component.literal(file.fileName());
         this.file = file;
         this.error = file.error();
         if (error != null) return;
         String hash = CallingCard.hash(file.data());
         if (!CallingCardTextures.register(hash, file.data())) {
            error = CallingCardError.DECODE_FAILED;
            return;
         }
         texture = CallingCardTextures.location(hash);
         int[] size = CallingCardTextures.size(hash);
         if (size != null) {
            textureWidth = size[0];
            textureHeight = size[1];
         }
      }

      @Override
      public void render(GuiGraphics gui, int index, int top, int left, int width, int height,
                         int mouseX, int mouseY, boolean hovering, float partialTick) {
         int y = top + (height - CARD_HEIGHT) / 2;
         if (texture != null) {
            gui.blit(texture, left + 2, y, CARD_WIDTH, CARD_HEIGHT,
               0.0F, 0.0F, textureWidth, textureHeight, textureWidth, textureHeight);
         } else {
            gui.drawCenteredString(font, Component.translatable("gui.moderncod.card.unavailable"),
               left + 2 + CARD_WIDTH / 2, y + 12, WARNING_COLOR);
         }

         int textX = left + CARD_WIDTH + 10;
         int textWidth = width - CARD_WIDTH - 16;
         gui.drawString(font, font.substrByWidth(label, textWidth).getString(), textX, y + 2, 0xFFFFFF);
         if (error != null) {
            Component warning = CallingCard.errorMessage(error);
            var lines = font.split(warning, textWidth);
            for (int i = 0; i < Math.min(2, lines.size()); i++) {
               gui.drawString(font, lines.get(i), textX, y + 13 + i * font.lineHeight, WARNING_COLOR);
            }
            if (hovering) setTooltipForNextRenderPass(label.copy().append("\n").append(warning));
         } else {
            if (equippedTexture().equals(texture)) {
               gui.drawString(font, Component.translatable("gui.moderncod.card.equipped"), textX, y + 16, 0xAAAAAA);
            }
            if (hovering && font.width(label) > textWidth) setTooltipForNextRenderPass(label);
         }
      }

      @Override
      public Component getNarration() {
         return error == null ? label : label.copy().append(" ").append(CallingCard.errorMessage(error));
      }

      @Override
      public boolean keyPressed(int key, int scanCode, int modifiers) {
         if (CommonInputs.selected(key)) {
            confirmSelection();
            return true;
         }
         return super.keyPressed(key, scanCode, modifiers);
      }
   }
}
