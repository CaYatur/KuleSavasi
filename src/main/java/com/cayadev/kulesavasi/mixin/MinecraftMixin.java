package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.client.GunHud;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Sunucunun yalnız bu oyuncuya işaretlediği rakip duvar arkasından parlar. */
@Mixin(Minecraft.class)
abstract class MinecraftMixin {
    @ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
    private boolean kulesavasi$glow(boolean glowing, Entity entity) {
        return glowing || GunHud.glows(entity);
    }
}
