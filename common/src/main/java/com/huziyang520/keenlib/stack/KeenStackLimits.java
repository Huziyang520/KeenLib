package com.huziyang520.keenlib.stack;

import com.huziyang520.keenlib.Constants;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lets a mod raise or lower the maximum stack size of a given stack.
 *
 * <p>Rules are consulted from {@code ItemStack#getMaxStackSize}, the single exit every inventory,
 * container and {@code ItemStack#isStackable} check goes through, so one rule covers all of them.
 * No rule registered - or no rule claiming the stack - means vanilla behaviour, untouched.
 *
 * <p>Usage:
 * <pre>{@code
 * KeenStackLimits.register("mymod", stack -> stack.is(Items.POTION) ? 16 : 0);
 * }</pre>
 */
public final class KeenStackLimits {

    /** Highest value anyone may return; anything above is clamped, anything below 1 means "no opinion". */
    public static final int MAX_LIMIT = 99;

    /**
     * Decides a stack size for a stack.
     */
    public interface Resolver {

        /**
         * @param stack the stack being queried, never {@code null}
         * @return {@code 1..}{@link #MAX_LIMIT}{@code } to override, {@code <= 0} to leave the stack alone
         */
        int limitFor(ItemStack stack);
    }

    private record Rule(String owner, Resolver resolver) {
    }

    private static final List<Rule> RULES = new CopyOnWriteArrayList<>();

    private KeenStackLimits() {
    }

    /**
     * Registers a resolver. Registering twice under the same owner replaces the previous one, so a
     * config reload can simply call this again.
     */
    public static void register(String owner, Resolver resolver) {
        if (owner == null || resolver == null) {
            return;
        }
        RULES.removeIf(rule -> rule.owner().equals(owner));
        RULES.add(new Rule(owner, resolver));
    }

    /**
     * @return the first claimed limit, clamped into {@code 1..}{@link #MAX_LIMIT}, or {@code 0} when no rule claims it
     */
    public static int limitFor(ItemStack stack) {
        if (stack == null || RULES.isEmpty()) {
            return 0;
        }
        for (Rule rule : RULES) {
            int limit;
            try {
                limit = rule.resolver().limitFor(stack);
            } catch (Throwable throwable) {
                Constants.LOG.error("Stack limit rule of {} failed: {}", rule.owner(), throwable.toString());
                continue;
            }
            if (limit > 0) {
                return Math.min(MAX_LIMIT, limit);
            }
        }
        return 0;
    }

    public static boolean isEmpty() {
        return RULES.isEmpty();
    }
}
