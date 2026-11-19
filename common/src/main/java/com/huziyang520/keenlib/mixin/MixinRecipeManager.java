package com.huziyang520.keenlib.mixin;

import com.huziyang520.keenlib.datafilter.KeenDataFilters;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * {@code RecipeManager} only reads the recipe registry here before building its map, so filtering this
 * one lookup keeps a hidden entry out of every later lookup instead of skipping it at craft time.
 */
@Mixin(RecipeManager.class)
public abstract class MixinRecipeManager {

    @Redirect(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/HolderLookup$Provider;lookupOrThrow(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/core/HolderLookup$RegistryLookup;"))
    private HolderLookup.RegistryLookup<Recipe<?>> keenlib$filterRecipeLookup(
            HolderLookup.Provider provider, ResourceKey<? extends Registry<? extends Recipe<?>>> key) {
        return KeenDataFilters.wrap(provider.lookupOrThrow(key));
    }
}
