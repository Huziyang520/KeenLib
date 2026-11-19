package com.huziyang520.keenlib.drops;

import com.huziyang520.keenlib.Constants;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lets a mod change where a dying entity's loot and experience appear.
 *
 * <p>Both are created from {@code LivingEntity#position()} inside {@code dropAllDeathLoot}, so the
 * library moves the entity for the duration of that call and puts it back before returning. Nothing
 * else about the death (particles, death message, the entity's own position afterwards) changes.
 *
 * <p>Usage:
 * <pre>{@code
 * KeenDropOrigin.register("mymod", (dying, killer) -> killer == null ? null : killer.position());
 * }</pre>
 */
public final class KeenDropOrigin {

    /**
     * Picks a drop origin for a dying entity.
     */
    public interface Provider {

        /**
         * @param dying  the entity whose loot is about to drop, never {@code null}
         * @param killer the player credited with the kill, {@code null} when there is none
         * @return where loot should appear, or {@code null} to keep the vanilla position
         */
        Vec3 originFor(LivingEntity dying, Player killer);
    }

    private record Rule(String owner, Provider provider) {
    }

    private static final List<Rule> RULES = new CopyOnWriteArrayList<>();

    private KeenDropOrigin() {
    }

    /**
     * Registers a provider. Registering twice under the same owner replaces the previous one.
     */
    public static void register(String owner, Provider provider) {
        if (owner == null || provider == null) {
            return;
        }
        RULES.removeIf(rule -> rule.owner().equals(owner));
        RULES.add(new Rule(owner, provider));
    }

    /**
     * @return the first claimed origin, or {@code null} when no rule claims it
     */
    public static Vec3 resolve(LivingEntity dying) {
        if (dying == null || RULES.isEmpty()) {
            return null;
        }
        Player killer = dying.getLastHurtByPlayer();
        for (Rule rule : RULES) {
            Vec3 origin;
            try {
                origin = rule.provider().originFor(dying, killer);
            } catch (Throwable throwable) {
                Constants.LOG.error("Drop origin rule of {} failed: {}", rule.owner(), throwable.toString());
                continue;
            }
            if (origin != null) {
                return origin;
            }
        }
        return null;
    }

    public static boolean isEmpty() {
        return RULES.isEmpty();
    }
}
