package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.client.show.Shot;
import com.cayadev.kulesavasi.client.show.ShowClient;
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Raunt sonu gösterisinde kamera oyuncudan ayrılır, sahnenin çekimini izler. */
@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setRotation(float yaw, float pitch, float roll);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void kulesavasi$film(float partial, CallbackInfo info) {
        Shot shot = ShowClient.shotInWorld();
        if (shot != null) {
            setRotation((float) shot.yaw(), (float) shot.pitch(), (float) shot.roll());
            setPosition(shot.x(), shot.y(), shot.z());
            detached = true;
        }
    }
}
