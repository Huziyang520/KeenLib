package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.breeding.KeenBreedingCooldowns;
import net.minecraft.world.entity.AgeableMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(AgeableMob.class)
public abstract class MixinAgeableMob {

    @ModifyVariable(method = "setAge(I)V", at = @At("HEAD"), argsOnly = true)
    private int keenlib$breedingCooldown(int age) {
        if (age != KeenBreedingCooldowns.VANILLA_COOLDOWN_TICKS || KeenBreedingCooldowns.isEmpty()) {
            return age;
        }
        int ticks = KeenBreedingCooldowns.resolve(((AgeableMob) (Object) this).getType());
        return ticks >= 0 ? ticks : age;
    }
}