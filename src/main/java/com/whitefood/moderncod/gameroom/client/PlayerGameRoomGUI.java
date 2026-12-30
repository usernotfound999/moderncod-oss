package com.whitefood.moderncod.gameroom.client;

import com.whitefood.moderncod.client.faction.ClientFactionEvents;
import com.whitefood.moderncod.faction.domain.*;
import com.whitefood.moderncod.networking.ModMessages;
import com.whitefood.moderncod.networking.packet.C2SSetFactionPreferencePacket;
import com.whitefood.moderncod.screen.ModernCodMenuScreen;
import java.util.EnumMap;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** The B-menu only edits preferences. Actual membership always comes from a server snapshot. */
public final class PlayerGameRoomGUI extends ModernCodMenuScreen {
   private final EnumMap<FactionPreference, Button> choices = new EnumMap<>(FactionPreference.class);
   private int left;
   private int top;
   private int panelWidth;

   public PlayerGameRoomGUI() {
      super(Component.translatable("gui.moderncod.faction.title"));
   }

   @Override
   protected void calculateLayout() {
      panelWidth = Math.min(width - 12, 390);
      left = (width - panelWidth) / 2;
      top = (height - 198) / 2;
   }

   @Override
   protected void initWidgets() {
      int buttonWidth = (panelWidth - 24) / 3;
      int x = left + 8;
      for (FactionPreference choice : FactionPreference.values()) {
         choices.put(choice, addRenderableWidget(Button.builder(Component.translatable(choice.translationKey()),
            button -> ModMessages.sendToServer(new C2SSetFactionPreferencePacket(choice)))
            .bounds(x, top + 108, buttonWidth, 20).build()));
         x += buttonWidth + 4;
      }
      addRenderableWidget(Button.builder(Component.translatable("gui.moderncod.faction.back"), button -> onClose())
         .bounds(width / 2 - 65, top + 168, 130, 20).build());
      tick();
   }

   @Override
   public void tick() {
      FactionSnapshot data = ClientFactionEvents.current();
      choices.forEach((choice, button) -> button.active = data != null
         && (data.state() == FactionMemberState.PENDING || data.preference() != choice));
   }

   @Override
   protected void renderContent(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
      int center = width / 2;
      gui.fill(left, top, left + panelWidth, top + 198, 0xD0121920);
      gui.drawCenteredString(font, getTitle(), center, top + 10, 0xFFFFFF);
      FactionSnapshot data = ClientFactionEvents.current();
      if (data == null) {
         gui.drawCenteredString(font, Component.translatable("gui.moderncod.faction.waiting"), center, top + 56, 0xCCCCCC);
         return;
      }
      row(gui, FactionId.SPECIAL_OPERATIONS, data.special(), data.capacity(), top + 30);
      row(gui, FactionId.TACTICAL_CORE, data.tactical(), data.capacity(), top + 44);
      gui.fill(left + 12, top + 59, left + panelWidth - 12, top + 60, 0x668FA6B8);
      Component assigned = data.faction() == null ? Component.translatable("faction.moderncod.unassigned")
         : Component.translatable(data.faction().translationKey);
      gui.drawCenteredString(font, Component.translatable("gui.moderncod.faction.current", assigned,
         Component.translatable(data.state().translationKey)), center, top + 69, 0xFFFFFF);
      gui.drawCenteredString(font, Component.translatable("gui.moderncod.faction.preference",
         Component.translatable(data.preference().translationKey())), center, top + 91, 0xF1DA9A);
      Component hint = switch (data.state()) {
         case PENDING -> Component.translatable("gui.moderncod.faction.pending");
         case ACTIVE -> Component.translatable("gui.moderncod.faction.next");
         case QUEUED -> Component.translatable("gui.moderncod.faction.queued");
         case SUSPENDED -> Component.translatable("gui.moderncod.faction.suspended");
      };
      int y = top + 137;
      for (var line : font.split(hint, panelWidth - 24)) {
         gui.drawCenteredString(font, line, center, y, 0xC8D2DA);
         y += font.lineHeight;
      }
   }

   private void row(GuiGraphics gui, FactionId faction, int count, int capacity, int y) {
      gui.drawString(font, Component.translatable(faction.translationKey), left + 16, y, 0xFFFFFF);
      Component slots = Component.translatable("gui.moderncod.room.capacity", count, capacity);
      gui.drawString(font, slots, left + panelWidth - 16 - font.width(slots), y, count >= capacity ? 0xFFC47D : 0xBDDFFF);
   }

   @Override
   public void onClose() {
      minecraft.setScreen(new PlayerMainGUI());
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
