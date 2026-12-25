package com.huziyang520.keenlib.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keeps vanilla's skull rendering but lets the shared headwear layer place the worn item. */
@Mixin(CustomHeadLayer.class)
public abstract class MixinCustomHeadLayer {

    @Inject(method = "submit", at = @At("HEAD"), cancellable = true)
    private void keenlib$skipItemHead(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords,
                                      LivingEntityRenderState state, float yRot, float xRot, CallbackInfo ci) {
        if (!state.headItem.isEmpty() && state.wornHeadType == null) {
            ci.cancel();
        }
    }
}
