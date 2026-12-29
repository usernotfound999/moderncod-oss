package com.whitefood.moderncod.callingcard;

import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.config.ModernCodConfig;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Server-side, content-addressed, on-disk cache of custom calling card images.
 *
 * <p>Files are stored as {@code <hash>.png} inside {@code <gameDir>/moderncod/calling_card_cache}.
 * Only the bytes are kept on disk: the per-player "currently equipped" reference lives in that
 * player's persistent data (see {@code PlayerImageManager}).</p>
 */
public final class CallingCardStorage {
   private static final String CACHE_DIR = "moderncod/calling_card_cache";
   private static final String[] EXTENSIONS = {".png", ".webp"};

   private CallingCardStorage() {
   }

   public static Path directory() {
      Path dir = FMLPaths.GAMEDIR.get().resolve(CACHE_DIR);
      try {
         Files.createDirectories(dir);
      } catch (IOException e) {
         throw new UncheckedIOException("Could not create calling card cache directory", e);
      }
      return dir;
   }

   private static Path fileFor(String hash, String extension) {
      return directory().resolve(hash + extension);
   }

   /** @return the existing cache file for {@code hash} (either extension), or {@code null}. */
   private static Path existingFile(String hash) {
      if (!CallingCard.isValidHash(hash)) {
         return null;
      }
      for (String extension : EXTENSIONS) {
         Path file = fileFor(hash, extension);
         if (Files.isRegularFile(file)) {
            return file;
         }
      }
      return null;
   }

   public static boolean exists(String hash) {
      try {
         return existingFile(hash) != null;
      } catch (RuntimeException e) {
         ModernCodMod.LOGGER.warn("[moderncod] Failed to inspect calling card {}: {}", hash, e.toString());
         return false;
      }
   }

   /** @return the cached bytes, or {@code null} when the hash is unknown. */
   public static byte[] load(String hash) {
      try {
         Path file = existingFile(hash);
         if (file == null) {
            return null;
         }
         byte[] data = Files.readAllBytes(file);
         if (!hash.equals(CallingCard.hash(data))) {
            ModernCodMod.LOGGER.warn("[moderncod] Removing corrupt calling card cache file {}", file);
            Files.deleteIfExists(file);
            return null;
         }
         touch(file);
         return data;
      } catch (IOException | RuntimeException e) {
         ModernCodMod.LOGGER.warn("[moderncod] Failed to read calling card {}: {}", hash, e.toString());
         return null;
      }
   }

   private static void touch(Path file) {
      try {
         Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis()));
      } catch (IOException e) {
         ModernCodMod.LOGGER.debug("[moderncod] Failed to update calling card timestamp {}: {}", file, e.toString());
      }
   }

   /**
    * Stores the bytes atomically, returning {@code true} when the cache now contains the hash.
    * Writing through a temporary file prevents a failed upload or server crash from leaving a
    * truncated file under a valid-looking hash.
    */
   public static boolean store(String hash, byte[] data) {
      if (!CallingCard.isValidHash(hash) || data == null || data.length == 0
         || !hash.equals(CallingCard.hash(data))) {
         return false;
      }
      Path temporary = null;
      try {
         Path existing = existingFile(hash);
         String extension = existing != null
            ? extensionOf(existing)
            : ImageBytes.format(data) == ImageBytes.Format.WEBP ? ".webp" : ".png";
         Path file = fileFor(hash, extension);
         temporary = Files.createTempFile(directory(), hash + "-", ".tmp");
         Files.write(temporary, data);
         try {
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
         } catch (java.nio.file.AtomicMoveNotSupportedException e) {
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
         }
         touch(file);
         return true;
      } catch (IOException | RuntimeException e) {
         ModernCodMod.LOGGER.warn("[moderncod] Failed to store calling card {}: {}", hash, e.toString());
         return false;
      } finally {
         if (temporary != null) {
            try {
               Files.deleteIfExists(temporary);
            } catch (IOException e) {
               ModernCodMod.LOGGER.debug("[moderncod] Failed to remove temporary calling card file {}: {}",
                  temporary, e.toString());
            }
         }
      }
   }

   private static String extensionOf(Path file) {
      String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
      return name.endsWith(".webp") ? ".webp" : ".png";
   }

   /**
    * Deletes the least recently used files until the cache fits inside the configured budget.
    *
    * @param protectedHashes hashes currently used by online players; never evicted
    */
   public static void enforceLimit(Set<String> protectedHashes) {
      long cap = ModernCodConfig.maxCacheBytes();
      List<Path> files = listFiles();
      long total = files.stream().mapToLong(CallingCardStorage::sizeOf).sum();
      if (total <= cap) {
         return;
      }
      files.sort(Comparator.comparingLong(CallingCardStorage::lastModified));
      for (Path file : files) {
         if (total <= cap) {
            break;
         }
         String name = file.getFileName().toString();
         int dot = name.lastIndexOf('.');
         String hash = dot > 0 ? name.substring(0, dot) : name;
         if (protectedHashes != null && protectedHashes.contains(hash)) {
            continue;
         }
         long size = sizeOf(file);
         try {
            if (Files.deleteIfExists(file)) {
               total -= size;
            }
         } catch (IOException e) {
            ModernCodMod.LOGGER.warn("[moderncod] Failed to evict calling card {}: {}", hash, e.toString());
         }
      }
   }

   private static List<Path> listFiles() {
      List<Path> result = new ArrayList<>();
      try (Stream<Path> stream = Files.list(directory())) {
         stream.filter(Files::isRegularFile).filter(CallingCardStorage::isCacheFile).forEach(result::add);
      } catch (IOException | RuntimeException e) {
         ModernCodMod.LOGGER.warn("[moderncod] Failed to list calling card cache: {}", e.toString());
      }
      return result;
   }

   private static boolean isCacheFile(Path file) {
      String name = file.getFileName().toString();
      int dot = name.lastIndexOf('.');
      if (dot <= 0) {
         return false;
      }
      String extension = name.substring(dot).toLowerCase(Locale.ROOT);
      return (".png".equals(extension) || ".webp".equals(extension))
         && CallingCard.isValidHash(name.substring(0, dot));
   }

   private static long sizeOf(Path file) {
      try {
         return Files.size(file);
      } catch (IOException e) {
         return 0L;
      }
   }

   private static long lastModified(Path file) {
      try {
         return Files.getLastModifiedTime(file).toMillis();
      } catch (IOException e) {
         return 0L;
      }
   }
}
