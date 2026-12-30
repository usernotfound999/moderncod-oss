package com.whitefood.moderncod.gameroom.persistence;

import com.google.common.collect.Maps;
import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.gameroom.base.GameRoom;
import com.whitefood.moderncod.gameroom.manager.GameRoomManager;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.level.LevelEvent.Load;
import net.neoforged.neoforge.event.level.LevelEvent.Save;
import net.neoforged.neoforge.event.level.LevelEvent.Unload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import static com.whitefood.moderncod.ModernCodMod.LOGGER;

@EventBusSubscriber(modid = ModernCodMod.MODID)
public class GameRoomSaveHandler {
   private static final Lock saveLock = new ReentrantLock();
   private static final Map<ServerLevel, RoomDataManager> dataManagers = Maps.newConcurrentMap();

   public GameRoomSaveHandler() {
   }

   private static File getLevelDataFolder(ServerLevel level) {
      Path path = level.getServer().getWorldPath(LevelResource.ROOT).resolve("gameroom")
         .resolve(level.dimension().location().getNamespace()).resolve(level.dimension().location().getPath());
      return path.toFile();
   }

   private static File getRoomDataFile(ServerLevel level, String roomId) {
      return new File(getLevelDataFolder(level), roomId + ".dat");
   }

   @SubscribeEvent
   public static void onLevelLoad(Load event) {
      if (event.getLevel() instanceof ServerLevel serverLevel && serverLevel.dimension() == Level.OVERWORLD) {
         initDataManager(serverLevel);
         loadAllRooms(serverLevel);
      }
   }

   private static void initDataManager(ServerLevel level) {
      dataManagers.computeIfAbsent(level, l -> {
         String storageId = String.format("moderncod_rooms_%s_%s", level.dimension().location().getNamespace(), level.dimension().location().getPath());
         return level.getDataStorage().computeIfAbsent(RoomDataManager.FACTORY, storageId);
      });
   }

   private static void loadAllRooms(ServerLevel level) {
      File dataFolder = getLevelDataFolder(level);
      if (!dataFolder.exists() && !dataFolder.mkdirs()) {
         LOGGER.error("Failed to create room data folder {}", dataFolder);
      } else {
         File[] roomFiles = dataFolder.listFiles((dir, name) -> name.endsWith(".dat"));
         if (roomFiles != null) {
            GameRoomManager manager = GameRoomManager.getForLevel(level);

            for (File file : roomFiles) {
               try {
                  String roomId = file.getName().substring(0, file.getName().length() - 4);
                  CompoundTag nbt = NbtIo.readCompressed(file.toPath(), NbtAccounter.unlimitedHeap());
                  GameRoom room = RoomNBTSerializer.deserialize(roomId, nbt, level.getServer());
                  if (room != null) {
                     manager.addRoom(room);
                     dataManagers.get(level).remember(roomId, RoomNBTSerializer.serialize(room));
                     LOGGER.debug("Loaded room {} from {}", roomId, file.getAbsolutePath());
                  }
               } catch (IOException e) {
                  LOGGER.error("Failed to load room data from {}", file, e);
               }
            }
         }
      }
   }

   public static void saveAllRooms(ServerLevel level) {
      RoomDataManager data = dataManagers.get(level);
      if (data == null) return;
      saveLock.lock();

      try {
         File dataFolder = getLevelDataFolder(level);
         if (!dataFolder.exists() && !dataFolder.mkdirs()) {
            LOGGER.error("Failed to create room data folder {}", dataFolder);
            return;
         }

         GameRoomManager manager = GameRoomManager.getForLevel(level);

         for (GameRoom room : manager.getAllRooms()) {
            try {
               File file = getRoomDataFile(level, room.getId());
               CompoundTag nbt = RoomNBTSerializer.serialize(room);
               CompoundTag previous = data.lastSaved(room.getId());
               if (nbt.equals(previous)) continue;
               if (previous == null && file.exists()) {
                  LOGGER.warn("Skipping an existing room file that was not loaded: {}", file);
                  continue;
               }
               NbtIo.writeCompressed(nbt, file.toPath());
               data.remember(room.getId(), nbt);
               LOGGER.debug("Saved room {} to {}", room.getId(), file.getAbsolutePath());
            } catch (IOException e) {
               LOGGER.error("Failed to save room {}", room.getId(), e);
            }
         }
      } finally {
         saveLock.unlock();
      }
   }

   @SubscribeEvent
   public static void onLevelUnload(Unload event) {
      if (event.getLevel() instanceof ServerLevel serverLevel) {
         if (serverLevel.dimension() == Level.OVERWORLD) saveAllRooms(serverLevel);
         dataManagers.remove(serverLevel);
         GameRoomManager.cleanupForLevel(serverLevel);
         LOGGER.info("Cleaned up game room data for {}", serverLevel.dimension().location());
      }
   }

   @SubscribeEvent
   public static void onWorldSave(Save event) {
      if (event.getLevel() instanceof ServerLevel serverLevel && serverLevel.dimension() == Level.OVERWORLD) {
         saveAllRooms(serverLevel);
      }
   }

   public static RoomDataManager getDataManager(ServerLevel level) {
      return dataManagers.get(level);
   }
}
