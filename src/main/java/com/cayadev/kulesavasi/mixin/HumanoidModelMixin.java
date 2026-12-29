package com.cayadev.kulesavasi.mixin;

import com.cayadev.kulesavasi.client.show.DancePose;
import com.cayadev.kulesavasi.client.show.Puppets;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Sahnedeki oyuncunun gövdesine ve zırhına dansın duruşunu verir. Başka hiçbir varlığa dokunmaz. */
@Mixin(HumanoidModel.class)
abstract class HumanoidModelMixin {
    @Shadow
    @Final
    public ModelPart head;
    @Shadow
    @Final
    public ModelPart body;
    @Shadow
    @Final
    public ModelPart rightArm;
    @Shadow
    @Final
    public ModelPart leftArm;
    @Shadow
    @Final
    public ModelPart rightLeg;
    @Shadow
    @Final
    public ModelPart leftLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"))
    private void kulesavasi$dance(HumanoidRenderState state, CallbackInfo info) {
        DancePose pose = state.getRenderData(Puppets.POSE);
        if (pose != null) {
            Puppets.apply(pose, head, body, rightArm, leftArm, rightLeg, leftLeg);
        }
    }
}
