package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.headwear.KeenHeadwearRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fallback for mobs drawn by custom renderers, which bypass the vanilla living renderer pipeline. */
@Mixin(EntityRenderDispatcher.class)
abstract class MixinEntityRenderDispatcher {

    @Shadow
    public abstract EntityRenderer<?, ?> getRenderer(EntityRenderState state);

    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lnet/minecraft/client/renderer/state/level/CameraRenderState;DDDLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
                    shift = At.Shift.AFTER))
    private void keenlib$submitFallback(EntityRenderState state, CameraRenderState camera, double x, double y, double z,
                                        PoseStack poseStack, SubmitNodeCollector collector, CallbackInfo ci) {
        if (!(state instanceof LivingEntityRenderState living) || living.headItem.isEmpty()) {
            return;
        }
        EntityRenderer<?, ?> renderer = this.getRenderer(state);
        if (renderer instanceof LivingEntityRenderer<?, ?, ?>) {
            return;
        }
        KeenHeadwearRenderer.submitGeneric(living, poseStack, collector);
    }
}
