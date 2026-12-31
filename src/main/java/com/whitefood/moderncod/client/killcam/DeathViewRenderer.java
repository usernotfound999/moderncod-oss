package com.whitefood.moderncod.client.killcam;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.resource.index.ClientGunIndex;
import com.tacz.guns.client.sound.SoundPlayManager;
import com.whitefood.moderncod.killcam.Playback;
import com.whitefood.moderncod.killcam.Replay;
import com.whitefood.moderncod.killcam.Replay.Frame;
import com.whitefood.moderncod.killcam.Replay.Gear;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Render-only state. Neither the historical player nor the weapon is installed in the live world. */
public final class DeathViewRenderer {
    public record Shot(double x, double y, double z, float yaw, float pitch, float distance) {}

    private final Minecraft mc = Minecraft.getInstance();
    private final RemotePlayer model;
    private final Frame death;
    private final Playback playback;
    private Frame target;
    private Frame shooter;
    private Gear equipped;
    private ItemStack weapon = ItemStack.EMPTY;
    private int position;
    private int nextAction;
    private int lastFire = -1000;
    private int walkTime;
    private float fall;

    DeathViewRenderer(LocalPlayer player, Frame death, Playback playback) {
        this.death = this.target = death;
        this.playback = playback;
        this.model = new RemotePlayer(mc.level, player.getGameProfile()) {
            @Override public boolean isModelPartShown(PlayerModelPart part) { return player.isModelPartShown(part); }
            @Override public float getSwimAmount(float partialTick) { return getPose() == Pose.SWIMMING ? 1 : 0; }
        };
        model.setMainArm(player.getMainArm());
        model.setSilent(true);
    }

    boolean isModel(Entity entity) {
        return entity == model;
    }

    public boolean hide(Entity entity) {
        return entity == mc.player || (shooter != null && (entity instanceof Player || entity instanceof Projectile));
    }

    /** Sample once per camera setup so the camera, body, weapon and overlay all show the same instant. */
    public Shot camera() {
        long now = Util.getMillis();
        Replay replay = playback.playing();
        if (replay != null) {
            position = playback.position(now);
            Frame eye = Replay.sample(replay.shooter(), position);
            Frame victim = Replay.sample(replay.victim(), position);
            if (loaded(eye) && loaded(victim)) {
                if (shooter == null || !shooter.gear().equals(eye.gear())) weapon = mainHand(eye.gear());
                shooter = eye;
                target = victim;
                fall = position == replay.duration() ? 1 : 0;
                while (nextAction < replay.shooter().size() && replay.shooter().get(nextAction).time() <= position) {
                    Frame action = replay.shooter().get(nextAction++);
                    if (action.has(Replay.FIRE)) {
                        lastFire = (int) action.time();
                        if (position - lastFire < 100) playShot();
                    }
                }
                return new Shot(eye.x(), eye.y() + eye.eye(), eye.z(), eye.yaw(), eye.pitch(), 0);
            }
            playback.skipUnavailableClip();
        }
        shooter = null;
        target = death;
        fall = Math.min(20, 1 + playback.elapsed(now) / 50f);
        float progress = Math.min(1, playback.elapsed(now) / 550f);
        float pullback = 1 - (1 - progress) * (1 - progress);
        return new Shot(death.x(), death.y() + 0.85 - 0.4 * pullback, death.z(),
            death.body() + 18, 20 + 10 * pullback, 1.9f + 1.6f * pullback);
    }

    private boolean loaded(Frame f) {
        return mc.level != null && mc.level.hasChunkAt(BlockPos.containing(f.x(), f.y(), f.z()));
    }

    public double fov() {
        return mc.options.fov().get() / (1.0 + 0.45 * (shooter == null ? 0 : Mth.clamp(shooter.aim(), 0, 1)));
    }

    private static ItemStack item(String id) {
        if (id.isEmpty()) return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    private static ItemStack mainHand(Gear gear) {
        ItemStack stack = item(gear.hand());
        if (stack.getItem() instanceof IGun gun) {
            if (gear.gun().isEmpty()) return ItemStack.EMPTY;
            gun.setGunId(stack, ResourceLocation.parse(gear.gun()));
            if (!gear.display().isEmpty()) gun.setGunDisplayId(stack, ResourceLocation.parse(gear.display()));
            if (TimelessAPI.getGunDisplay(stack).isEmpty()) return ItemStack.EMPTY;
        }
        return stack;
    }

    private void equip(Gear gear) {
        if (gear.equals(equipped)) return;
        equipped = gear;
        var inventory = model.getInventory();
        inventory.items.set(inventory.selected, mainHand(gear));
        inventory.offhand.set(0, item(gear.offhand()));
        inventory.armor.set(0, item(gear.feet()));
        inventory.armor.set(1, item(gear.legs()));
        inventory.armor.set(2, item(gear.chest()));
        inventory.armor.set(3, item(gear.head()));
    }

    void drawVictim(RenderLevelStageEvent event) {
        Frame f = target;
        equip(f.gear());
        model.setPose(fall > 0 ? Pose.STANDING : f.has(Replay.PRONE) ? Pose.SWIMMING
            : f.has(Replay.CROUCH) ? Pose.CROUCHING : Pose.STANDING);
        model.setPos(f.x(), f.y(), f.z());
        model.xOld = model.xo = f.x();
        model.yOld = model.yo = f.y();
        model.zOld = model.zo = f.z();
        model.setYRot(f.yaw());
        model.setXRot(f.pitch());
        model.yRotO = model.yHeadRotO = model.yHeadRot = f.yaw();
        model.xRotO = f.pitch();
        model.yBodyRotO = model.yBodyRot = f.body();
        model.attackAnim = model.oAttackAnim = f.swing();
        model.hurtTime = f.has(Replay.HURT) ? 1 : 0;
        model.deathTime = (int) fall;
        model.tickCount = shooter == null ? (int) fall : position / 50;
        // Advance the walking animation in recorded ticks, independent of render FPS.
        while (shooter != null && walkTime + 50 <= position) {
            Frame a = Replay.sample(playback.playing().victim(), walkTime);
            walkTime += 50;
            Frame b = Replay.sample(playback.playing().victim(), walkTime);
            model.walkAnimation.update((float) Math.min(1, Math.hypot(b.x() - a.x(), b.z() - a.z()) * 4), 0.4f);
        }
        Vec3 camera = event.getCamera().getPosition();
        var dispatcher = mc.getEntityRenderDispatcher();
        float partial = shooter == null ? fall - (int) fall : (position % 50) / 50f;
        double lift = Math.min(1, fall / 12) * 0.25;
        dispatcher.render(model, f.x() - camera.x, f.y() - camera.y + lift, f.z() - camera.z,
            f.yaw(), partial, event.getPoseStack(), mc.renderBuffers().bufferSource(), dispatcher.getPackedLightCoords(model, partial));
    }

    private void playShot() {
        LocalPlayer player = mc.player;
        if (player == null || !(weapon.getItem() instanceof IGun gun)) return;
        var data = TimelessAPI.getClientGunIndex(gun.getGunId(weapon)).map(ClientGunIndex::getGunData).orElse(null);
        if (data == null || data.getFireSound() == null) return;

        // TaCZ 1.2 changed getSounds' return type. Let each version resolve its own shot sound.
        TimelessAPI.getGunDisplay(weapon).ifPresent(display -> SoundPlayManager.playShootSound(player, display, data));
    }

    public void drawWeapon(Camera camera) {
        if (shooter == null || weapon.isEmpty()) return;
        PoseStack pose = new PoseStack();
        boolean gun = weapon.getItem() instanceof IGun;
        float aim = Mth.clamp(shooter.aim(), 0, 1);
        float kick = Math.max(0, 1 - (position - lastFire) / 140f);
        float swing = Mth.sin(shooter.swing() * Mth.PI);
        float reload = shooter.has(Replay.RELOADING) ? 1 : 0;
        pose.translate(0.28 - aim * 0.28 - swing * 0.23, -0.27 + aim * 0.12 - reload * 0.12,
            -0.56 + kick * 0.07 - swing * 0.16);
        pose.mulPose(Axis.XP.rotationDegrees(kick * 6 - swing * 48 - reload * 25));
        pose.mulPose(Axis.ZP.rotationDegrees(reload * 32 - swing * 25));
        if (gun) pose.scale(0.8f, 0.8f, 0.8f);
        var renderer = mc.gameRenderer;
        renderer.resetProjectionMatrix(renderer.getProjectionMatrix(70));
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        renderer.lightTexture().turnOnLightLayer();
        try {
            // TaCZ's FIRST_PERSON renderer uses the live local player's gun state machine.
            // Draw the held model in camera space so replaying never changes that state.
            renderer.itemInHandRenderer.renderItem(model, weapon, gun ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, false, pose, buffers,
                LevelRenderer.getLightColor(mc.level, camera.getBlockPosition()));
            buffers.endBatch();
        } finally {
            renderer.lightTexture().turnOffLightLayer();
        }
    }

    void drawOverlay(GuiGraphics graphics, int width, int height) {
        Replay replay = playback.playing();
        if (shooter == null || replay == null) return;
        int x = width / 2, y = height / 2;
        int seconds = (replay.duration() - position + 999) / 1000;
        graphics.drawCenteredString(mc.font, Component.translatable("gui.moderncod.killcam"), x, 12, 0xFFFFFFFF);
        graphics.drawCenteredString(mc.font, Component.translatable("gui.moderncod.killcam.killer", replay.killer(), seconds),
            x, height - 24, 0xFFFFFFFF);
        graphics.fill(x - 1, y - 1, x + 1, y + 1, 0xFFFFFFFF);
        if (target.has(Replay.HURT) || position == replay.duration()) {
            int color = position == replay.duration() ? (replay.headshot() ? 0xFFFFAA00 : 0xFFFF5555) : 0xFFFFFFFF;
            for (int dx : new int[]{-1, 1}) {
                for (int dy : new int[]{-1, 1}) {
                    for (int i = 3; i <= 6; i++) {
                        int px = x + dx * i, py = y + dy * i;
                        graphics.fill(px, py, px + 1, py + 1, color);
                    }
                }
            }
        }
        playback.presented(position);
    }
}
