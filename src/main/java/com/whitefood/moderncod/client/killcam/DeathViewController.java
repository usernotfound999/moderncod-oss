package com.whitefood.moderncod.client.killcam;

import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.killcam.Playback;
import com.whitefood.moderncod.networking.KillcamPackets.Clip;
import com.whitefood.moderncod.networking.KillcamPackets.Start;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.util.TriState;

@EventBusSubscriber(modid = ModernCodMod.MODID, value = Dist.CLIENT)
public final class DeathViewController {
    private static DeathViewController current;
    private static long lastSequence;
    private final LocalPlayer player;
    private final Start start;
    private final long preparedAt = Util.getMillis();
    private Clip earlyClip;
    private Playback playback;
    private DeathViewRenderer renderer;
    private boolean sawDead;

    private DeathViewController(LocalPlayer player, Start start) {
        this.player = player;
        this.start = start;
    }

    public static void prepare(Connection connection, Start start) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.connection.getConnection() != connection
                || mc.level.getLevelData().isHardcore() || !start.victim().equals(mc.player.getUUID())
                || !start.dimension().equals(mc.level.dimension().location()) || start.id() <= lastSequence) return;
        lastSequence = start.id();
        current = new DeathViewController(mc.player, start);
    }

    public static void receive(Connection connection, Clip packet) {
        if (current == null || current.start.id() != packet.id() || current.player.connection.getConnection() != connection) return;
        if (current.playback == null) current.earlyClip = packet;
        else current.playback.receive(packet.id(), packet.replay());
    }

    public static boolean armed(LocalPlayer player) {
        return current != null && current.player == player && (current.playback != null || Util.getMillis() - current.preparedAt < 2500);
    }

    public static DeathViewRenderer view() {
        return current == null ? null : current.renderer;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void open(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof DeathScreen) || !armed(Minecraft.getInstance().player)) return;
        if (current.playback == null) {
            current.playback = new Playback(current.start.id(), Util.getMillis());
            current.renderer = new DeathViewRenderer(current.player, current.start.death(), current.playback);
            if (current.earlyClip != null) current.playback.receive(current.start.id(), current.earlyClip.replay());
        }
        event.setNewScreen(new DeathViewScreen());
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (current == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (!armed(mc.player) || mc.level != current.player.level() || !current.player.connection.getConnection().isConnected()) {
            current = null;
            return;
        }
        if (current.playback == null) return;
        // The combat kill packet can arrive before the health update.
        if (current.player.isDeadOrDying()) current.sawDead = true;
        else if (current.sawDead) {
            current = null;
            if (mc.screen instanceof DeathViewScreen) mc.setScreen(null);
            return;
        }
        switch (current.playback.tick(Util.getMillis())) {
            case RESPAWN -> current.player.respawn();
            case FALLBACK -> {
                current = null;
                mc.setScreen(mc.player.isDeadOrDying() ? new DeathScreen(null, false) : null);
            }
            case NONE -> {}
        }
    }

    @SubscribeEvent
    public static void clone(ClientPlayerNetworkEvent.Clone event) {
        current = null;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        current = null;
        lastSequence = 0;
    }

    @SubscribeEvent
    public static void level(RenderLevelStageEvent event) {
        if (view() != null && event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            view().drawVictim(event);
        }
    }

    @SubscribeEvent
    public static void nameTag(RenderNameTagEvent event) {
        if (view() != null && view().isModel(event.getEntity())) event.setCanRender(TriState.FALSE);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hud(RenderGuiEvent.Pre event) {
        // Also suppress Post overlays which still refer to the dead player's live state.
        if (view() != null) event.setCanceled(true);
    }

    private static final class DeathViewScreen extends Screen {
        private DeathViewScreen() {
            super(Component.translatable("gui.moderncod.killcam"));
        }

        @Override public boolean isPauseScreen() { return false; }
        @Override public boolean shouldCloseOnEsc() { return false; }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            if (view() != null) view().drawOverlay(graphics, width, height);
        }
    }
}
