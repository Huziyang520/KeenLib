package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.stack.KeenStackLimits;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Vanilla keeps {@code getMaxStackSize} as a default method on {@code ItemInstance} and {@code ItemStack}
 * does not declare it, so the loader that leaves the class untouched can only be hooked here. The injector
 * requires zero matches, which keeps it inert on a loader whose {@code ItemStack} overrides the method.
 */
@Mixin(ItemInstance.class)
public interface MixinItemInstance {

    @Inject(method = "getMaxStackSize", at = @At("RETURN"), cancellable = true, require = 0)
    private void keenlib$overrideStackLimit(CallbackInfoReturnable<Integer> cir) {
        ItemInstance self = (ItemInstance) (Object) this;
        if (!(self instanceof ItemStack stack)) {
            return;
        }
        int limit = KeenStackLimits.limitFor(stack);
        if (limit > 0) {
            cir.setReturnValue(limit);
        }
    }
}
