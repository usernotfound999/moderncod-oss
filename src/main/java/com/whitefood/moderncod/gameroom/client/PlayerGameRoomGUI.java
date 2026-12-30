package com.whitefood.moderncod.gameroom.client;

import com.whitefood.moderncod.client.faction.ClientFactionEvents;
import com.whitefood.moderncod.config.ClientFactionConfig;
import com.whitefood.moderncod.faction.domain.FactionId;
import com.whitefood.moderncod.faction.domain.FactionPreference;
import com.whitefood.moderncod.faction.domain.FactionSnapshot;
import com.whitefood.moderncod.screen.ModernCodMenuScreen;
import java.util.EnumMap;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.network.chat.Component;

/** The B-menu edits the local preference. Membership and counts come from the server. */
public final class PlayerGameRoomGUI extends ModernCodMenuScreen {
   private final EnumMap<FactionPreference, Button> choices = new EnumMap<>(FactionPreference.class);
   private LinearLayout column;
   private FactionSnapshot displayed;

   public PlayerGameRoomGUI() {
      super(Component.translatable("gui.moderncod.faction.title"));
   }

   @Override
   protected void initWidgets() {
      displayed = null;
      column = centeredContent().addChild(LinearLayout.vertical().spacing(4));
      for (FactionPreference choice : FactionPreference.values()) {
         choices.put(choice, column.addChild(Button.builder(Component.translatable(choice.translationKey()),
            button -> ClientFactionEvents.choose(choice)).width(Button.BIG_WIDTH).build()));
      }
      addDoneButton();
      tick();
   }

   @Override
   public void tick() {
      FactionSnapshot data = ClientFactionEvents.current();
      FactionPreference saved = ClientFactionConfig.preference();
      choices.forEach((choice, button) -> {
         button.active = choice != saved;
         if (choice.target != null && displayed != data) {
            var label = Component.translatable(choice.translationKey());
            if (data != null) {
               int count = choice.target == FactionId.SPECIAL_OPERATIONS ? data.special() : data.tactical();
               label.append("  ").append(Component.translatable("gui.moderncod.room.capacity", count, data.capacity()));
            }
            button.setMessage(label);
         }
      });
      displayed = data;
   }

   @Override
   protected void renderContent(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
      FactionSnapshot data = ClientFactionEvents.current();
      Component status = Component.translatable("gui.moderncod.faction.waiting");
      if (data != null) {
         Component assigned = Component.translatable(data.faction() == null
            ? "faction.moderncod.unassigned" : data.faction().translationKey);
         status = Component.translatable("gui.moderncod.faction.current", assigned, Component.translatable(data.state().translationKey));
      }
      int center = width / 2;
      int top = column.getY();
      gui.drawCenteredString(font, status, center, top - 33, 0xFFFFFF);
      gui.drawCenteredString(font, Component.translatable("gui.moderncod.faction.preference",
         ClientFactionConfig.preferenceName()), center, top - 19, 0xFFFFFF);
      if (data == null) return;
      Component hint = switch (data.state()) {
         case PENDING -> Component.translatable("gui.moderncod.faction.pending");
         case ACTIVE -> Component.translatable("gui.moderncod.faction.next");
         case QUEUED -> Component.translatable("gui.moderncod.faction.queued");
         case SUSPENDED -> Component.translatable("gui.moderncod.faction.suspended");
      };
      int y = top + column.getHeight() + 12;
      for (var line : font.split(hint, Math.min(width - 20, 310))) {
         gui.drawCenteredString(font, line, center, y, 0xAAAAAA);
         y += font.lineHeight;
      }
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
