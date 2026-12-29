package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.client.show.ShowClient;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Gösteri sürerken havada bekleyen izleyiciler ve patlamanın geçtiği yerdeki varlıklar çizilmez. */
@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
    @ModifyReturnValue(method = "shouldRender", at = @At("RETURN"))
    private boolean kulesavasi$hide(boolean shown, Entity entity) {
        return shown && !ShowClient.hides(entity);
    }
}
