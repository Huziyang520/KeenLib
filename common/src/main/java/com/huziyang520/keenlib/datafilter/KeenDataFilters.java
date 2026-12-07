package com.huziyang520.keenlib.datafilter;

import com.huziyang520.keenlib.Constants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

/**
 * Lets a mod hide single datapack registry entries, so a toggle can disable content that only exists
 * as data.
 *
 * <p>The library hooks the one place vanilla reads a whole registry in bulk: either the
 * {@code RegistryLookup} handed to {@code RecipeManager} ({@link #wrap}) or the datapack scan that
 * builds a recipe map without a registry ({@link #hideRecipe}). Today that covers the
 * {@code recipe} registry; other registries can be added behind the same API once a call site exists.
 *
 * <p>Hiding happens before the registry is materialised, so an entry is absent from the crafting map,
 * the recipe book and every lookup - not merely skipped at craft time.
 *
 * <p>Usage:
 * <pre>{@code
 * KeenDataFilters.register("mymod", Registries.RECIPE, id -> id.equals(MY_RECIPE));
 * }</pre>
 */
public final class KeenDataFilters {

    /**
     * Decides whether a single registry entry should be dropped from the registry.
     */
    public interface Rule {

        /**
         * @param entryId the entry's id, never {@code null}
         * @return {@code true} to hide the entry
         */
        boolean hide(Identifier entryId);
    }

    private record RuleEntry(String owner, Rule rule) {
    }

    private static final Map<Identifier, List<RuleEntry>> RULES = new ConcurrentHashMap<>();

    private KeenDataFilters() {
    }

    /**
     * Registers a rule for one registry. Registering twice under the same owner replaces the previous one.
     *
     * @param registry the registry whose entries the rule applies to, e.g. {@code Registries.RECIPE}
     */
    public static void register(String owner, ResourceKey<? extends Registry<?>> registry, Rule rule) {
        if (owner == null || registry == null || rule == null) {
            return;
        }
        List<RuleEntry> rules = RULES.computeIfAbsent(registry.identifier(), id -> new CopyOnWriteArrayList<>());
        rules.removeIf(entry -> entry.owner().equals(owner));
        rules.add(new RuleEntry(owner, rule));
    }

    /**
     * @return {@code true} when at least one rule for that registry hides the entry
     */
    public static boolean hide(Identifier registryId, Identifier entryId) {
        List<RuleEntry> rules = RULES.get(registryId);
        if (rules == null || entryId == null) {
            return false;
        }
        for (RuleEntry entry : rules) {
            try {
                if (entry.rule().hide(entryId)) {
                    return true;
                }
            } catch (Throwable throwable) {
                Constants.LOG.error("Data filter rule of {} failed: {}", entry.owner(), throwable.toString());
            }
        }
        return false;
    }

    /**
     * @return {@code true} when at least one rule registered for the recipe registry hides that recipe
     */
    public static boolean hideRecipe(Identifier recipeId) {
        return hide(Registries.RECIPE.identifier(), recipeId);
    }

    /**
     * Wraps a registry lookup with the rules registered for that registry.
     *
     * <p>When nothing is registered for the registry the lookup is returned untouched, so an unused
     * library costs nothing and behaves exactly like vanilla.
     */
    public static <T> HolderLookup.RegistryLookup<T> wrap(HolderLookup.RegistryLookup<T> parent) {
        Identifier registryId = parent.key().identifier();
        List<RuleEntry> rules = RULES.get(registryId);
        if (rules == null || rules.isEmpty()) {
            return parent;
        }
        return new FilteredLookup<>(parent, registryId);
    }

    public static boolean isEmpty() {
        return RULES.isEmpty();
    }

    /**
     * A pass-through view built on the loader's own {@code Delegate}, so only listing and single lookups
     * are filtered while tags, lifecycle and data maps stay exactly as the loader produced them.
     */
    private static final class FilteredLookup<T> implements HolderLookup.RegistryLookup.Delegate<T> {

        private final HolderLookup.RegistryLookup<T> parent;
        private final Identifier registryId;

        private FilteredLookup(HolderLookup.RegistryLookup<T> parent, Identifier registryId) {
            this.parent = parent;
            this.registryId = registryId;
        }

        @Override
        public HolderLookup.RegistryLookup<T> parent() {
            return this.parent;
        }

        @Override
        public Stream<Holder.Reference<T>> listElements() {
            return this.parent.listElements().filter(holder -> !hide(this.registryId, holder.key().identifier()));
        }

        @Override
        public Optional<Holder.Reference<T>> get(ResourceKey<T> id) {
            if (id != null && hide(this.registryId, id.identifier())) {
                return Optional.empty();
            }
            return this.parent.get(id);
        }
    }
}
