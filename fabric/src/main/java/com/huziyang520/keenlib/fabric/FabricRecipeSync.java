package com.huziyang520.keenlib.fabric;

import com.huziyang520.keenlib.Constants;
import com.huziyang520.keenlib.recipe.KeenRecipeKind;
import com.huziyang520.keenlib.recipe.KeenRecipes;
import net.minecraft.world.item.crafting.RecipeSerializer;

import java.lang.reflect.Method;

/**
 * Fabric API only sends recipes whose serializers were explicitly marked for synchronization;
 * without this the client (and therefore JEI) never receives KeenLib's custom recipes.
 * Reflection keeps Fabric API optional when it is not installed.
 */
final class FabricRecipeSync {

    private static final String RECIPE_SYNCHRONIZATION =
            "net.fabricmc.fabric.api.recipe.v1.sync.RecipeSynchronization";

    private FabricRecipeSync() {
    }

    static void register() {
        try {
            Class<?> api = Class.forName(RECIPE_SYNCHRONIZATION);
            Method synchronize = api.getMethod("synchronizeRecipeSerializer", RecipeSerializer.class);
            int count = 0;
            for (KeenRecipeKind kind : KeenRecipeKind.values()) {
                synchronize.invoke(null, KeenRecipes.serializer(kind));
                count++;
            }
            Constants.LOG.info("Registered {} KeenLib recipe serializers for Fabric recipe sync", count);
        } catch (ClassNotFoundException e) {
            Constants.LOG.warn("Fabric recipe sync API is not installed; KeenLib recipes will not reach JEI clients");
        } catch (Throwable t) {
            Constants.LOG.warn("Failed to register KeenLib recipe serializers for Fabric recipe sync", t);
        }
    }
}
