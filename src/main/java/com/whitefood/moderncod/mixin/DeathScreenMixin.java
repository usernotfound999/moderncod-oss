package com.whitefood.moderncod.mixin;

import com.whitefood.moderncod.client.killcam.DeathViewController;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public abstract class DeathScreenMixin {
    // Both handlePlayerCombatKill and setScreen(null) consult this before immediate respawn.
    // Do not change the player's synchronized game rule or intercept the final respawn request.
    @Inject(method = "shouldShowDeathScreen", at = @At("HEAD"), cancellable = true)
    private void moderncod$deferRespawn(CallbackInfoReturnable<Boolean> result) {
        if (DeathViewController.armed((LocalPlayer) (Object) this)) result.setReturnValue(true);
    }
}
