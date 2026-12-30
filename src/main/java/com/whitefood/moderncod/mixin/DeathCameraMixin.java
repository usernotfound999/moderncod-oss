package com.whitefood.moderncod.mixin;

import com.whitefood.moderncod.client.killcam.DeathViewController;
import com.whitefood.moderncod.client.killcam.DeathViewRenderer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class DeathCameraMixin {
    @Shadow private boolean detached;
    @Shadow protected abstract void setRotation(float yaw, float pitch, float roll);
    @Shadow protected abstract void setPosition(double x, double y, double z);
    @Shadow protected abstract void move(float zoom, float dy, float dx);
    @Shadow private float getMaxZoom(float distance) { throw new AssertionError(); }

    @Inject(method = "setup", at = @At("TAIL"))
    private void moderncod$camera(BlockGetter level, Entity entity, boolean thirdPerson, boolean mirrored,
                                  float partialTick, CallbackInfo ci) {
        DeathViewRenderer view = DeathViewController.view();
        if (view == null || (Object) this != Minecraft.getInstance().gameRenderer.getMainCamera()) return;
        DeathViewRenderer.Shot shot = view.camera();
        detached = shot.distance() > 0;
        setRotation(shot.yaw(), shot.pitch(), 0);
        setPosition(shot.x(), shot.y(), shot.z());
        if (detached) {
            float distance = getMaxZoom(shot.distance());
            if (distance < 1.2f) {
                // Near a wall, look down from above the body instead of clipping into it.
                setRotation(shot.yaw(), 75, 0);
                float overhead = getMaxZoom(shot.distance());
                if (overhead > distance) distance = overhead;
                else setRotation(shot.yaw(), shot.pitch(), 0);
            }
            move(-distance, 0, 0);
        }
    }
}
