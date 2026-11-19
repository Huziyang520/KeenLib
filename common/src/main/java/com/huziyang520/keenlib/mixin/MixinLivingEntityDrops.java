package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.drops.KeenDropOrigin;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Loot items and experience are both created from {@code this.position()} inside
 * {@code dropAllDeathLoot}, so moving the entity for that one call relocates both at once. The
 * position is restored before returning, which keeps particles, the death message and every later
 * use of the position untouched.
 */
@Mixin(LivingEntity.class)
public class MixinLivingEntityDrops {

    @Unique
    private Vec3 keenlib$dropOrigin;

    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
    private void keenlib$moveDrops(ServerLevel level, DamageSource source, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        this.keenlib$dropOrigin = null;
        Vec3 origin = KeenDropOrigin.resolve(self);
        if (origin == null) {
            return;
        }
        this.keenlib$dropOrigin = self.position();
        self.setPos(origin.x, origin.y, origin.z);
    }

    @Inject(method = "dropAllDeathLoot", at = @At("RETURN"))
    private void keenlib$restorePosition(ServerLevel level, DamageSource source, CallbackInfo ci) {
        Vec3 origin = this.keenlib$dropOrigin;
        if (origin == null) {
            return;
        }
        this.keenlib$dropOrigin = null;
        ((LivingEntity) (Object) this).setPos(origin.x, origin.y, origin.z);
    }
}
