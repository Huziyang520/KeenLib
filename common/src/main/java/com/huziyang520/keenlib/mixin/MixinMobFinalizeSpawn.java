package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.mob.KeenMobEquipment;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Marks freshly spawned mobs so KeenMobEquipment can apply gear after all vanilla finalize logic. */
@Mixin(Mob.class)
public abstract class MixinMobFinalizeSpawn {

    @Inject(
            method = "finalizeSpawn(Lnet/minecraft/world/level/ServerLevelAccessor;Lnet/minecraft/world/DifficultyInstance;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/world/entity/SpawnGroupData;)Lnet/minecraft/world/entity/SpawnGroupData;",
            at = @At("HEAD"))
    private void keenlib$markFreshSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                        EntitySpawnReason reason, SpawnGroupData data,
                                        CallbackInfoReturnable<SpawnGroupData> cir) {
        KeenMobEquipment.markSpawned((Mob) (Object) this);
    }
}
