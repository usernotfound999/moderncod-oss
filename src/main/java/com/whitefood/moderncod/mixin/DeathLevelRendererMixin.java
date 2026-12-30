package com.whitefood.moderncod.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.whitefood.moderncod.client.killcam.DeathViewController;
import com.whitefood.moderncod.client.killcam.DeathViewRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class DeathLevelRendererMixin {
    @Inject(method = "renderEntity", at = @At("HEAD"), cancellable = true)
    private void moderncod$hideLiveActors(Entity entity, double x, double y, double z, float partialTick,
                                          PoseStack stack, MultiBufferSource buffers, CallbackInfo ci) {
        DeathViewRenderer view = DeathViewController.view();
        if (view != null && view.hide(entity)) ci.cancel();
    }
}
