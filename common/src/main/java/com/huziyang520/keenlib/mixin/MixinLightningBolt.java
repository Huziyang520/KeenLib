package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.recipe.KeenRecipeRuntime;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Consumes lightning-recipe inputs before the bolt damages entities and spawns outputs after the tick.
 */
@Mixin(LightningBolt.class)
public abstract class MixinLightningBolt {

    @Shadow
    private int life;

    @Inject(method = "tick", at = @At("HEAD"))
    private void keenlib$beforeTick(CallbackInfo ci) {
        LightningBolt self = (LightningBolt) (Object) this;
        if (this.life == 2 && self.level() instanceof ServerLevel server) {
            KeenRecipeRuntime.prepareLightning(server, self);
        }
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void keenlib$afterTick(CallbackInfo ci) {
        LightningBolt self = (LightningBolt) (Object) this;
        if (self.level() instanceof ServerLevel server) {
            KeenRecipeRuntime.finishLightning(server, self);
        }
    }
}
