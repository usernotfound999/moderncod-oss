package com.whitefood.moderncod.command.scoreboard;

import com.whitefood.moderncod.ModernCodMod;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCriteriaTriggers {
   public static final DeferredRegister<CriterionTrigger<?>> TRIGGER_TYPES = DeferredRegister.create(Registries.TRIGGER_TYPE, ModernCodMod.MODID);
   public static final DeferredHolder<CriterionTrigger<?>, CustomTrigger> COD_XP = TRIGGER_TYPES.register(
      "codxp", () -> new CustomTrigger(ModernCodMod.MODID + ":codxp")
   );

   public ModCriteriaTriggers() {
   }

   public static void register(IEventBus modEventBus) {
      TRIGGER_TYPES.register(modEventBus);
   }
}
