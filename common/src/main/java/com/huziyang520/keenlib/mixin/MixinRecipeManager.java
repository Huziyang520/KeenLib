package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.datafilter.KeenDataFilters;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.SortedMap;
import java.util.function.BiConsumer;

/**
 * Hides filtered entries before the recipe map exists, so they are missing from crafting, the recipe
 * book and every lookup rather than skipped at craft time. The two hooks cover the two generations:
 * the recipe registry lookup in the constructor, and the datapack scan in {@code prepare}; each is
 * {@code require = 0} so the generation a version does not have is skipped instead of failing.
 */
@Mixin(RecipeManager.class)
public abstract class MixinRecipeManager {

    @Redirect(method = "<init>", require = 0,
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/core/HolderLookup$Provider;lookupOrThrow(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/HolderLookup$RegistryLookup;"))
    private HolderLookup.RegistryLookup<Recipe<?>> keenlib$filterRecipeLookup(
            HolderLookup.Provider provider, ResourceKey<? extends Registry<? extends Recipe<?>>> key) {
        return KeenDataFilters.wrap(provider.lookupOrThrow(key));
    }

    @Redirect(method = "prepare", require = 0,
            at = @At(value = "INVOKE", target = "Ljava/util/SortedMap;forEach(Ljava/util/function/BiConsumer;)V"))
    private void keenlib$filterScannedRecipes(SortedMap<Identifier, Recipe<?>> scanned,
                                              BiConsumer<Identifier, Recipe<?>> collector) {
        scanned.forEach((id, recipe) -> {
            if (!KeenDataFilters.hideRecipe(id)) {
                collector.accept(id, recipe);
            }
        });
    }
}
