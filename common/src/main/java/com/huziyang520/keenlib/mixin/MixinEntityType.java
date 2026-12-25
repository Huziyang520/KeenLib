package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.mob.KeenMobEquipment;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntitySpawnRequest;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Marks every freshly created mob, including breeding offspring and mobs that skip finalizeSpawn. */
@Mixin(EntityType.class)
abstract class MixinEntityType {

    @Inject(
            method = "create(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/EntitySpawnRequest;)Lnet/minecraft/world/entity/Entity;",
            at = @At("RETURN"))
    private void keenlib$markCreated(Level level, EntitySpawnRequest request,
                                     CallbackInfoReturnable<Entity> cir) {
        if (!(cir.getReturnValue() instanceof Mob mob) || request == null) {
            return;
        }
        EntitySpawnReason reason = request.reason();
        if (reason != EntitySpawnReason.LOAD && reason != EntitySpawnReason.DIMENSION_TRAVEL) {
            KeenMobEquipment.markSpawned(mob);
        }
    }
}
