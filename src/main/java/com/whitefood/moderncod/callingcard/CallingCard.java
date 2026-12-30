package com.whitefood.moderncod.callingcard;

import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.config.ModernCodConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Shared helpers describing a calling card.
 *
 * <p>A card is either a <b>built-in</b> resource ({@code textures/gui/imageN.png} shipped inside the
 * mod jar) or a <b>custom</b> image addressed by the SHA-256 of its bytes. Custom images may be PNG
 * or WebP (WebP may even be animated). Byte-level parsing lives in {@link ImageBytes}.</p>
 */
public final class CallingCard {
   public static final String NAMESPACE = ModernCodMod.MODID;
   public static final String NO_HASH = "";
   public static final int MAX_DIMENSION = ImageBytes.MAX_DIMENSION;
   public static final ResourceLocation DEFAULT_IMAGE =
      ResourceLocation.fromNamespaceAndPath(NAMESPACE, "textures/gui/default_image.png");

   private CallingCard() {
   }

   public static boolean isCustom(String hash) {
      return hash != null && !hash.isEmpty();
   }

   /** Returns whether a value is a lower-case SHA-256 hash used by the card cache. */
   public static boolean isValidHash(String hash) {
      if (hash == null || hash.length() != 64) {
         return false;
      }
      for (int i = 0; i < hash.length(); i++) {
         char c = hash.charAt(i);
         if ((c < '0' || c > '9') && (c < 'a' || c > 'f')) {
            return false;
         }
      }
      return true;
   }

   /**
    * Keeps built-in card paths inside this mod's GUI asset directory. This also makes corrupted or
    * untrusted metadata fall back to a known resource instead of constructing an unsafe path.
    */
   public static String normalizeBuiltinPath(String path) {
      if (path == null || path.isEmpty() || !path.startsWith("textures/gui/")
         || !path.endsWith(".png") || path.contains("..") || path.indexOf('\\') >= 0) {
         return DEFAULT_IMAGE.getPath();
      }
      return path;
   }

   /** Texture location of a built-in calling card, e.g. {@code moderncod:textures/gui/image4.png}. */
   public static ResourceLocation builtinTexture(String path) {
      return ResourceLocation.fromNamespaceAndPath(NAMESPACE, normalizeBuiltinPath(path));
   }

   /** Synthetic texture location a custom card is registered under at runtime. */
   public static ResourceLocation customTexture(String hash) {
      return ResourceLocation.fromNamespaceAndPath(NAMESPACE, "dynamic/callingcard/" + hash);
   }

   public static String hash(byte[] data) {
      return ImageBytes.hash(data);
   }

   public static boolean isPng(byte[] data) {
      return ImageBytes.isPng(data);
   }

   public static boolean isWebp(byte[] data) {
      return ImageBytes.isWebp(data);
   }

   public static ImageBytes.Format format(byte[] data) {
      return ImageBytes.format(data);
   }

   public static boolean isAnimatedWebp(byte[] data) {
      return ImageBytes.isAnimatedWebp(data);
   }

   public static int[] imageSize(byte[] data) {
      return ImageBytes.imageSize(data);
   }

   public static CallingCardError validate(byte[] data, int maxBytes) {
      return ImageBytes.validate(data, maxBytes);
   }

   public static Component errorMessage(CallingCardError error) {
      return switch (error) {
         case EMPTY -> Component.translatable("error.moderncod.card.empty");
         case TOO_LARGE -> Component.translatable("error.moderncod.card.too_large", ModernCodConfig.maxUploadKb());
         case INVALID_FORMAT -> Component.translatable("error.moderncod.card.invalid_format");
         case DIMENSIONS_EXCEEDED -> Component.translatable("error.moderncod.card.dimensions", MAX_DIMENSION, MAX_DIMENSION);
         case READ_FAILED -> Component.translatable("error.moderncod.card.read_failed");
         case DECODE_FAILED -> Component.translatable("error.moderncod.card.decode_failed");
         case SAVE_FAILED -> Component.translatable("error.moderncod.card.save_failed");
         case DISABLED -> Component.translatable("error.moderncod.card.disabled");
      };
   }
}
