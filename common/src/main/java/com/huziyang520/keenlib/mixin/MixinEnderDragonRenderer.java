package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.headwear.KeenHeadwearRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.monster.dragon.EnderDragonModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EnderDragonRenderer;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/** The ender dragon uses a plain entity renderer, so it has no living head-item render state. */
@Mixin(EnderDragonRenderer.class)
abstract class MixinEnderDragonRenderer {

    @Shadow
    @Final
    private EnderDragonModel model;

    @Unique
    private final Map<EnderDragonRenderState, ItemStackRenderState> keenlib$headItems =
            Collections.synchronizedMap(new WeakHashMap<>());

    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/boss/enderdragon/EnderDragon;Lnet/minecraft/client/renderer/entity/state/EnderDragonRenderState;F)V",
            at = @At("TAIL"))
    private void keenlib$extractHeadItem(EnderDragon entity, EnderDragonRenderState state, float partialTicks,
                                        CallbackInfo ci) {
        ItemStack stack = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (stack.isEmpty()) {
            this.keenlib$headItems.remove(state);
            return;
        }
        ItemStackRenderState itemState = this.keenlib$headItems.computeIfAbsent(state,
                ignored -> new ItemStackRenderState());
        itemState.clear();
        Minecraft.getInstance().getItemModelResolver()
                .updateForLiving(itemState, stack, ItemDisplayContext.HEAD, entity);
    }

    @Inject(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/EnderDragonRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At("TAIL"))
    private void keenlib$submitHeadwear(EnderDragonRenderState state, PoseStack poseStack,
                                       SubmitNodeCollector collector, CameraRenderState camera, CallbackInfo ci) {
        ItemStackRenderState itemState = this.keenlib$headItems.get(state);
        if (itemState == null || itemState.isEmpty()) {
            return;
        }
        float bodyRot = state.getHistoricalPos(7).yRot();
        float tilt = (float) (state.getHistoricalPos(5).y() - state.getHistoricalPos(10).y());
        poseStack.pushPose();
        try {
            poseStack.rotateDegrees(Axis.YP, -bodyRot);
            poseStack.rotateDegrees(Axis.XP, tilt * 10.0F);
            poseStack.translate(0.0F, 0.0F, 1.0F);
            poseStack.scale(-1.0F, -1.0F, 1.0F);
            poseStack.translate(0.0F, -1.501F, 0.0F);
            KeenHeadwearRenderer.submitDetached(this.model, state, itemState, poseStack, collector);
        } finally {
            poseStack.popPose();
        }
    }
}
