package com.huziyang520.keenlib.compost;

import com.huziyang520.keenlib.Constants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.Compostable;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lets a mod make items compostable through the item data component initializer.
 *
 * <p>Usage:
 * <pre>{@code
 * KeenCompostables.register("mymod", item -> item == Items.SKELETON_SKULL ? 1 : 0);
 * }</pre>
 */
public final class KeenCompostables {

    /**
     * Decides how many compost layers an item adds.
     */
    public interface Resolver {

        /**
         * @param item the item being checked, never {@code null}
         * @return layers above zero to override, {@code <= 0} to leave the item alone
         */
        int layersFor(Item item);
    }

    private record Rule(String owner, Resolver resolver) {
    }

    private static final List<Rule> RULES = new CopyOnWriteArrayList<>();
    private static final Set<Item> HOOKED = ConcurrentHashMap.newKeySet();

    private KeenCompostables() {
    }

    /**
     * Registers a resolver. Registering twice under the same owner replaces the previous one.
     */
    public static void register(String owner, Resolver resolver) {
        if (owner == null || resolver == null) {
            return;
        }
        RULES.removeIf(rule -> rule.owner().equals(owner));
        RULES.add(new Rule(owner, resolver));
        hookRegisteredItems();
    }

    private static void hookRegisteredItems() {
        for (Item item : BuiltInRegistries.ITEM) {
            if (!HOOKED.add(item)) {
                continue;
            }
            BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.add(item.builtInRegistryHolder().key(),
                    (components, context, key) -> {
                        int layers = layersFor(item);
                        if (layers > 0) {
                            components.set(DataComponents.COMPOSTABLE,
                                    new Compostable(new ResolvableInt.Constant(layers)));
                        }
                    });
        }
    }

    /**
     * @return the first claimed layer count, or {@code 0} when no rule claims the item
     */
    public static int layersFor(Item item) {
        if (item == null || RULES.isEmpty()) {
            return 0;
        }
        for (Rule rule : RULES) {
            int layers;
            try {
                layers = rule.resolver().layersFor(item);
            } catch (Throwable throwable) {
                Constants.LOG.error("Compostable rule of {} failed: {}", rule.owner(), throwable.toString());
                continue;
            }
            if (layers > 0) {
                return layers;
            }
        }
        return 0;
    }

    public static boolean isEmpty() {
        return RULES.isEmpty();
    }
}