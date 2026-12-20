package com.huziyang520.keenlib.breeding;

import com.huziyang520.keenlib.Constants;
import net.minecraft.world.entity.EntityType;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lets a mod override the breeding cooldown applied by {@code AgeableMob#setAge}.
 *
 * <p>Usage:
 * <pre>{@code
 * KeenBreedingCooldowns.register("mymod", type -> type == EntityType.COW ? 2400 : -1);
 * }</pre>
 */
public final class KeenBreedingCooldowns {

    public static final int VANILLA_COOLDOWN_TICKS = 6000;

    /**
     * Decides the cooldown in ticks for an entity type.
     */
    public interface Resolver {

        /**
         * @param type the entity type being bred, never {@code null}
         * @return ticks at or above zero to override, negative to leave vanilla behaviour alone
         */
        int cooldownTicks(EntityType<?> type);
    }

    private record Rule(String owner, Resolver resolver) {
    }

    private static final List<Rule> RULES = new CopyOnWriteArrayList<>();

    private KeenBreedingCooldowns() {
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
    }

    /**
     * @return the first claimed cooldown, or {@code -1} when no rule claims the entity type
     */
    public static int resolve(EntityType<?> type) {
        if (type == null || RULES.isEmpty()) {
            return -1;
        }
        for (Rule rule : RULES) {
            int ticks;
            try {
                ticks = rule.resolver().cooldownTicks(type);
            } catch (Throwable throwable) {
                Constants.LOG.error("Breeding cooldown rule of {} failed: {}", rule.owner(), throwable.toString());
                continue;
            }
            if (ticks >= 0) {
                return ticks;
            }
        }
        return -1;
    }

    public static boolean isEmpty() {
        return RULES.isEmpty();
    }
}