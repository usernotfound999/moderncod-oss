package com.whitefood.moderncod.gameroom.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.faction.FactionCommand;
import com.whitefood.moderncod.gameroom.base.GameConfigurationException;
import com.whitefood.moderncod.gameroom.base.GameModeType;
import com.whitefood.moderncod.gameroom.base.GameRoom;
import com.whitefood.moderncod.gameroom.goal.GameGoal;
import com.whitefood.moderncod.gameroom.goal.SoloKillGoal;
import com.whitefood.moderncod.gameroom.goal.TeamKillGoal;
import com.whitefood.moderncod.gameroom.manager.GameRoomManager;
import com.whitefood.moderncod.gameroom.manager.SelectionManager;
import com.whitefood.moderncod.gameroom.manager.TeamManager;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public class FpsCommand {
   public FpsCommand() {
   }

   public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
      dispatcher.register(
         (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                                          "fps"
                                       )
                                       .requires(src -> src.hasPermission(2))
                                       .then(FactionCommand.branch())
                                       .then(leaveRoomBranch()))
                                    .then(
                                       Commands.literal("create")
                                          .then(
                                             Commands.argument("roomId", StringArgumentType.word())
                                                .then(
                                                   Commands.argument("mode", StringArgumentType.word())
                                                      .suggests((context, builder) -> SharedSuggestionProvider.suggest(new String[]{"TEAM", "SOLO"}, builder))
                                                      .executes(
                                                         ctx -> {
                                                            String roomId = StringArgumentType.getString(ctx, "roomId");
                                                            String modeStr = StringArgumentType.getString(ctx, "mode");
                                                            ServerLevel level = ((CommandSourceStack)ctx.getSource()).getLevel();

                                                            GameModeType gameMode;
                                                            try {
                                                               gameMode = GameModeType.valueOf(modeStr.toUpperCase(Locale.ROOT));
                                                            } catch (IllegalArgumentException e) {
                                                               ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("commands.moderncod.invalid_mode", modeStr));
                                                               return 0;
                                                            }

                                                            GameRoomManager manager = GameRoomManager.getForLevel(level);
                                                            GameRoom room = new GameRoom(roomId, level);
                                                            room.setMode(gameMode);
                                                            manager.addRoom(room);
                                                            ((CommandSourceStack)ctx.getSource())
                                                               .sendSuccess(
                                                                  () -> Component.translatable("commands.moderncod.room.created",
                                                                     level.dimension().location().toString(), roomId, gameMode.getDisplayName()
                                                                  ),
                                                                  false
                                                               );
                                                            return 1;
                                                         }
                                                      )
                                                )
                                          )
                                    ))
                                 .then(Commands.literal("join").then(Commands.argument("roomId", StringArgumentType.word()).suggests((context, builder) -> {
                                    ServerLevel level = ((CommandSourceStack)context.getSource()).getLevel();
                                    return SharedSuggestionProvider.suggest(
                                       GameRoomManager.getForLevel(level).getAllRooms().stream().map(GameRoom::getId), builder
                                    );
                                 }).executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "roomId");
                                    ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                                    ServerLevel level = player.serverLevel();
                                    GameRoom room = GameRoomManager.getForLevel(level).getRoom(id);
                                    if (room == null || !room.addPlayer(player, null)) {
                                       ctx.getSource().sendFailure(Component.translatable("commands.moderncod.room.join_failed"));
                                       return 0;
                                    }
                                    return 1;
                                 }))))
                              .then(
                                 ((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("select").then(Commands.literal("pos1").executes(ctx -> {
                                    ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                                    BlockPos pos = BlockPos.containing(player.position());
                                    SelectionManager.setPos1(player, pos);
                                    ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.translatable("commands.moderncod.selection.set", "pos1", pos.toShortString()), false);
                                    ServerLevel level = player.serverLevel();
                                    level.sendParticles(
                                       ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 1, 1.0, 0.0, 0.0, 1.0
                                    );
                                    return 1;
                                 }))).then(Commands.literal("pos2").executes(ctx -> {
                                    ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                                    BlockPos pos = BlockPos.containing(player.position());
                                    SelectionManager.setPos2(player, pos);
                                    ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.translatable("commands.moderncod.selection.set", "pos2", pos.toShortString()), false);
                                    ServerLevel level = player.serverLevel();
                                    level.sendParticles(
                                       ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 1, 1.0, 0.0, 0.0, 1.0
                                    );
                                    return 1;
                                 }))).then(
                                    Commands.literal("setArea").then(Commands.argument("roomId", StringArgumentType.word()).suggests((context, builder) -> {
                                       ServerLevel level = ((CommandSourceStack)context.getSource()).getLevel();
                                       return SharedSuggestionProvider.suggest(
                                          GameRoomManager.getForLevel(level).getAllRooms().stream().map(GameRoom::getId), builder
                                       );
                                    }).executes(ctx -> {
                                       String id = StringArgumentType.getString(ctx, "roomId");
                                       ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                                       ServerLevel level = player.serverLevel();
                                       AABB area = SelectionManager.getSelectedArea(player);
                                       if (area == null) {
                                          ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("commands.moderncod.selection.missing", "pos1", "pos2"));
                                          return 0;
                                       } else {
                                          GameRoom room = GameRoomManager.getForLevel(level).getRoom(id);
                                          if (room == null) {
                                             ((CommandSourceStack)ctx.getSource()).sendFailure(roomNotFound());
                                             return 0;
                                          } else {
                                             room.setArea(area);
                                             SelectionManager.clear(player);
                                             ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.translatable("commands.moderncod.room.area_set", id, area.toString()), false);
                                             displayAreaParticles(room, player);
                                             return 1;
                                          }
                                       }
                                    }))
                                 )
                              ))
                           .then(Commands.literal("start").then(Commands.argument("roomId", StringArgumentType.word()).executes(ctx -> {
                              String roomId = StringArgumentType.getString(ctx, "roomId");
                              ServerLevel level = ((CommandSourceStack)ctx.getSource()).getLevel();
                              GameRoom room = GameRoomManager.getForLevel(level).getRoom(roomId);
                              if (room == null) {
                                 ((CommandSourceStack)ctx.getSource()).sendFailure(roomNotFound());
                                 return 0;
                              }

                              try {
                                 room.startGame();
                                 ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.translatable("message.moderncod.room.started"), false);
                                 return 1;
                              } catch (GameConfigurationException e) {
                                 ((CommandSourceStack)ctx.getSource()).sendFailure(e.getErrorMessage());
                                 return 0;
                              } catch (Exception e) {
                                 ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("commands.moderncod.room.start_error"));
                                 ModernCodMod.LOGGER.error("Failed to start room {}", roomId, e);
                                 return 0;
                              }
                           }))))
                        .then(Commands.literal("stop").then(Commands.argument("roomId", StringArgumentType.word()).executes(ctx -> {
                           String roomId = StringArgumentType.getString(ctx, "roomId");
                           ServerLevel level = ((CommandSourceStack)ctx.getSource()).getLevel();
                           GameRoom room = GameRoomManager.getForLevel(level).getRoom(roomId);
                           if (room == null) {
                              ((CommandSourceStack)ctx.getSource()).sendFailure(roomNotFound());
                              return 0;
                           }

                           room.stopGame();
                           ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.translatable("commands.moderncod.room.stopped"), false);
                           if (room.getArea() != null) {
                              AABB area = room.getArea();
                              ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                              ServerLevel playerLevel = player.serverLevel();

                              for (int i = 0; i < 50; i++) {
                                 double x = area.minX + Math.random() * (area.maxX - area.minX);
                                 double y = area.minY + Math.random() * (area.maxY - area.minY);
                                 double z = area.minZ + Math.random() * (area.maxZ - area.minZ);
                                 playerLevel.sendParticles(ParticleTypes.FIREWORK, x, y, z, 1, 0.0, 0.1, 0.0, 0.1);
                              }
                           }

                           return 1;
                        }))))
                     .then(
                        Commands.literal("setSpawn")
                           .then(
                              Commands.argument("roomId", StringArgumentType.word())
                                 .suggests(
                                    (ctx, builder) -> {
                                       ServerLevel playerLevel = ((CommandSourceStack)ctx.getSource()).getLevel();
                                       return SharedSuggestionProvider.suggest(
                                          GameRoomManager.getForLevel(playerLevel)
                                             .getAllRooms()
                                             .stream()
                                             .filter(room -> room.getArea() != null)
                                             .map(GameRoom::getId),
                                          builder
                                       );
                                    }
                                 )
                                 .then(
                                    ((RequiredArgumentBuilder)Commands.argument("teamName", StringArgumentType.word())
                                          .suggests((ctx, builder) -> {
                                             String roomId = (String)ctx.getArgument("roomId", String.class);
                                             ServerLevel playerLevel = ((CommandSourceStack)ctx.getSource()).getLevel();
                                             GameRoom room = GameRoomManager.getForLevel(playerLevel).getRoom(roomId);
                                             return room != null && room.getArea() != null
                                                ? SharedSuggestionProvider.suggest(room.getTeamNames(), builder)
                                                : builder.buildFuture();
                                          })
                                          .then(
                                             Commands.literal("here")
                                                .executes(
                                                   ctx -> {
                                                      String roomId = StringArgumentType.getString(ctx, "roomId");
                                                      String teamName = StringArgumentType.getString(ctx, "teamName");
                                                      ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                                                      return setSpawn((CommandSourceStack)ctx.getSource(), player, roomId, teamName, player.blockPosition());
                                                   }
                                                )
                                          ))
                                       .then(
                                          Commands.argument("x", IntegerArgumentType.integer())
                                             .then(
                                                Commands.argument("y", IntegerArgumentType.integer())
                                                   .then(Commands.argument("z", IntegerArgumentType.integer()).executes(ctx -> {
                                                      String roomId = StringArgumentType.getString(ctx, "roomId");
                                                      String teamName = StringArgumentType.getString(ctx, "teamName");
                                                      int x = IntegerArgumentType.getInteger(ctx, "x");
                                                      int y = IntegerArgumentType.getInteger(ctx, "y");
                                                      int z = IntegerArgumentType.getInteger(ctx, "z");
                                                      BlockPos spawnPoint = new BlockPos(x, y, z);
                                                      ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                                                      return setSpawn((CommandSourceStack)ctx.getSource(), player, roomId, teamName, spawnPoint);
                                                   }))
                                             )
                                       )
                                 )
                           )
                     ))
                  .then(
                     ((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("team")
                              .then(
                                 Commands.literal("create")
                                    .then(
                                       Commands.argument("roomId", StringArgumentType.word())
                                          .suggests((context, builder) -> {
                                             ServerLevel level = ((CommandSourceStack)context.getSource()).getLevel();
                                             return SharedSuggestionProvider.suggest(
                                                GameRoomManager.getForLevel(level).getAllRooms().stream().map(GameRoom::getId), builder
                                             );
                                          })
                                          .executes(
                                             ctx -> {
                                                String roomId = StringArgumentType.getString(ctx, "roomId");
                                                ServerLevel level = ((CommandSourceStack)ctx.getSource()).getLevel();
                                                GameRoom room = GameRoomManager.getForLevel(level).getRoom(roomId);
                                                if (room == null) {
                                                   ((CommandSourceStack)ctx.getSource()).sendFailure(roomNotFound());
                                                   return 0;
                                                }

                                                TeamManager teamManager = room.teamManager;
                                                teamManager.createTeamsByRoomType(roomId, room.getMode());
                                                ((CommandSourceStack)ctx.getSource())
                                                   .sendSuccess(
                                                      () -> Component.translatable("commands.moderncod.team.created", roomId, room.getTeamNames().size()),
                                                      false
                                                   );
                                                if (room.getArea() != null) {
                                                   ServerPlayer player = ((CommandSourceStack)ctx.getSource()).getPlayerOrException();
                                                   ServerLevel playerLevel = player.serverLevel();
                                                   AABB area = room.getArea();
                                                   playerLevel.sendParticles(
                                                      ParticleTypes.HAPPY_VILLAGER,
                                                      area.getCenter().x,
                                                      area.maxY + 1.0,
                                                      area.getCenter().z,
                                                      1,
                                                      0.5,
                                                      0.5,
                                                      0.5,
                                                      1.0
                                                   );
                                                }

                                                return 1;
                                             }
                                          )
                                    )
                              ))
                           .then(Commands.literal("playerlist").then(Commands.argument("roomId", StringArgumentType.word()).suggests((context, builder) -> {
                              ServerLevel level = ((CommandSourceStack)context.getSource()).getLevel();
                              return SharedSuggestionProvider.suggest(GameRoomManager.getForLevel(level).getAllRooms().stream().map(GameRoom::getId), builder);
                           }).executes(ctx -> {
                              String roomId = StringArgumentType.getString(ctx, "roomId");
                              ServerLevel level = ((CommandSourceStack)ctx.getSource()).getLevel();
                              GameRoom room = GameRoomManager.getForLevel(level).getRoom(roomId);
                              if (room == null) {
                                 ((CommandSourceStack)ctx.getSource()).sendFailure(roomNotFound());
                                 return 0;
                              }

                              TeamManager teamManager = room.teamManager;
                              MutableComponent message = Component.translatable("commands.moderncod.team.list", roomId);

                              for (String teamName : teamManager.getTeamNames()) {
                                 List<ServerPlayer> online = teamManager.getTeamMembers(teamName).stream()
                                    .map(level.getServer().getPlayerList()::getPlayer)
                                    .filter(Objects::nonNull)
                                    .toList();
                                 Component members = online.isEmpty()
                                    ? Component.translatable("commands.moderncod.team.no_players").withStyle(ChatFormatting.RED)
                                    : ComponentUtils.formatList(online, ServerPlayer::getName).copy().withStyle(ChatFormatting.GREEN);
                                 message.append("\n").append(Component.translatable("commands.moderncod.team.entry", teamName, members));
                              }

                              ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> message, false);
                              return 1;
                           }))))
                        .then(Commands.literal("add").then(Commands.argument("roomId", StringArgumentType.word()).suggests((context, builder) -> {
                           ServerLevel level = ((CommandSourceStack)context.getSource()).getLevel();
                           return SharedSuggestionProvider.suggest(GameRoomManager.getForLevel(level).getAllRooms().stream().map(GameRoom::getId), builder);
                        }).then(Commands.argument("teamName", StringArgumentType.word()).suggests((ctx, builder) -> {
                           String roomId = (String)ctx.getArgument("roomId", String.class);
                           ServerLevel level = ((CommandSourceStack)ctx.getSource()).getLevel();
                           GameRoom room = GameRoomManager.getForLevel(level).getRoom(roomId);
                           return room != null ? SharedSuggestionProvider.suggest(room.getTeamNames(), builder) : builder.buildFuture();
                        }).then(Commands.argument("playerName", StringArgumentType.word()).suggests((ctx, builder) -> {
                           Collection<ServerPlayer> players = ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayers();
                           return SharedSuggestionProvider.suggest(players.stream().map(p -> p.getName().getString()), builder);
                        }).executes(ctx -> {
                           String roomId = StringArgumentType.getString(ctx, "roomId");
                           String teamName = StringArgumentType.getString(ctx, "teamName");
                           String playerName = StringArgumentType.getString(ctx, "playerName");
                           ServerLevel level = ((CommandSourceStack)ctx.getSource()).getLevel();
                           GameRoom room = GameRoomManager.getForLevel(level).getRoom(roomId);
                           if (room == null) {
                              ((CommandSourceStack)ctx.getSource()).sendFailure(roomNotFound());
                              return 0;
                           }

                           if (!room.getTeamNames().contains(teamName)) {
                              ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("commands.moderncod.team.not_found", teamName));
                              return 0;
                           }

                           ServerPlayer player = ServerLifecycleHooks.getCurrentServer().getPlayerList().getPlayerByName(playerName);
                           if (player == null) {
                              ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("commands.moderncod.player_offline", playerName));
                              return 0;
                           }

                           if (!room.addPlayer(player, teamName)) {
                              ctx.getSource().sendFailure(Component.translatable("commands.moderncod.room.join_failed"));
                              return 0;
                           }

                           ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> Component.translatable("commands.moderncod.team.player_added", playerName, teamName), false);
                           level.sendParticles(ParticleTypes.HAPPY_VILLAGER, player.getX(), player.getY() + 1.0, player.getZ(), 1, 0.2, 0.2, 0.2, 1.0);
                           return 1;
                        })))))
                  ))
               .then(
                  Commands.literal("setGoal")
                     .then(
                        Commands.argument("roomId", StringArgumentType.word())
                           .suggests((context, builder) -> {
                              ServerLevel level = ((CommandSourceStack)context.getSource()).getLevel();
                              return SharedSuggestionProvider.suggest(GameRoomManager.getForLevel(level).getAllRooms().stream().map(GameRoom::getId), builder);
                           })
                           .then(
                              Commands.argument("goalType", StringArgumentType.word())
                                 .suggests((context, builder) -> SharedSuggestionProvider.suggest(new String[]{"SOLO_KILL", "TEAM_KILL"}, builder))
                                 .executes(ctx -> {
                                    String roomId = StringArgumentType.getString(ctx, "roomId");
                                    String goalType = StringArgumentType.getString(ctx, "goalType");
                                    ServerLevel level = ((CommandSourceStack)ctx.getSource()).getLevel();
                                    GameRoom room = GameRoomManager.getForLevel(level).getRoom(roomId);
                                    if (room == null) {
                                       ((CommandSourceStack)ctx.getSource()).sendFailure(roomNotFound());
                                       return 0;
                                    }

                                    try {
                                       GameGoal goal = switch (goalType.toUpperCase(Locale.ROOT)) {
                                          case "SOLO_KILL" -> new SoloKillGoal();
                                          case "TEAM_KILL" -> new TeamKillGoal();
                                          default -> null;
                                       };
                                       CommandSourceStack source = (CommandSourceStack)ctx.getSource();
                                       if (goal == null) {
                                          source.sendFailure(Component.translatable("commands.moderncod.goal.unknown", goalType));
                                          return 0;
                                       }
                                       if (!goal.isCompatibleWith(room.getMode())) {
                                          source.sendFailure(Component.translatable("commands.moderncod.goal.incompatible", room.getMode().getDisplayName()));
                                          return 0;
                                       }
                                       room.setGoal(goal);
                                       source.sendSuccess(() -> Component.translatable("commands.moderncod.goal.set", roomId, goal.getSummary()), false);
                                       return 1;
                                    } catch (Exception e) {
                                       ((CommandSourceStack)ctx.getSource()).sendFailure(Component.translatable("commands.moderncod.goal.error"));
                                       ModernCodMod.LOGGER.error("Failed to set goal {} for room {}", goalType, roomId, e);
                                       return 0;
                                    }
                                 })
                           )
                     )
               ))
            .then(
               Commands.literal("list")
                  .executes(
                     ctx -> {
                        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
                        MutableComponent message = Component.translatable("commands.moderncod.room.list");

                        for (ServerLevel level : server.getAllLevels()) {
                           for (GameRoom room : GameRoomManager.getForLevel(level).getAllRooms()) {
                              Component unset = Component.translatable("commands.moderncod.room.unset");
                              Component area = room.getArea() == null ? unset : Component.translatable("commands.moderncod.room.set");
                              Component goal = room.getGoal() == null ? unset : room.getGoal().getSummary();
                              message.append("\n").append(Component.translatable("commands.moderncod.room.entry",
                                 room.getId(), level.dimension().location().toString(), room.getMode().getDisplayName(),
                                 GameRoom.statusText(room.isRunning()), area, goal).withColor(0xFFFF00));
                           }
                        }

                        ((CommandSourceStack)ctx.getSource()).sendSuccess(() -> message, false);
                        return 1;
                     }
                  )
            )
      );
   }

   private static LiteralArgumentBuilder<CommandSourceStack> leaveRoomBranch() {
      return Commands.literal("leave").then(Commands.argument("roomId", StringArgumentType.word())
         .then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
            ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
            String roomId = StringArgumentType.getString(ctx, "roomId");
            GameRoom room = GameRoomManager.getForLevel(player.serverLevel()).getRoom(roomId);
            if (room == null || !room.hasPlayer(player.getUUID())) {
               ctx.getSource().sendFailure(Component.translatable("commands.moderncod.room.not_member", player.getName(), roomId));
               return 0;
            }
            room.removePlayer(player.getUUID());
            ctx.getSource().sendSuccess(() -> Component.translatable("commands.moderncod.room.left", player.getName(), roomId), true);
            return 1;
         })));
   }

   private static Component roomNotFound() {
      return Component.translatable("commands.moderncod.room.not_found");
   }

   private static int setSpawn(CommandSourceStack source, ServerPlayer player, String roomId, String teamName, BlockPos pos) {
      GameRoom room = GameRoomManager.getForLevel(player.serverLevel()).getRoom(roomId);
      if (room == null) {
         source.sendFailure(roomNotFound());
      } else if (room.getArea() == null) {
         source.sendFailure(GameRoom.areaRequiredMessage(roomId));
      } else if (!room.getArea().contains(pos.getX(), pos.getY(), pos.getZ())) {
         source.sendFailure(Component.translatable("commands.moderncod.spawn.outside", pos.toShortString()));
      } else if (!room.getTeamNames().contains(teamName)) {
         source.sendFailure(Component.translatable("commands.moderncod.team.not_found", teamName));
      } else {
         room.setTeamSpawnPoint(teamName, pos);
         source.sendSuccess(() -> Component.translatable("commands.moderncod.spawn.set", teamName, pos.toShortString()), false);
         displaySpawnPointParticles(pos, player);
         return 1;
      }
      return 0;
   }

   private static void displayAreaParticles(GameRoom room, ServerPlayer player) {
      AABB area = room.getArea();
      if (area != null && player != null) {
         ServerLevel level = player.serverLevel();
         double step = 1.0;

         for (double x = area.minX; x <= area.maxX; x += step) {
            for (double z = area.minZ; z <= area.maxZ; z += step) {
               spawnParticle(level, ParticleTypes.END_ROD, x, area.minY, z, 0.0, 0.0, 0.0);
               spawnParticle(level, ParticleTypes.END_ROD, x, area.maxY, z, 0.0, 0.0, 0.0);
            }
         }

         for (double y = area.minY; y <= area.maxY; y += step) {
            for (double z = area.minZ; z <= area.maxZ; z += step) {
               spawnParticle(level, ParticleTypes.END_ROD, area.minX, y, z, 0.0, 0.0, 0.0);
               spawnParticle(level, ParticleTypes.END_ROD, area.maxX, y, z, 0.0, 0.0, 0.0);
            }
         }
      }
   }

   private static void displaySpawnPointParticles(BlockPos pos, ServerPlayer player) {
      if (pos != null && player != null) {
         ServerLevel level = player.serverLevel();

         for (int i = 0; i < 20; i++) {
            double offsetX = (Math.random() - 0.5) * 2.0;
            double offsetZ = (Math.random() - 0.5) * 2.0;
            spawnParticle(
               level,
               ParticleTypes.HAPPY_VILLAGER,
               pos.getX() + 0.5 + offsetX,
               pos.getY() + 1.0 + Math.random(),
               pos.getZ() + 0.5 + offsetZ,
               0.0,
               0.0,
               0.0
            );
         }
      }
   }

   private static void spawnParticle(ServerLevel level, ParticleOptions particle, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
      level.sendParticles(particle, x, y, z, 1, xSpeed, ySpeed, zSpeed, 0.0);
   }
}
