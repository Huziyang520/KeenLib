package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.recipe.KeenRecipeRuntime;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Converts matching items before an explosion damages entities and delivers outputs after it.
 */
@Mixin(ServerExplosion.class)
public abstract class MixinServerExplosion {

    @Inject(method = "explode", at = @At("HEAD"))
    private void keenlib$beforeExplode(CallbackInfoReturnable<Integer> cir) {
        ServerExplosion self = (ServerExplosion) (Object) this;
        KeenRecipeRuntime.prepareExplosion(self.level(), self);
    }

    @Inject(method = "explode", at = @At("RETURN"))
    private void keenlib$afterExplode(CallbackInfoReturnable<Integer> cir) {
        ServerExplosion self = (ServerExplosion) (Object) this;
        KeenRecipeRuntime.finishExplosion(self.level(), self);
    }
}
