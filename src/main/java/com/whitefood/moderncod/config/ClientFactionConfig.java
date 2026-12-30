package com.whitefood.moderncod.config;

import com.whitefood.moderncod.faction.domain.FactionPreference;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;

/** Local choice shared by worlds and servers. Only the server assigns actual membership. */
public final class ClientFactionConfig {
   public static final ModConfigSpec SPEC;
   private static final ModConfigSpec.EnumValue<Choice> PREFERENCE;

   static {
      ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
      PREFERENCE = builder.comment("Automatically submit this preference on login. NONE is an explicit choice.")
         .translation("moderncod.configuration.factionPreference")
         .defineEnum("factionPreference", Choice.UNSET);
      SPEC = builder.build();
   }

   private ClientFactionConfig() {}

   // UNSET is local only. A player who chose NONE should never get the first-login prompt again.
   public enum Choice implements TranslatableEnum {
      UNSET(null), NONE(FactionPreference.NONE), SPECIAL_OPERATIONS(FactionPreference.SPECIAL_OPERATIONS),
      TACTICAL_CORE(FactionPreference.TACTICAL_CORE);

      private final FactionPreference preference;

      Choice(FactionPreference preference) {
         this.preference = preference;
      }

      @Override
      public Component getTranslatedName() {
         return Component.translatable(preference == null ? "gui.moderncod.faction.unset" : preference.translationKey());
      }
   }

   public static FactionPreference preference() {
      return PREFERENCE.get().preference;
   }

   public static Component preferenceName() {
      return PREFERENCE.get().getTranslatedName();
   }

   public static void save(FactionPreference choice) {
      if (choice != preference()) {
         PREFERENCE.set(Choice.valueOf(choice.name()));
         PREFERENCE.save();
      }
   }
}
