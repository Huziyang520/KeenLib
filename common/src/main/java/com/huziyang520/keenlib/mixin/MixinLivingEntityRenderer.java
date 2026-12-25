package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.headwear.KeenHeadwearRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Renders worn head items on living entities whose renderer has no vanilla {@code CustomHeadLayer}. */
@Mixin(LivingEntityRenderer.class)
public class MixinLivingEntityRenderer {

    @Shadow
    protected List<RenderLayer<LivingEntityRenderState, EntityModel<? super LivingEntityRenderState>>> layers;

    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;popPose()V"),
            require = 1)
    private void keenlib$submitHeadwear(LivingEntityRenderState state, PoseStack poseStack,
                                        SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        if (state.headItem.isEmpty()) {
            return;
        }
        for (RenderLayer<?, ?> layer : this.layers) {
            if (layer instanceof CustomHeadLayer<?, ?>) {
                return;
            }
        }
        KeenHeadwearRenderer.submit((LivingEntityRenderer<?, ?, ?>) (Object) this, state, poseStack, collector);
    }
}
