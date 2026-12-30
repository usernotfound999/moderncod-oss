package com.whitefood.moderncod.faction;

import com.whitefood.moderncod.config.FactionConfig;
import com.whitefood.moderncod.faction.domain.*;
import com.whitefood.moderncod.networking.ModMessages;
import com.whitefood.moderncod.networking.packet.S2CFactionSnapshotPacket;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/** All access is on the logical server thread, including payload dispatch and configuration changes. */
public final class FactionManager {
   private static final Map<MinecraftServer, FactionManager> SERVERS = new IdentityHashMap<>();
   private final MinecraftServer server;
   private final FactionSavedData data;
   private final FactionAssignmentEngine engine;
   private final Map<UUID, Set<UUID>> tracking = new HashMap<>();
   private final Set<UUID> refresh = new HashSet<>();
   private boolean broadcast;
   private long tick;
   private long sequence;

   private FactionManager(MinecraftServer server) {
      this.server = server;
      var storage = server.overworld().getDataStorage();
      var factory = FactionSavedData.factory(FactionConfig.capacity());
      // DimensionDataStorage returns null for missing AND unreadable files. Never overwrite a newer schema.
      if (storage.get(factory, FactionSavedData.KEY) == null
         && Files.exists(server.getWorldPath(LevelResource.ROOT).resolve("data/" + FactionSavedData.KEY + ".dat"))) {
         throw new IllegalStateException("Cannot load moderncod_factions.dat; preserving the existing file");
      }
      data = storage.computeIfAbsent(factory, FactionSavedData.KEY);
      engine = data.engine;
   }

   public static FactionManager get(MinecraftServer server) {
      if (!server.isSameThread()) throw new IllegalStateException("Faction access outside server thread");
      return SERVERS.computeIfAbsent(server, FactionManager::new);
   }

   static void stop(MinecraftServer server) {
      SERVERS.remove(server);
   }

   public FactionId getFaction(UUID id) {
      return engine.activeFaction(id);
   }

   public boolean sameFaction(UUID first, UUID second) {
      FactionId faction = getFaction(first);
      return faction != null && faction == getFaction(second);
   }

   public FactionRecord record(UUID id) {
      return engine.record(id);
   }

   public Collection<FactionRecord> records() {
      return engine.records();
   }

   public boolean online(UUID id) {
      return engine.online(id);
   }

   public int onlineCount(FactionId faction) {
      return engine.count(faction);
   }

   public int capacity() {
      return engine.capacity();
   }

   void login(ServerPlayer player) {
      engine.login(player.getUUID(), player.getGameProfile().getName(), System.currentTimeMillis(), tick);
      changed();
   }

   void logout(UUID id) {
      engine.logout(id);
      tracking.remove(id);
      tracking.values().forEach(tracked -> tracked.remove(id));
      refresh.remove(id);
      changed();
   }

   void resize(int capacity) {
      if (capacity == engine.capacity()) return;
      engine.resize(capacity);
      changed();
   }

   public void setPreference(ServerPlayer player, FactionPreference preference) {
      UUID id = player.getUUID();
      if (server.getPlayerList().getPlayer(id) != player) return;
      FactionId previous = getFaction(id);
      if (!engine.prefer(id, preference)) return;
      if (previous != getFaction(id)) changed();
      else {
         data.setDirty();
         refresh.add(id);
      }
   }

   public FactionAssignmentEngine.Result manage(UUID id, FactionAssignmentMode mode, FactionId target) {
      var result = engine.manage(id, mode, target);
      if (result == FactionAssignmentEngine.Result.CHANGED) changed();
      return result;
   }

   private void changed() {
      data.setDirty();
      broadcast = true;
   }

   void track(UUID viewer, UUID target, boolean start) {
      if (start) {
         if (tracking.computeIfAbsent(viewer, ignored -> new HashSet<>()).add(target)) refresh.add(viewer);
      } else {
         Set<UUID> tracked = tracking.get(viewer);
         if (tracked != null && tracked.remove(target)) refresh.add(viewer);
      }
   }

   void refresh(UUID id) {
      refresh.add(id);
   }

   private FactionSnapshot snapshotFor(ServerPlayer player) {
      UUID id = player.getUUID();
      var tracked = tracking.getOrDefault(id, Set.of()).stream().filter(target -> {
         ServerPlayer other = server.getPlayerList().getPlayer(target);
         return other != null && other.serverLevel() == player.serverLevel();
      }).toList();
      return FactionSnapshot.create(engine, id, ++sequence, player.level().dimension().location().toString(), tracked);
   }

   // Coalesce tracking, login and assignment events into at most one full snapshot per recipient per tick.
   void endTick() {
      if (engine.expire(++tick)) changed();
      if (!broadcast && refresh.isEmpty()) return;
      for (ServerPlayer player : server.getPlayerList().getPlayers()) {
         if (engine.online(player.getUUID()) && (broadcast || refresh.contains(player.getUUID()))) {
            ModMessages.sendToPlayer(new S2CFactionSnapshotPacket(snapshotFor(player)), player);
         }
      }
      broadcast = false;
      refresh.clear();
   }
}
