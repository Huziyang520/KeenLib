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
import net.minecraft.client.Minecraft;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * JEI plugin exposing KeenLib's in-world conversion recipes under five categories.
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
        if (minecraft.level == null) {
            return;
        }
        Registry<Recipe<?>> registry = minecraft.level.registryAccess().lookupOrThrow(Registries.RECIPE);
        RecipeMap recipeMap = buildRecipeMap(registry);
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
        }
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

    /**
     * 26.3+ builds the map from the synced recipe registry; 26.1-26.2 only accepted pre-wrapped holders.
     */
    private static RecipeMap buildRecipeMap(Registry<Recipe<?>> registry) {
        try {
            Method create = RecipeMap.class.getMethod("create", HolderLookup.class);
            return (RecipeMap) create.invoke(null, registry);
        } catch (NoSuchMethodException ignored) {
            // Fall through to the pre-26.3 overload.
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unable to build the client recipe map", e);
        }
        List<RecipeHolder<?>> holders = new ArrayList<>();
        for (Map.Entry<ResourceKey<Recipe<?>>, Recipe<?>> entry : registry.entrySet()) {
            holders.add(new RecipeHolder<>(entry.getKey(), entry.getValue()));
        }
        try {
            Method create = RecipeMap.class.getMethod("create", Iterable.class);
            return (RecipeMap) create.invoke(null, holders);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Unable to build the client recipe map", e);
        }
    }
}
