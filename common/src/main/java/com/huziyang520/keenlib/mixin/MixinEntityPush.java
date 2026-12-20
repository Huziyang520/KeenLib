package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.push.KeenPushRules;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class MixinEntityPush {

    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void keenlib$preventPush(Entity entity, CallbackInfo ci) {
        if (KeenPushRules.isEmpty()) {
            return;
        }
        if (KeenPushRules.cancelsPush((Entity) (Object) this, entity)) {
            ci.cancel();
        }
    }
}