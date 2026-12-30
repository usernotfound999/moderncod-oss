package com.whitefood.moderncod.gameroom.client;

import com.whitefood.moderncod.gameroom.base.GameRoom;
import com.whitefood.moderncod.gameroom.net.C2SJoinRoomPacket;
import com.whitefood.moderncod.gameroom.net.C2SLeaveRoomPacket;
import com.whitefood.moderncod.gameroom.net.C2SRequestRoomListPacket;
import com.whitefood.moderncod.gameroom.net.S2CRoomListPacket;
import com.whitefood.moderncod.gameroom.net.S2CRoomListPacket.RoomData;
import com.whitefood.moderncod.networking.ModMessages;
import com.whitefood.moderncod.screen.ModernCodMenuScreen;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class PlayerGameRoomGUI extends ModernCodMenuScreen {
   private static final int WIDTH = 400;
   private static final int HEIGHT = 300;
   private static final int LIST_TOP = 55;
   private static final int ROW_HEIGHT = 25;
   private static final int REFRESH_DELAY_TICKS = 10;
   private final List<RoomData> roomEntries = new ArrayList<>();
   private Button refreshButton;
   private Button joinButton;
   private Button leaveButton;
   private String selectedRoomId;
   private String currentRoomId;
   private int refreshInTicks;
   private boolean waitingForList;
   private int left;
   private int top;
   private int panelWidth;
   private int panelHeight;
   private int firstRow;
   private int visibleRows;

   public PlayerGameRoomGUI() {
      super(Component.translatable("gui.moderncod.room.title"));
   }

   @Override
   public void added() {
      super.added();
      // The first tick follows widget setup. Resizing only rebuilds the layout.
      this.refreshInTicks = 1;
   }

   @Override
   protected void calculateLayout() {
      this.panelWidth = Math.min(WIDTH, this.width);
      this.panelHeight = Math.min(HEIGHT, this.height);
      this.left = (this.width - this.panelWidth) / 2;
      this.top = (this.height - this.panelHeight) / 2;
      this.visibleRows = Math.max(1, (this.panelHeight - LIST_TOP - 45) / ROW_HEIGHT);
      this.setFirstRow(this.firstRow);
   }

   @Override
   protected void initWidgets() {
      int x = this.left + 10;
      int y = this.top + this.panelHeight - 40;
      int buttonWidth = Math.min(80, (this.panelWidth - 50) / 4);
      int step = buttonWidth + 10;
      this.refreshButton = this.addRenderableWidget(Button.builder(Component.translatable("gui.moderncod.room.refresh"), button -> this.refreshRoomList())
         .bounds(x, y, buttonWidth, 20).build());
      this.joinButton = this.addRenderableWidget(Button.builder(Component.translatable("gui.moderncod.room.join"), button -> this.joinSelectedRoom())
         .bounds(x + step, y, buttonWidth, 20).build());
      this.leaveButton = this.addRenderableWidget(Button.builder(Component.translatable("gui.moderncod.room.leave"), button -> this.leaveCurrentRoom())
         .bounds(x + 2 * step, y, buttonWidth, 20).build());
      this.addRenderableWidget(Button.builder(Component.translatable("gui.moderncod.close"), button -> this.onClose())
         .bounds(x + 3 * step, y, buttonWidth, 20).build());
      this.updateButtonStates();
   }

   @Override
   protected void renderContent(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
      int roomX = this.left + 20;
      int modeX = this.left + this.panelWidth * 125 / WIDTH;
      int playersX = this.left + this.panelWidth * 250 / WIDTH;
      int statusX = this.left + this.panelWidth * 320 / WIDTH;
      int right = this.left + this.panelWidth - 10;
      gui.drawCenteredString(this.font, this.getTitle(), this.left + this.panelWidth / 2, this.top + 5, Color.WHITE.getRGB());
      gui.drawString(this.font, Component.translatable("gui.moderncod.room.id"), roomX, this.top + 30, Color.LIGHT_GRAY.getRGB());
      gui.drawString(this.font, Component.translatable("gui.moderncod.room.mode"), modeX, this.top + 30, Color.LIGHT_GRAY.getRGB());
      gui.drawString(this.font, Component.translatable("gui.moderncod.room.players"), playersX, this.top + 30, Color.LIGHT_GRAY.getRGB());
      gui.drawString(this.font, Component.translatable("gui.moderncod.room.status"), statusX, this.top + 30, Color.LIGHT_GRAY.getRGB());
      gui.fill(this.left + 10, this.top + 50, right, this.top + 51, Color.GRAY.getRGB());

      int end = Math.min(this.firstRow + this.visibleRows, this.roomEntries.size());
      if (this.roomEntries.size() > this.visibleRows) {
         Component range = Component.translatable("gui.moderncod.room.range", this.firstRow + 1, end, this.roomEntries.size());
         gui.drawString(this.font, range, right - this.font.width(range), this.top + 5, Color.LIGHT_GRAY.getRGB());
      }
      for (int i = this.firstRow; i < end; i++) {
         RoomData entry = this.roomEntries.get(i);
         int rowTop = this.top + LIST_TOP + (i - this.firstRow) * ROW_HEIGHT;
         if (entry.roomId().equals(this.selectedRoomId)) {
            gui.fill(this.left + 10, rowTop, right, rowTop + ROW_HEIGHT, 0x10FFFFFF);
         }
         int y = rowTop + 5;
         String roomLabel = this.font.plainSubstrByWidth(entry.roomId(), modeX - roomX - 4);
         gui.drawString(this.font, roomLabel, roomX, y, Color.WHITE.getRGB());
         if (roomLabel.length() < entry.roomId().length() && mouseX >= roomX && mouseX < modeX
            && mouseY >= rowTop && mouseY < rowTop + ROW_HEIGHT) {
            this.setTooltipForNextRenderPass(Component.literal(entry.roomId()));
         }
         Component mode = entry.mode().getDisplayName();
         int modeWidth = playersX - modeX - 4;
         if (this.font.width(mode) > modeWidth) {
            gui.drawString(this.font, this.font.plainSubstrByWidth(mode.getString(), modeWidth), modeX, y, Color.WHITE.getRGB());
            if (mouseX >= modeX && mouseX < playersX && mouseY >= rowTop && mouseY < rowTop + ROW_HEIGHT) {
               this.setTooltipForNextRenderPass(mode);
            }
         } else {
            gui.drawString(this.font, mode, modeX, y, Color.WHITE.getRGB());
         }
         gui.drawString(this.font, Component.translatable("gui.moderncod.room.capacity", entry.playerCount(), GameRoom.MAX_PLAYERS),
            playersX, y, Color.WHITE.getRGB());
         gui.drawString(this.font, GameRoom.statusText(entry.isRunning()), statusX, y,
            entry.isRunning() ? Color.RED.getRGB() : Color.GREEN.getRGB());
      }
   }

   private void setFirstRow(int row) {
      this.firstRow = Mth.clamp(row, 0, Math.max(0, this.roomEntries.size() - this.visibleRows));
   }

   @Override
   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      if (this.roomEntries.size() > this.visibleRows && scrollY != 0.0) {
         this.setFirstRow(this.firstRow - (int)Math.signum(scrollY));
         return true;
      }
      return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      double listY = mouseY - this.top - LIST_TOP;
      if (button == 0 && mouseX >= this.left + 10 && mouseX < this.left + this.panelWidth - 10
         && listY >= 0 && listY < this.visibleRows * ROW_HEIGHT) {
         int index = this.firstRow + (int)(listY / ROW_HEIGHT);
         if (index < this.roomEntries.size()) {
            this.selectedRoomId = this.roomEntries.get(index).roomId();
            this.updateButtonStates();
            return true;
         }
      }
      return super.mouseClicked(mouseX, mouseY, button);
   }

   @Override
   public void tick() {
      if (this.refreshInTicks > 0 && --this.refreshInTicks == 0) {
         this.refreshRoomList();
      }
   }

   @Override
   public void removed() {
      this.refreshInTicks = 0;
      this.waitingForList = false;
      super.removed();
   }

   @Override
   public void onClose() {
      this.minecraft.setScreen(new PlayerMainGUI());
   }

   private void refreshRoomList() {
      this.waitingForList = true;
      this.updateButtonStates();
      ModMessages.sendToServer(new C2SRequestRoomListPacket());
   }

   private void handleRoomListData(List<RoomData> roomDataList) {
      this.roomEntries.clear();
      this.roomEntries.addAll(roomDataList);
      this.roomEntries.sort(Comparator.comparing(RoomData::isRunning));
      this.currentRoomId = null;
      boolean selectionExists = false;
      for (RoomData entry : this.roomEntries) {
         if (this.minecraft.player != null && entry.playerUuids().contains(this.minecraft.player.getUUID())) {
            this.currentRoomId = entry.roomId();
         }
         if (entry.roomId().equals(this.selectedRoomId)) {
            selectionExists = true;
         }
      }
      if (!selectionExists) {
         this.selectedRoomId = null;
      }
      this.setFirstRow(this.firstRow);
      this.waitingForList = false;
      this.updateButtonStates();
   }

   private void joinSelectedRoom() {
      if (this.selectedRoomId != null) {
         ModMessages.sendToServer(new C2SJoinRoomPacket(this.selectedRoomId));
         this.refreshInTicks = REFRESH_DELAY_TICKS;
         this.updateButtonStates();
      }
   }

   private void leaveCurrentRoom() {
      if (this.currentRoomId != null) {
         ModMessages.sendToServer(new C2SLeaveRoomPacket(this.currentRoomId));
         this.refreshInTicks = REFRESH_DELAY_TICKS;
         this.updateButtonStates();
      }
   }

   private void updateButtonStates() {
      boolean ready = !this.waitingForList && this.refreshInTicks == 0;
      this.refreshButton.active = ready;
      this.joinButton.active = ready && this.currentRoomId == null && this.selectedRoomId != null;
      this.leaveButton.active = ready && this.currentRoomId != null;
   }

   public static class PacketHandler {
      public static void handle(S2CRoomListPacket packet, IPayloadContext ctx) {
         // PayloadRegistrar dispatches this handler on the client main thread.
         // Replies have no request ID. A late reply from a previous screen must not
         // prevent the newer snapshot from being applied when it arrives.
         if (Minecraft.getInstance().screen instanceof PlayerGameRoomGUI screen && screen.refreshInTicks == 0) {
            screen.handleRoomListData(packet.getRoomDataList());
         }
      }
   }
}
