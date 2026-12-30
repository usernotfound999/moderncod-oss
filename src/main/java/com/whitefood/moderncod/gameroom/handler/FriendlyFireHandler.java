package com.whitefood.moderncod.gameroom.handler;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.whitefood.moderncod.ModernCodMod;
import com.whitefood.moderncod.faction.FactionManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = ModernCodMod.MODID)
public final class FriendlyFireHandler {
   private FriendlyFireHandler() {}

   private static boolean blockPvp(Entity source, Entity target) {
      if (!(source instanceof ServerPlayer attacker) || !(target instanceof ServerPlayer victim)
         || attacker == victim || attacker.serverLevel() != victim.serverLevel()) return false;
      var manager = FactionManager.get(attacker.serverLevel().getServer());
      if (!manager.online(attacker.getUUID()) || !manager.online(victim.getUUID())) return false;
      // Waiting and suspended players do not participate in PvP. Environmental and mob damage are unchanged.
      if (manager.getFaction(attacker.getUUID()) == null || manager.getFaction(victim.getUUID()) == null) return true;
      return manager.sameFaction(attacker.getUUID(), victim.getUUID());
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public static void onGunHit(EntityHurtByGunEvent.Pre event) {
      // Cancel before ModEvents sends a shield break, hit marker or sound.
      if (blockPvp(event.getAttacker(), event.getHurtEntity())) event.setCanceled(true);
   }

   @SubscribeEvent(priority = EventPriority.HIGHEST)
   public static void onLivingHurt(LivingIncomingDamageEvent event) {
      if (blockPvp(event.getSource().getEntity(), event.getEntity())) event.setCanceled(true);
   }
}
