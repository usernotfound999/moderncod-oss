package com.whitefood.moderncod.gameroom.base;

import com.whitefood.moderncod.faction.FactionManager;
import com.whitefood.moderncod.gameroom.goal.GameGoal;
import com.whitefood.moderncod.gameroom.goal.TeamKillGoal;
import com.whitefood.moderncod.gameroom.manager.GameRoomManager;
import com.whitefood.moderncod.gameroom.manager.TeamManager;
import com.whitefood.moderncod.gameroom.net.S2CRoomDataPacket;
import com.whitefood.moderncod.networking.ModMessages;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public class GameRoom {
   public static final int MAX_PLAYERS = 16;
   private static final int MIN_PLAYERS = 2;
   private final String id;
   private GameModeType mode = GameModeType.TEAM;
   private JoinMethod joinMethod = JoinMethod.GUI;
   private AABB area;
   private GameGoal goal;
   private final Set<UUID> players = ConcurrentHashMap.newKeySet();
   public final TeamManager teamManager = new TeamManager();
   private boolean isRunning = false;
   private int tickCount = 0;
   private long startTime = -1L;
   private static final int MAX_TICK_COUNT = 12000;
   private final Map<String, BlockPos> teamSpawnPoints = new ConcurrentHashMap<>();
   private final Set<UUID> offlinePlayers = ConcurrentHashMap.newKeySet();
   private ServerLevel level;

   public GameRoom(String id, ServerLevel level) {
      this.id = id;
      this.level = level;
   }

   @Deprecated
   public GameRoom(String id) {
      this(id, null);
   }

   public boolean hasPlayer(UUID playerId) {
      return this.players.contains(playerId) || this.offlinePlayers.contains(playerId);
   }

   public Set<UUID> getPlayerUUIDs() {
      return Collections.unmodifiableSet(this.players);
   }

   /** Restore room membership without rejoining, teleporting or assigning an online faction slot. */
   public void restoreMember(String teamName, UUID id) {
      if (teamManager.addPlayerToTeam(teamName, id)) offlinePlayers.add(id);
   }

   private boolean eligible(ServerPlayer player) {
      return player != null && player.serverLevel() == level
         && FactionManager.get(level.getServer()).getFaction(player.getUUID()) != null;
   }

   public void setMode(GameModeType mode) {
      this.mode = mode;
   }

   public GameModeType getMode() {
      return this.mode;
   }

   public static Component statusText(boolean running) {
      return running ? Component.translatable("gui.moderncod.room.running") : Component.translatable("gui.moderncod.room.waiting");
   }

   public static Component areaRequiredMessage(String roomId) {
      return Component.translatable("error.moderncod.room.area_required", "/fps select setArea " + roomId);
   }

   public String getId() {
      return this.id;
   }

   public void setArea(AABB area) {
      if (area == null) {
         throw new IllegalArgumentException("Room area cannot be null");
      }

      this.area = area;
   }

   public AABB getArea() {
      return this.area;
   }

   public Set<String> getTeamNames() {
      return this.teamManager.getTeamNames();
   }

   public void setTeamSpawnPoint(String teamName, BlockPos spawnPoint) {
      if (!this.teamManager.getTeamNames().contains(teamName)) {
         throw new IllegalArgumentException("Unknown team: " + teamName);
      }

      if (this.area != null && !this.area.contains(spawnPoint.getX(), spawnPoint.getY(), spawnPoint.getZ())) {
         throw new IllegalArgumentException("Spawn point outside room area: " + spawnPoint);
      }

      this.teamSpawnPoints.put(teamName, spawnPoint);
   }

   public BlockPos getTeamSpawnPoint(String teamName) {
      return this.teamSpawnPoints.get(teamName);
   }

   public void startGame() throws GameConfigurationException {
      if (this.isRunning) {
         throw new GameConfigurationException(Component.translatable("error.moderncod.room.running"));
      }

      if (this.level == null) {
         throw new GameConfigurationException(Component.translatable("error.moderncod.room.no_level"));
      }

      if (this.area == null) {
         throw new GameConfigurationException(areaRequiredMessage(this.id));
      }

      if (this.goal == null) {
         throw new GameConfigurationException(Component.translatable("error.moderncod.room.no_goal"));
      }

      if (this.players.size() < MIN_PLAYERS) {
         throw new GameConfigurationException(Component.translatable("error.moderncod.room.not_enough_players", MIN_PLAYERS));
      }
      for (UUID id : players) {
         if (!eligible(getPlayer(id))) throw new GameConfigurationException(Component.translatable("error.moderncod.room.inactive"));
      }

      if (this.mode == GameModeType.TEAM) {
         if (this.teamManager.getTeamNames().isEmpty()) {
            throw new GameConfigurationException(Component.translatable("error.moderncod.room.no_teams"));
         }

         for (String teamName : this.teamManager.getTeamNames()) {
            if (!this.teamSpawnPoints.containsKey(teamName)) {
               throw new GameConfigurationException(Component.translatable("error.moderncod.team.no_spawn", teamName));
            }

            if (Collections.disjoint(this.players, this.teamManager.getTeamMembers(teamName))) {
               throw new GameConfigurationException(Component.translatable("error.moderncod.team.empty", teamName));
            }
         }
      }

      this.isRunning = true;
      this.startTime = System.currentTimeMillis();
      this.tickCount = 0;
      this.goal.onGameStart(this);
      this.broadcastMessage(Component.translatable("message.moderncod.room.started").withStyle(ChatFormatting.GREEN));
      this.spawnPlayersToSpawnPoints();
   }

   private void spawnPlayersToSpawnPoints() {
      for (UUID playerId : this.players) {
         ServerPlayer player = this.getPlayer(playerId);
         if (eligible(player)) {
            if (player.isAlive()) {
               player.setHealth(player.getMaxHealth());
               player.getFoodData().setFoodLevel(20);
               player.clearFire();
            }
            if (this.mode == GameModeType.TEAM) {
               String teamName = this.teamManager.getPlayerTeam(playerId);
               if (teamName != null) {
                  BlockPos spawnPos = this.teamSpawnPoints.get(teamName);
                  if (spawnPos != null) {
                     ResourceKey<Level> dimensionKey = this.level.dimension();
                     player.setRespawnPosition(dimensionKey, spawnPos, 0.0F, true, false);
                     if (player.isAlive()) player.teleportTo(this.level, spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, 0.0F, 0.0F);
                  }
               }
            }
         }
      }
   }

   public void broadcastMessage(Component message) {
      for (UUID playerId : this.players) {
         ServerPlayer player = this.getPlayer(playerId);
         if (player != null) {
            player.sendSystemMessage(message);
         }
      }
   }

   public void stopGame() {
      if (this.isRunning) {
         this.isRunning = false;
         this.endGame();
      }
   }

   public GameGoal getGoal() {
      return this.goal;
   }

   public void setGoal(GameGoal goal) {
      if (goal == null) {
         throw new IllegalArgumentException("Game goal cannot be null");
      }

      if (!goal.isCompatibleWith(this.mode)) {
         throw new IllegalArgumentException("Incompatible goal for game mode: " + this.mode);
      }

      this.goal = goal;
   }

   private void tick() {
      if (this.isRunning) {
         this.tickCount++;
         if (this.tickCount % 5 == 0) {
            this.checkPlayerStatus();
            this.goal.onTick(this);
            this.closeRoomIfEmpty();
            this.sendScoreDataToClients();
            this.sendRemainingTimeToClients();
            this.sendPlayerScoreDataToClients();
            if (this.goal.isCompleted(this)) {
               this.handleGameCompletion(true);
               return;
            }

            if (this.tickCount >= MAX_TICK_COUNT) {
               this.handleGameCompletion(false);
            }
         }
      }
   }

   private void handleGameCompletion(boolean isGoalCompleted) {
      this.stopGame();
      MutableComponent message = isGoalCompleted ? Component.translatable("message.moderncod.room.goal_reached")
         : Component.translatable("message.moderncod.room.time_up");
      this.broadcastMessage(message.withStyle(ChatFormatting.RED));
   }

   private void checkPlayerStatus() {
      Iterator<UUID> iterator = this.players.iterator();

      while (iterator.hasNext()) {
         UUID playerId = iterator.next();
         ServerPlayer player = this.getPlayer(playerId);
         if (player == null) {
            iterator.remove();
            this.offlinePlayers.add(playerId);
            this.broadcastMessage(Component.translatable("message.moderncod.room.disconnected"));
         } else if (!eligible(player)) {
            this.removePlayer(playerId);
         } else if (this.area != null && !this.area.contains(player.getX(), player.getY(), player.getZ())) {
            iterator.remove();
            this.handlePlayerRespawn(player);
            this.removePlayer(playerId);
            player.sendSystemMessage(Component.translatable("message.moderncod.room.removed"));
            this.broadcastMessage(Component.translatable("message.moderncod.room.left_area", player.getName()));
         }
      }
   }

   public boolean isRunning() {
      return this.isRunning;
   }

   private void endGame() {
      for (UUID playerId : this.players) {
         ServerPlayer player = this.getPlayer(playerId);
         this.sendPlayerLeavePacket(playerId);
         if (eligible(player)) {
            if (player.isAlive()) {
               player.setHealth(player.getMaxHealth());
               player.getFoodData().setFoodLevel(20);
            }
            this.handlePlayerRespawn(player);
         }
      }

      this.broadcastMessage(this.calculateWinnerMessage().withStyle(ChatFormatting.YELLOW));
   }

   public void handlePlayerRespawn(ServerPlayer player) {
      if (player != null) {
         Level world = player.serverLevel().getLevel();
         BlockPos worldSpawnPos = world.getSharedSpawnPos();
         float worldSpawnAngle = world.getSharedSpawnAngle();
         // A dead player must stay dead until vanilla processes PERFORM_RESPAWN.
         if (player.isAlive()) this.teleportToWorldSpawn(player, worldSpawnPos, worldSpawnAngle);
         this.setPlayerRespawnToWorldSpawn(player, world, worldSpawnPos, worldSpawnAngle);
      }
   }

   private void teleportToWorldSpawn(ServerPlayer player, BlockPos spawnPos, float spawnAngle) {
      double x = spawnPos.getX() + 0.5;
      double y = spawnPos.getY() + 1;
      double z = spawnPos.getZ() + 0.5;
      player.teleportTo(this.level, x, y, z, 0.0F, 0.0F);
   }

   private void setPlayerRespawnToWorldSpawn(ServerPlayer player, Level world, BlockPos spawnPos, float spawnAngle) {
      player.setRespawnPosition(world.dimension(), spawnPos, spawnAngle, true, false);
   }

   private MutableComponent calculateWinnerMessage() {
      if (this.mode == GameModeType.TEAM) {
         String winningTeam = this.goal.getWinningTeam(this);
         if (winningTeam != null) {
            return Component.translatable("message.moderncod.room.team_won", winningTeam);
         }
      } else {
         UUID winnerId = this.goal.getWinningPlayer(this);
         if (winnerId != null) {
            return Component.translatable("message.moderncod.room.player_won", this.getPlayerName(winnerId));
         }
      }
      return Component.translatable("message.moderncod.room.no_winner");
   }

   private Component getPlayerName(UUID playerId) {
      ServerPlayer player = this.getPlayer(playerId);
      return player != null ? player.getName() : Component.translatable("message.moderncod.room.offline_player");
   }

   private ServerPlayer getPlayer(UUID playerId) {
      return ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayer(playerId);
   }

   /** Command-only match entry. An explicitly requested room team always wins over room balancing. */
   public boolean addPlayer(ServerPlayer player, String requestedTeam) {
      UUID id = player.getUUID();
      if (!eligible(player)) return false;
      boolean joining = !players.contains(id);
      if (joining && players.size() >= MAX_PLAYERS) return false;
      if (requestedTeam != null && !getTeamNames().contains(requestedTeam)) return false;
      String team = requestedTeam != null ? requestedTeam : teamManager.getPlayerTeam(id);
      if (mode == GameModeType.TEAM && team == null) {
         team = teamManager.findTeamWithFewestPlayers();
         if (team == null) return false;
      }
      if (team != null && !teamManager.addPlayerToTeam(team, id)) return false;
      offlinePlayers.remove(id);
      players.add(id);
      if (joining && mode == GameModeType.TEAM) {
         player.sendSystemMessage(Component.translatable("message.moderncod.team.assigned", team));
         if (isRunning) broadcastTeamAssignment(player, team);
         spawnPlayersToSpawnPoints();
         tryStartTeamRoomWhenReady();
      }
      return true;
   }

   private void broadcastTeamAssignment(ServerPlayer player, String teamName) {
      Component message = Component.translatable("message.moderncod.team.joined", player.getName(), teamName)
         .withStyle(ChatFormatting.YELLOW);
      this.broadcastMessage(message);
   }

   public void removePlayer(UUID playerId) {
      this.players.remove(playerId);
      this.offlinePlayers.remove(playerId);
      this.teamManager.removePlayerFromAllTeams(playerId);
      this.sendPlayerLeavePacket(playerId);
   }

   private void sendPlayerLeavePacket(UUID playerId) {
      if (this.id != null && !this.id.isEmpty()) {
         S2CRoomDataPacket.Builder builder = new S2CRoomDataPacket.Builder(this.id, S2CRoomDataPacket.DataType.PLAYER_LEAVE_ROOM);
         builder.addString(S2CRoomDataPacket.ROOM_ID, this.id);
         builder.addString("playerUUID", playerId.toString());
         S2CRoomDataPacket packet = builder.build();
         ServerPlayer player = this.getPlayer(playerId);
         if (player != null && player.connection != null) {
            ModMessages.sendToPlayer(packet, player);
         }
      }
   }

   public void tryStartTeamRoomWhenReady() {
      if (this.mode == GameModeType.TEAM && !this.isRunning) {
         if (this.players.size() >= MIN_PLAYERS) {
            try {
               this.startGame();
               this.broadcastMessage(Component.translatable("message.moderncod.room.auto_started").withStyle(ChatFormatting.GREEN));
            } catch (GameConfigurationException e) {
               this.broadcastMessage(Component.translatable("message.moderncod.room.start_failed", e.getErrorMessage())
                  .withStyle(ChatFormatting.RED));
            }
         }
      }
   }

   public void closeRoomIfEmpty() {
      if (this.players.isEmpty() && this.offlinePlayers.isEmpty() && this.isRunning) {
         this.stopGame();
      }
   }

   public boolean hasAllSpawnPoints() {
      if (this.mode != GameModeType.TEAM) {
         return true;
      }

      for (String teamName : this.teamManager.getTeamNames()) {
         if (!this.teamSpawnPoints.containsKey(teamName)) {
            return false;
         }
      }

      return true;
   }

   public boolean isSpawnPointInArea(String teamName) {
      BlockPos spawnPoint = this.getTeamSpawnPoint(teamName);
      return spawnPoint != null && this.area != null && this.area.contains(spawnPoint.getX(), spawnPoint.getY(), spawnPoint.getZ());
   }

   public void removeTeam(String teamName) {
      this.teamManager.removeTeam(teamName);
      this.teamSpawnPoints.remove(teamName);
      this.broadcastMessage(Component.translatable("message.moderncod.team.disbanded", teamName));
   }

   public String getPlayerTeam(UUID playerId) {
      return this.teamManager.getPlayerTeam(playerId);
   }

   public JoinMethod getJoinMethod() {
      return this.joinMethod;
   }

   public int getTickCount() {
      return this.tickCount;
   }

   public long getStartTime() {
      return this.startTime;
   }

   public void setRunning(boolean running) {
      this.isRunning = running;
   }

   public void setTickCount(int tickCount) {
      this.tickCount = tickCount;
   }

   public void setStartTime(long startTime) {
      this.startTime = startTime;
   }

   public Map<String, BlockPos> getTeamSpawnPoints() {
      return Collections.unmodifiableMap(this.teamSpawnPoints);
   }

   public TeamManager getTeamManager() {
      return this.teamManager;
   }

   public void setJoinMethod(JoinMethod joinMethod) {
      this.joinMethod = joinMethod;
   }

   public ServerLevel getLevel() {
      return this.level;
   }

   public void setLevel(ServerLevel level) {
      this.level = level;
   }

   public boolean isTimeExpired() {
      return this.isRunning && this.getRemainingTime() <= 0L;
   }

   public void sendRemainingTimeToClients() {
      if (this.isRunning) {
         S2CRoomDataPacket.Builder builder = new S2CRoomDataPacket.Builder(this.id, S2CRoomDataPacket.DataType.TIME_DATA);
         builder.addString(S2CRoomDataPacket.ROOM_ID, this.id);
         builder.addNumber(S2CRoomDataPacket.REMAINING_TIME, this.getRemainingTime());
         S2CRoomDataPacket packet = builder.build();

         for (UUID playerId : this.players) {
            ServerPlayer player = this.getPlayer(playerId);
            if (player != null && player.connection != null) {
               ModMessages.sendToPlayer(packet, player);
            }
         }
      }
   }

   public void sendPlayerScoreDataToClients() {
      if (this.isRunning) {
         if (this.goal instanceof TeamKillGoal tkGoal) {
            TeamKillGoal goalImpl = tkGoal;
            Map<String, Integer> var15 = new LinkedHashMap<>();

            for (String teamName : this.teamManager.getTeamNames()) {
               int kills = goalImpl.getTeamKills(teamName);
               var15.put(teamName, kills);
            }

            int requiredKills = goalImpl.getRequiredKills();

            for (UUID playerId : this.players) {
               ServerPlayer player = this.getPlayer(playerId);
               if (player != null && player.connection != null) {
                  String playerTeam = this.getPlayerTeam(playerId);
                  if (playerTeam != null && !playerTeam.trim().isEmpty()) {
                     S2CRoomDataPacket.Builder builder = new S2CRoomDataPacket.Builder(this.id, S2CRoomDataPacket.DataType.PLAYER_STATUS);
                     builder.addString(S2CRoomDataPacket.ROOM_ID, this.id);
                     builder.addString(S2CRoomDataPacket.PLAYER_TEAM, playerTeam);
                     int idx = 0;

                     for (Entry<String, Integer> entry : var15.entrySet()) {
                        builder.addString(S2CRoomDataPacket.TEAM_PREFIX + idx, entry.getKey());
                        builder.addNumber(S2CRoomDataPacket.SCORE_PREFIX + idx, entry.getValue());
                        idx++;
                     }

                     builder.addNumber(S2CRoomDataPacket.TEAM_COUNT, idx);
                     builder.addNumber(S2CRoomDataPacket.REQUIRED_KILLS, requiredKills);

                     for (UUID uuid : this.players) {
                        String team = getPlayerTeam(uuid);
                        if (team != null) builder.addString(S2CRoomDataPacket.MEMBER_TEAM_PREFIX + uuid, team);
                        int kills = goalImpl.getPlayerKills(uuid);
                        int deaths = goalImpl.getPlayerDeaths(uuid);
                        builder.addNumber(S2CRoomDataPacket.KILLS_PREFIX + uuid, kills);
                        builder.addNumber(S2CRoomDataPacket.DEATHS_PREFIX + uuid, deaths);
                     }

                     ModMessages.sendToPlayer(builder.build(), player);
                  }
               }
            }
         }
      }
   }

   public void sendScoreDataToClients() {
      if (this.isRunning) {
         TeamKillGoal goalImpl = null;
         if (this.goal instanceof TeamKillGoal var15) {
            S2CRoomDataPacket.Builder baseBuilder = new S2CRoomDataPacket.Builder(this.id, S2CRoomDataPacket.DataType.SCORE_DATA);
            baseBuilder.addString(S2CRoomDataPacket.ROOM_ID, this.id);
            int idx = 0;

            for (String teamName : this.teamManager.getTeamNames()) {
               int kills = var15.getTeamKills(teamName);
               baseBuilder.addString(S2CRoomDataPacket.TEAM_PREFIX + idx, teamName);
               baseBuilder.addNumber(S2CRoomDataPacket.SCORE_PREFIX + idx, kills);
               idx++;
            }

            baseBuilder.addNumber(S2CRoomDataPacket.TEAM_COUNT, idx);
            baseBuilder.addNumber(S2CRoomDataPacket.REQUIRED_KILLS, var15.getRequiredKills());
            S2CRoomDataPacket basePacket = baseBuilder.build();

            for (UUID playerId : this.players) {
               ServerPlayer player = this.getPlayer(playerId);
               if (player != null && player.connection != null) {
                  String currentPlayerTeam = this.getPlayerTeam(playerId);
                  if (currentPlayerTeam != null && !currentPlayerTeam.isEmpty()) {
                     S2CRoomDataPacket.Builder perPlayerBuilder = new S2CRoomDataPacket.Builder(this.id, S2CRoomDataPacket.DataType.SCORE_DATA);
                     perPlayerBuilder.addString(S2CRoomDataPacket.ROOM_ID, this.id);
                     perPlayerBuilder.addString(S2CRoomDataPacket.PLAYER_TEAM, currentPlayerTeam);

                     for (int i = 0; i < idx; i++) {
                        String teamKey = S2CRoomDataPacket.TEAM_PREFIX + i;
                        String scoreKey = S2CRoomDataPacket.SCORE_PREFIX + i;
                        String tName = basePacket.getString(teamKey).orElse("");
                        Number tScore = basePacket.getNumber(scoreKey).orElse(0);
                        perPlayerBuilder.addString(teamKey, tName);
                        perPlayerBuilder.addNumber(scoreKey, tScore);
                     }

                     perPlayerBuilder.addNumber(S2CRoomDataPacket.TEAM_COUNT, idx);
                     perPlayerBuilder.addNumber(S2CRoomDataPacket.REQUIRED_KILLS, var15.getRequiredKills());
                     ModMessages.sendToPlayer(perPlayerBuilder.build(), player);
                  }
               }
            }
         }
      }
   }

   public long getRemainingTime() {
      if (!this.isRunning) {
         return 0L;
      }

      long remainingTicks = Math.max(0, MAX_TICK_COUNT - this.tickCount);
      return remainingTicks * 50L;
   }

   public long getTotalGameDuration() {
      return MAX_TICK_COUNT * 50L;
   }

   public static void register() {
      NeoForge.EVENT_BUS.addListener(GameRoom::onServerTick);
      NeoForge.EVENT_BUS.addListener(GameRoom::onLogout);
      NeoForge.EVENT_BUS.addListener(GameRoom::onDimensionChange);
   }

   private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         for (GameRoom room : GameRoomManager.getForLevel(player.serverLevel()).getAllRooms()) {
            if (!room.players.remove(player.getUUID())) continue;
            room.offlinePlayers.add(player.getUUID());
            if (room.isRunning) room.broadcastMessage(Component.translatable("message.moderncod.room.disconnected"));
         }
      }
   }

   private static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         ServerLevel previous = player.serverLevel().getServer().getLevel(event.getFrom());
         if (previous == null) return;
         for (GameRoom room : GameRoomManager.getForLevel(previous).getAllRooms()) {
            if (room.players.contains(player.getUUID())) room.removePlayer(player.getUUID());
         }
      }
   }

   public static void onServerTick(ServerTickEvent.Post event) {
      if (event instanceof ServerTickEvent.Post) {
         MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
         if (server != null) {
            for (ServerLevel level : server.getAllLevels()) {
               GameRoomManager manager = GameRoomManager.getForLevel(level);

               for (GameRoom room : manager.getAllRooms()) {
                  if (room.isRunning) {
                     room.tick();
                  }
               }
            }
         }
      }
   }
}
