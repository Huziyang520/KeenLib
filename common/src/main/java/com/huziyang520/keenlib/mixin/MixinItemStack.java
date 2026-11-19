package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.stack.KeenStackLimits;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * NeoForge patches a concrete {@code getMaxStackSize} onto {@code ItemStack}; vanilla only has it as an
 * interface default, so this injector is declared optional and {@code MixinItemInstance} covers that case.
 */
@Mixin(ItemStack.class)
public class MixinItemStack {

    @Inject(method = "getMaxStackSize", at = @At("RETURN"), cancellable = true, require = 0)
    private void keenlib$overrideStackLimit(CallbackInfoReturnable<Integer> cir) {
        if (KeenStackLimits.isEmpty()) {
            return;
        }
        int limit = KeenStackLimits.limitFor((ItemStack) (Object) this);
        if (limit > 0) {
            cir.setReturnValue(limit);
        }
    }
}
