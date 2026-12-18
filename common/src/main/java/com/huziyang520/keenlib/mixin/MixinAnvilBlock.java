package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.recipe.KeenRecipeRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Runs anvil-smashing recipes after a falling anvil has landed and placed its block.
 */
@Mixin(AnvilBlock.class)
public abstract class MixinAnvilBlock {

    @Inject(method = "onLand", at = @At("TAIL"))
    private void keenlib$onLand(Level level, BlockPos pos, BlockState state, BlockState landing,
                                FallingBlockEntity entity, CallbackInfo ci) {
        if (level instanceof ServerLevel server) {
            KeenRecipeRuntime.onAnvilLand(server, pos, entity);
        }
    }
}
