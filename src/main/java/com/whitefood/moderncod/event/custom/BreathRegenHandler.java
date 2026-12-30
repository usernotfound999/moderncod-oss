package com.whitefood.moderncod.event.custom;

import com.whitefood.moderncod.command.rule.ModGameRules;
import com.whitefood.moderncod.networking.ModMessages;
import com.whitefood.moderncod.networking.packet.S2CPlayerSoundsPacket;
import com.whitefood.moderncod.sound.ModSounds;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.fml.LogicalSide;

public class BreathRegenHandler {
   public static final String TAG_LAST_HURT = "breathregen_lastHurt";
   public static final String TAG_REGEN_TICKS = "breathregen_regenTicks";
   private static final int WAIT_TICKS = 120;
   private static final int REGEN_DURATION = 40;

   public BreathRegenHandler() {
   }

   public static void register() {
      NeoForge.EVENT_BUS.addListener(BreathRegenHandler::onPlayerTick);
      NeoForge.EVENT_BUS.addListener(BreathRegenHandler::onLivingHurt);
   }

   private static void onLivingHurt(LivingIncomingDamageEvent event) {
      if (event.getEntity() instanceof ServerPlayer player) {
         CompoundTag var5 = player.getPersistentData();
         long gameTime = player.level().getGameTime();
         var5.putLong(TAG_LAST_HURT, gameTime);
         var5.remove(TAG_REGEN_TICKS);
      }
   }

   private static void onPlayerTick(PlayerTickEvent.Post event) {
      if (event instanceof PlayerTickEvent.Post && !event.getEntity().level().isClientSide) {
         if (event.getEntity() instanceof ServerPlayer player && player.isAlive()) {
            if (player.level().getGameRules().getBoolean(ModGameRules.RULE_USE_BREATH_HEALTH)) {
               if (player.getTags().contains("CanBreathHealth")) {
                  CompoundTag data = player.getPersistentData();
                  long gameTime = player.level().getGameTime();
                  float health = player.getHealth();
                  float maxHealth = player.getMaxHealth();
                  if (!data.contains(TAG_LAST_HURT)) {
                     data.putLong(TAG_LAST_HURT, 0L);
                  }

                  if (data.contains(TAG_REGEN_TICKS)) {
                     int ticksLeft = data.getInt(TAG_REGEN_TICKS);
                     if (gameTime - data.getLong(TAG_LAST_HURT) < WAIT_TICKS) {
                        data.remove(TAG_REGEN_TICKS);
                     } else {
                        if (ticksLeft > 0 && health < maxHealth) {
                           float amountPerTick = (maxHealth - health) / ticksLeft;
                           player.setHealth(Math.min(maxHealth, health + amountPerTick));
                           if (!(Math.abs(player.getHealth() - maxHealth) < 0.05F) && ticksLeft > 1) {
                              data.putInt(TAG_REGEN_TICKS, ticksLeft - 1);
                           } else {
                              data.remove(TAG_REGEN_TICKS);
                           }
                        } else {
                           data.remove(TAG_REGEN_TICKS);
                        }
                     }
                  } else if (health < maxHealth && gameTime - data.getLong(TAG_LAST_HURT) >= WAIT_TICKS) {
                     data.putInt(TAG_REGEN_TICKS, REGEN_DURATION);
                     ModMessages.sendToPlayer(
                        new S2CPlayerSoundsPacket(player.getX(), player.getY(), player.getZ(), (SoundEvent)ModSounds.BREATHING.get()), player
                     );
                  }
               }
            }
         }
      }
   }
}
