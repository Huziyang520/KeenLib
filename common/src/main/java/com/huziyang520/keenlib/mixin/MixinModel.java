package com.huziyang520.keenlib.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.npc.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * Hides a non-humanoid model's own hat part while a worn head item covers it, so the two do not
 * z-fight. Humanoid skin layers keep their outer hat cube untouched.
 */
@Mixin(Model.class)
public abstract class MixinModel {

    private static final Map<Model<?>, Optional<ModelPart>> KEENLIB_HATS =
            Collections.synchronizedMap(new WeakHashMap<>());

    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void keenlib$toggleHat(Object state, CallbackInfo ci) {
        if (!(state instanceof LivingEntityRenderState living)) {
            return;
        }
        Object self = this;
        if (self instanceof HumanoidModel<?> || self instanceof VillagerModel) {
            return;
        }
        Model<?> model = (Model<?>) self;
        ModelPart hat = KEENLIB_HATS.computeIfAbsent(model,
                m -> Optional.ofNullable(m.root().createPartLookup().apply("hat"))).orElse(null);
        if (hat != null) {
            hat.visible = living.headItem.isEmpty();
        }
    }
}
