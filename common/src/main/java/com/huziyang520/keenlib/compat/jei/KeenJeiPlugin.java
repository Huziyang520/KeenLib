package com.huziyang520.keenlib.compat.jei;

import com.huziyang520.keenlib.Constants;
import com.huziyang520.keenlib.recipe.KeenConversionRecipe;
import com.huziyang520.keenlib.recipe.KeenRecipeKind;
import com.huziyang520.keenlib.recipe.KeenRecipes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.common.Internal;
import mezz.jei.common.recipes.VanillaClientRecipeLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * JEI plugin exposing KeenLib's in-world conversion recipes under five categories.
 *
 * <p>JEI keeps its own client recipe map; the client registry access has no recipe registry,
 * so recipes are read from JEI's synced map (with the vanilla loader as a fallback).
 */
@JeiPlugin
public final class KeenJeiPlugin implements IModPlugin {

    public static final Identifier UID = Identifier.fromNamespaceAndPath(Constants.MOD_ID, "jei");

    private final List<KeenRecipeCategory> categories = new ArrayList<>();

    @Override
    public Identifier getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        categories.clear();
        IGuiHelper guiHelper = registration.getJeiHelpers().getGuiHelper();
        for (KeenRecipeKind kind : KeenRecipeKind.values()) {
            KeenRecipeCategory category = new KeenRecipeCategory(kind, guiHelper);
            categories.add(category);
            registration.addRecipeCategories(category);
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        Minecraft minecraft = Minecraft.getInstance();
        RecipeMap recipeMap = resolveRecipeMap(minecraft);
        if (recipeMap.values().isEmpty()) {
            Constants.LOG.warn("JEI: no synced client recipes are available yet; KeenLib categories stay empty");
            return;
        }
        int total = 0;
        for (KeenRecipeCategory category : categories) {
            RecipeType<KeenConversionRecipe> type;
            try {
                type = KeenRecipes.type(category.kind());
            } catch (IllegalStateException e) {
                Constants.LOG.warn("KeenLib recipe types are not bootstrapped; skipping JEI recipes for {}",
                        category.kind().id());
                continue;
            }
            Collection<RecipeHolder<KeenConversionRecipe>> holders = recipeMap.byType(type);
            category.updateHeight(holders);
            registration.addRecipes(category.getRecipeType(), new ArrayList<>(holders));
            total += holders.size();
            Constants.LOG.info("JEI: {} KeenLib recipes for {}", holders.size(), category.kind().id());
        }
        Constants.LOG.info("JEI: registered {} KeenLib recipes from {} synced recipes", total, recipeMap.values().size());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (KeenRecipeCategory category : categories) {
            switch (category.kind()) {
                case ANVIL_SMASHING -> registration.addCraftingStation(category.getRecipeType(),
                        Items.ANVIL, Items.CHIPPED_ANVIL, Items.DAMAGED_ANVIL);
                case LIGHTNING -> registration.addCraftingStation(category.getRecipeType(), Items.TRIDENT);
                case FLUID_CRAFTING -> registration.addCraftingStation(category.getRecipeType(),
                        Items.WATER_BUCKET, Items.LAVA_BUCKET);
                case FIRE_TRANSMUTATION -> registration.addCraftingStation(category.getRecipeType(),
                        Items.FLINT_AND_STEEL, Items.FIRE_CHARGE);
                case EXPLOSION_TRANSMUTATION -> registration.addCraftingStation(category.getRecipeType(), Items.TNT);
            }
        }
    }

    private static RecipeMap resolveRecipeMap(Minecraft minecraft) {
        try {
            RecipeMap synced = Internal.getClientSyncedRecipes();
            if (synced != null && !synced.values().isEmpty()) {
                return synced;
            }
        } catch (Throwable t) {
            Constants.LOG.warn("JEI: could not read the synced client recipe map", t);
        }
        if (minecraft.level != null) {
            try {
                RecipeMap fallback = VanillaClientRecipeLoader.getVanillaRecipes(minecraft.level.registryAccess());
                if (fallback != null && !fallback.values().isEmpty()) {
                    return fallback;
                }
            } catch (Throwable t) {
                Constants.LOG.warn("JEI: could not load fallback vanilla recipes", t);
            }
        }
        return RecipeMap.EMPTY;
    }
}
