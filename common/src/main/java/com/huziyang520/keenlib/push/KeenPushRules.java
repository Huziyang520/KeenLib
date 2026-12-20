package com.huziyang520.keenlib.push;

import com.huziyang520.keenlib.Constants;
import net.minecraft.world.entity.Entity;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lets a mod cancel collision pushing between two entities.
 *
 * <p>Usage:
 * <pre>{@code
 * KeenPushRules.register("mymod", (pushed, pusher) -> pushed instanceof Player && pusher instanceof Player);
 * }</pre>
 */
public final class KeenPushRules {

    /**
     * Decides whether a push should be cancelled.
     */
    public interface Rule {

        /**
         * @param pushed the entity whose {@code push} method is running, never {@code null}
         * @param pusher the other entity involved in the collision, never {@code null}
         * @return {@code true} to cancel the push
         */
        boolean cancelsPush(Entity pushed, Entity pusher);
    }

    private record Entry(String owner, Rule rule) {
    }

    private static final List<Entry> RULES = new CopyOnWriteArrayList<>();

    private KeenPushRules() {
    }

    /**
     * Registers a rule. Registering twice under the same owner replaces the previous one.
     */
    public static void register(String owner, Rule rule) {
        if (owner == null || rule == null) {
            return;
        }
        RULES.removeIf(entry -> entry.owner().equals(owner));
        RULES.add(new Entry(owner, rule));
    }

    public static boolean cancelsPush(Entity pushed, Entity pusher) {
        if (pushed == null || pusher == null || RULES.isEmpty()) {
            return false;
        }
        for (Entry entry : RULES) {
            try {
                if (entry.rule().cancelsPush(pushed, pusher)) {
                    return true;
                }
            } catch (Throwable throwable) {
                Constants.LOG.error("Push rule of {} failed: {}", entry.owner(), throwable.toString());
            }
        }
        return false;
    }

    public static boolean isEmpty() {
        return RULES.isEmpty();
    }
}