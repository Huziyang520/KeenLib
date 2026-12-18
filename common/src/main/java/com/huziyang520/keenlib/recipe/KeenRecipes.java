package com.huziyang520.keenlib.recipe;

import com.huziyang520.keenlib.Constants;
import com.huziyang520.keenlib.registry.KeenRegistry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Public entry point for the KeenLib in-world recipe types.
 *
 * <p>Data packs only need the serializer ids ({@code keenlib:<kind>}); this facade exposes
 * the registered types and the currently loaded recipes to mods.
 */
public final class KeenRecipes {

    private static final Map<KeenRecipeKind, RecipeType<KeenConversionRecipe>> TYPES = new EnumMap<>(KeenRecipeKind.class);
    private static final Map<KeenRecipeKind, RecipeSerializer<KeenConversionRecipe>> SERIALIZERS = new EnumMap<>(KeenRecipeKind.class);
    private static boolean bootstrapped;

    private KeenRecipes() {
    }

    /**
     * Registers KeenLib's five recipe types and serializers. Idempotent; loader entry points call it once.
     *
     * @param eventBus the mod event bus on NeoForge, ignored on Fabric
     */
    public static synchronized void bootstrap(Object eventBus) {
        if (bootstrapped) {
            return;
        }
        KeenRegistry registry = KeenRegistry.of(Constants.MOD_ID);
        registry.bind(eventBus);
        for (KeenRecipeKind kind : KeenRecipeKind.values()) {
            RecipeType<KeenConversionRecipe> type = registry.recipeType(kind.id());
            RecipeSerializer<KeenConversionRecipe> serializer = registry.recipeSerializer(kind.id(),
                    KeenConversionRecipe.codec(kind), KeenConversionRecipe.streamCodec(kind));
            TYPES.put(kind, type);
            SERIALIZERS.put(kind, serializer);
        }
        bootstrapped = true;
    }

    public static RecipeType<KeenConversionRecipe> type(KeenRecipeKind kind) {
        RecipeType<KeenConversionRecipe> type = TYPES.get(kind);
        if (type == null) {
            throw new IllegalStateException("KeenLib recipes have not been bootstrapped");
        }
        return type;
    }

    public static RecipeSerializer<KeenConversionRecipe> serializer(KeenRecipeKind kind) {
        RecipeSerializer<KeenConversionRecipe> serializer = SERIALIZERS.get(kind);
        if (serializer == null) {
            throw new IllegalStateException("KeenLib recipes have not been bootstrapped");
        }
        return serializer;
    }

    public static List<KeenRecipeKind> kinds() {
        return List.of(KeenRecipeKind.values());
    }

    /**
     * Loaded recipes of one kind on the server, sorted by id for deterministic matching.
     */
    @SuppressWarnings("unchecked")
    public static List<RecipeHolder<KeenConversionRecipe>> recipes(ServerLevel level, KeenRecipeKind kind) {
        List<RecipeHolder<KeenConversionRecipe>> result = new ArrayList<>();
        for (RecipeHolder<?> holder : level.getServer().getRecipeManager().getRecipes()) {
            if (holder.value() instanceof KeenConversionRecipe recipe && recipe.kind() == kind) {
                result.add((RecipeHolder<KeenConversionRecipe>) holder);
            }
        }
        result.sort(Comparator.comparing(h -> h.id().identifier().toString()));
        return result;
    }

    /**
     * All loaded KeenLib in-world recipes, sorted by id.
     */
    @SuppressWarnings("unchecked")
    public static List<RecipeHolder<KeenConversionRecipe>> all(ServerLevel level) {
        List<RecipeHolder<KeenConversionRecipe>> result = new ArrayList<>();
        for (RecipeHolder<?> holder : level.getServer().getRecipeManager().getRecipes()) {
            if (holder.value() instanceof KeenConversionRecipe recipe) {
                result.add((RecipeHolder<KeenConversionRecipe>) holder);
            }
        }
        result.sort(Comparator.comparing(h -> h.id().identifier().toString()));
        return result;
    }

    /**
     * Checks whether the supplied item stacks can satisfy the recipe's item inputs.
     */
    public static boolean matches(KeenConversionRecipe recipe, List<ItemStack> available) {
        if (recipe == null || available == null) {
            return false;
        }
        int[] remaining = new int[available.size()];
        for (int i = 0; i < available.size(); i++) {
            remaining[i] = available.get(i).getCount();
        }
        for (KeenItemInput input : recipe.inputs()) {
            int need = input.count();
            for (int i = 0; i < available.size() && need > 0; i++) {
                if (remaining[i] <= 0 || !input.ingredient().test(available.get(i))) {
                    continue;
                }
                int take = Math.min(need, remaining[i]);
                remaining[i] -= take;
                need -= take;
            }
            if (need > 0) {
                return false;
            }
        }
        return true;
    }
}
