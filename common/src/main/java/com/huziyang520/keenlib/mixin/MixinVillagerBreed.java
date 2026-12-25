package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.mob.KeenMobEquipment;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Breeding constructs villagers directly, bypassing {@code EntityType.create}. */
@Mixin(Villager.class)
abstract class MixinVillagerBreed {

    @Inject(
            method = "getBreedOffspring(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/AgeableMob;)Lnet/minecraft/world/entity/npc/villager/Villager;",
            at = @At("RETURN"))
    private void keenlib$markOffspring(ServerLevel level, AgeableMob partner, CallbackInfoReturnable<Villager> cir) {
        if (cir.getReturnValue() instanceof Villager child) {
            KeenMobEquipment.markSpawned(child);
        }
    }
}
