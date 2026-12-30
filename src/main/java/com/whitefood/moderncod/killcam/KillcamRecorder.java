package com.whitefood.moderncod.killcam;

import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.EntityKillByGunEvent;
import com.tacz.guns.api.event.common.GunFireEvent;
import com.tacz.guns.api.item.IGun;
import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.gameroom.base.GameRoom;
import com.whitefood.moderncod.gameroom.manager.GameRoomManager;
import com.whitefood.moderncod.killcam.Replay.Frame;
import com.whitefood.moderncod.killcam.Replay.Gear;
import com.whitefood.moderncod.killcam.Replay.History;
import com.whitefood.moderncod.networking.KillcamPackets;
import com.whitefood.moderncod.networking.ModMessages;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.Util;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.LogicalSide;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Server thread only. A new ServerPlayer after respawn always starts a fresh track. */
@EventBusSubscriber(modid = ModernCodMod.MODID)
public final class KillcamRecorder {
    private static final Map<MinecraftServer, KillcamRecorder> SERVERS = new IdentityHashMap<>();
    private final Map<ServerPlayer, History> tracks = new IdentityHashMap<>();
    private final Map<ServerPlayer, Death> pending = new IdentityHashMap<>();
    private final Map<ServerPlayer, GunKill> gunKills = new IdentityHashMap<>();
    private long sequence;

    private record Death(long id, LivingDeathEvent event, ServerPlayer killer, List<Frame> shooter, List<Frame> victim) {}
    private record GunKill(ServerPlayer shooter, boolean headshot) {}

    private static KillcamRecorder get(MinecraftServer server) {
        return SERVERS.computeIfAbsent(server, ignored -> new KillcamRecorder());
    }

    private History track(ServerPlayer player) {
        return tracks.computeIfAbsent(player, ignored -> new History());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void fire(GunFireEvent event) {
        if (event.getLogicalSide() == LogicalSide.SERVER && !event.isCanceled()
                && event.getShooter() instanceof ServerPlayer player && player.isAlive()
                && !player.serverLevel().getServer().isHardcore()) {
            get(player.serverLevel().getServer()).track(player).add(capture(player, Util.getMillis(), Replay.FIRE));
        }
    }

    @SubscribeEvent
    public static void gunKill(EntityKillByGunEvent event) {
        if (event.getLogicalSide() == LogicalSide.SERVER && event.getKilledEntity() instanceof ServerPlayer victim
                && event.getAttacker() instanceof ServerPlayer shooter) {
            get(victim.serverLevel().getServer()).gunKills.put(victim, new GunKill(shooter, event.isHeadShot()));
        }
    }

    // A winning kill can end the match and move the shooter inside PlayerKillListener.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void death(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer victim) || event.isCanceled() || victim.isSpectator()) return;
        MinecraftServer server = victim.serverLevel().getServer();
        if (server.isHardcore() || victim.connection == null || server.getPlayerList().getPlayer(victim.getUUID()) != victim) return;
        KillcamRecorder recorder = get(server);
        Death previous = recorder.pending.get(victim);
        if (previous != null && !previous.event.isCanceled()) return;
        long time = Util.getMillis();
        Frame last = capture(victim, time, Replay.HURT);
        recorder.track(victim).add(last);
        Entity source = event.getSource().getEntity();
        if (!(source instanceof ServerPlayer) && event.getSource().getDirectEntity() instanceof Projectile projectile) {
            source = projectile.getOwner();
        }
        GunKill gun = recorder.gunKills.get(victim);
        if (!(source instanceof ServerPlayer) && gun != null) source = gun.shooter;
        ServerPlayer killer = source instanceof ServerPlayer player && eligible(player, victim) ? player : null;
        List<Frame> shooter = killer == null ? List.of() : recorder.freeze(killer, time);
        long id = ++recorder.sequence;
        recorder.pending.put(victim, new Death(id, event, killer, shooter, recorder.track(victim).snapshot()));
        // ServerPlayer.die sends the vanilla combat kill packet immediately after this event.
        // The client only arms here; a canceled death never opens the view.
        ModMessages.sendToPlayer(new KillcamPackets.Start(id, victim.getUUID(), victim.level().dimension().location(), last), victim);
    }

    private List<Frame> freeze(ServerPlayer killer, long time) {
        History history = track(killer);
        history.add(capture(killer, time, 0));
        return history.snapshot();
    }

    private static boolean eligible(ServerPlayer killer, ServerPlayer victim) {
        if (killer == victim || killer.serverLevel() != victim.serverLevel() || killer.isSpectator()) return false;
        for (GameRoom room : GameRoomManager.getForLevel(victim.serverLevel()).getAllRooms()) {
            if (room.isRunning() && room.getPlayerUUIDs().contains(victim.getUUID()) != room.getPlayerUUIDs().contains(killer.getUUID())) {
                return false;
            }
        }
        return true;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.isHardcore()) return;
        KillcamRecorder recorder = get(server);
        recorder.pending.forEach(recorder::finish);
        recorder.pending.clear();
        recorder.gunKills.clear();
        long now = Util.getMillis();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isAlive() && !player.isSpectator()) recorder.track(player).add(capture(player, now, 0));
            else recorder.tracks.remove(player);
        }
    }

    private void finish(ServerPlayer victim, Death death) {
        if (death.event.isCanceled() || !victim.isDeadOrDying() || victim.hasDisconnected()) return;
        GunKill gun = gunKills.get(victim);
        ServerPlayer killer = death.killer;
        List<Frame> shooter = death.shooter;
        if (killer == null && gun != null && eligible(gun.shooter, victim)) {
            killer = gun.shooter;
            shooter = freeze(killer, death.victim.getLast().time());
        }
        boolean headshot = gun != null && gun.shooter == killer && gun.headshot;
        Replay clip = killer == null ? null : Replay.create(killer.getGameProfile().getName(), headshot, shooter, death.victim);
        ModMessages.sendToPlayer(new KillcamPackets.Clip(death.id, clip), victim);
    }

    private static Frame capture(ServerPlayer player, long time, int flags) {
        ItemStack hand = player.getMainHandItem();
        IGun gun = IGun.getIGunOrNull(hand);
        float aim = 0;
        if (gun != null) {
            IGunOperator operator = IGunOperator.fromLivingEntity(player);
            aim = operator.getSynAimingProgress();
            var reload = operator.getSynReloadState();
            if (reload != null && reload.getStateType().isReloading()) flags |= Replay.RELOADING;
        }
        if (player.isCrouching()) flags |= Replay.CROUCH;
        if (player.isVisuallySwimming() || player.isFallFlying()) flags |= Replay.PRONE;
        if (player.hurtTime > 0) flags |= Replay.HURT;
        Gear gear = new Gear(item(hand), gun == null ? "" : Objects.toString(gun.getGunId(hand), ""),
            gun == null ? "" : Objects.toString(gun.getGunDisplayId(hand), ""), item(player.getOffhandItem()),
            item(player.getItemBySlot(EquipmentSlot.HEAD)), item(player.getItemBySlot(EquipmentSlot.CHEST)),
            item(player.getItemBySlot(EquipmentSlot.LEGS)), item(player.getItemBySlot(EquipmentSlot.FEET)));
        return new Frame(time, player.getX(), player.getY(), player.getZ(), player.getEyeHeight(),
            player.getYRot(), player.getXRot(), player.yBodyRot, player.getAttackAnim(1), aim, flags, gear);
    }

    private static String item(ItemStack stack) {
        return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static void forget(ServerPlayer player) {
        KillcamRecorder recorder = SERVERS.get(player.serverLevel().getServer());
        if (recorder != null) {
            recorder.tracks.remove(player);
            recorder.pending.remove(player);
            recorder.gunKills.remove(player);
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) forget(player);
    }

    @SubscribeEvent
    public static void clone(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer player) forget(player);
    }

    @SubscribeEvent
    public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) forget(player);
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        SERVERS.remove(event.getServer());
    }
}
