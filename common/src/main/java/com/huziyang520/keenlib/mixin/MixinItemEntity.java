package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.recipe.KeenRecipeProtection;
import com.huziyang520.keenlib.recipe.KeenRecipeRuntime;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Drives fire/fluid recipes and blocks lightning/fire damage on protected recipe outputs.
 */
@Mixin(ItemEntity.class)
public abstract class MixinItemEntity {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void keenlib$beforeTick(CallbackInfo ci) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (self.level() instanceof ServerLevel server && KeenRecipeRuntime.onItemTick(server, self)) {
            ci.cancel();
        }
    }

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void keenlib$hurtServer(ServerLevel level, DamageSource source, float amount,
                                    CallbackInfoReturnable<Boolean> cir) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (KeenRecipeProtection.shouldBlock(self, source)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
    private void keenlib$fireImmune(CallbackInfoReturnable<Boolean> cir) {
        ItemEntity self = (ItemEntity) (Object) this;
        if (KeenRecipeProtection.isProtected(self)) {
            cir.setReturnValue(true);
        }
    }
}
