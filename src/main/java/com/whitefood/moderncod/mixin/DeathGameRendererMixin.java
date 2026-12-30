package com.whitefood.moderncod.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.whitefood.moderncod.client.killcam.DeathViewController;
import com.whitefood.moderncod.client.killcam.DeathViewRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class DeathGameRendererMixin {
    @Inject(method = {"bobHurt", "bobView"}, at = @At("HEAD"), cancellable = true)
    private void moderncod$steadyCamera(PoseStack stack, float partialTick, CallbackInfo ci) {
        if (DeathViewController.view() != null) ci.cancel();
    }

    @Inject(method = "getFov", at = @At("HEAD"), cancellable = true)
    private void moderncod$fov(Camera camera, float partialTick, boolean world, CallbackInfoReturnable<Double> result) {
        DeathViewRenderer view = DeathViewController.view();
        if (view != null) result.setReturnValue(world ? view.fov() : 70.0);
    }

    @Inject(method = "renderItemInHand", at = @At("HEAD"), cancellable = true)
    private void moderncod$weapon(Camera camera, float partialTick, Matrix4f matrix, CallbackInfo ci) {
        DeathViewRenderer view = DeathViewController.view();
        if (view != null) {
            view.drawWeapon(camera);
            ci.cancel();
        }
    }

    @Inject(method = "shouldRenderBlockOutline", at = @At("HEAD"), cancellable = true)
    private void moderncod$noPicking(CallbackInfoReturnable<Boolean> result) {
        if (DeathViewController.view() != null) result.setReturnValue(false);
    }
}
