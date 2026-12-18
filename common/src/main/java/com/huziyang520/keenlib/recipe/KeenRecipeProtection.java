package com.huziyang520.keenlib.recipe;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Runtime state for output protection. Infinite protection is stored on the stack so it
 * survives a pickup and re-drop; timed and until-picked-up protection belong to the entity.
 * Protected entities are also marked invulnerable and kept from burning so lightning and
 * explosion events cannot destroy outputs before the protection window ends.
 */
public final class KeenRecipeProtection {

    private static final String INFINITE_KEY = "keenlib:stormproof";
    private static final Map<ItemEntity, Long> PROTECTED = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Set<ItemEntity> EVENT_PROTECTED = identitySet();
    private static final Set<ItemEntity> INVULNERABLE_BY_US = identitySet();
    private static final Method GET_INVULNERABLE = findMethod("isPermanentlyInvulnerable", "isInvulnerable");
    private static final Method SET_INVULNERABLE = findMethod("setPermanentlyInvulnerable", "setInvulnerable",
            boolean.class);

    private KeenRecipeProtection() {
    }

    private static Set<ItemEntity> identitySet() {
        return Collections.newSetFromMap(new IdentityHashMap<>());
    }

    private static Method findMethod(String primary, String fallback, Class<?>... parameters) {
        for (String name : new String[]{primary, fallback}) {
            try {
                return ItemEntity.class.getMethod(name, parameters);
            } catch (NoSuchMethodException ignored) {
                // Try the next name; 26.3 renamed setInvulnerable to setPermanentlyInvulnerable.
            }
        }
        return null;
    }

    private static boolean isMarkedInvulnerable(ItemEntity entity) {
        if (GET_INVULNERABLE == null) {
            return false;
        }
        try {
            return Boolean.TRUE.equals(GET_INVULNERABLE.invoke(entity));
        } catch (ReflectiveOperationException e) {
            return false;
        }
    }

    private static void setMarkedInvulnerable(ItemEntity entity, boolean value) {
        if (SET_INVULNERABLE == null) {
            return;
        }
        try {
            SET_INVULNERABLE.invoke(entity, value);
        } catch (ReflectiveOperationException e) {
            // Leave the entity untouched if the runtime API does not expose either setter.
        }
    }

    public static void markInfinite(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putBoolean(INFINITE_KEY, true));
    }

    public static boolean hasInfinite(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag()
                .getBooleanOr(INFINITE_KEY, false);
    }

    public static void activate(ItemEntity entity, KeenOutputProtection protection) {
        if (entity == null || protection == null || protection.isNone()) {
            return;
        }
        switch (protection.mode()) {
            case TIMED -> PROTECTED.put(entity, entity.level().getGameTime() + protection.ticks());
            case UNTIL_PICKED_UP -> PROTECTED.put(entity, Long.MAX_VALUE);
            case INFINITE -> {
                ItemStack stack = entity.getItem();
                markInfinite(stack);
                entity.setItem(stack);
            }
            default -> {
            }
        }
        apply(entity);
    }

    /**
     * Temporarily protects an input entity while a lightning bolt or explosion is resolving.
     */
    public static void beginEvent(ItemEntity entity) {
        if (entity == null || entity.isRemoved()) {
            return;
        }
        EVENT_PROTECTED.add(entity);
        apply(entity);
    }

    /**
     * Ends the temporary event protection; output protection and infinite stack marks still apply.
     * Inputs that survived a failed conversion stay protected until picked up, so the event
     * itself (lightning fire, blast) cannot destroy ingredients that were meant to be converted.
     */
    public static void endEvent(ItemEntity entity) {
        if (entity == null) {
            return;
        }
        EVENT_PROTECTED.remove(entity);
        if (!entity.isRemoved()) {
            PROTECTED.put(entity, Long.MAX_VALUE);
        }
        apply(entity);
    }

    public static void tick(ItemEntity entity) {
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        Long expiry = PROTECTED.get(entity);
        if (expiry != null && (entity.isRemoved()
                || (expiry != Long.MAX_VALUE && entity.level().getGameTime() >= expiry))) {
            PROTECTED.remove(entity);
        }
        apply(entity);
    }

    /**
     * Synchronises the entity flags with the current protection state. Called at the start of
     * every item tick so re-dropped infinite stacks and expired timers take effect immediately.
     */
    public static void apply(ItemEntity entity) {
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        if (isProtected(entity)) {
            if (!isMarkedInvulnerable(entity)) {
                setMarkedInvulnerable(entity, true);
                INVULNERABLE_BY_US.add(entity);
            }
            if (entity.getRemainingFireTicks() > 0) {
                entity.setRemainingFireTicks(0);
            }
        } else if (INVULNERABLE_BY_US.remove(entity)) {
            setMarkedInvulnerable(entity, false);
        }
    }

    /**
     * True while the entity is protected against lightning, fire/lava and explosion damage.
     */
    public static boolean isProtected(ItemEntity entity) {
        if (entity == null || entity.isRemoved()) {
            return false;
        }
        if (hasInfinite(entity.getItem())) {
            return true;
        }
        if (EVENT_PROTECTED.contains(entity)) {
            return true;
        }
        Long expiry = PROTECTED.get(entity);
        if (expiry == null) {
            return false;
        }
        if (expiry != Long.MAX_VALUE && entity.level().getGameTime() >= expiry) {
            PROTECTED.remove(entity);
            return false;
        }
        return true;
    }

    /**
     * Only lightning and fire/lava damage are filtered here; invulnerability covers the rest
     * while a protection window is active.
     */
    public static boolean shouldBlock(ItemEntity entity, DamageSource source) {
        if (source == null) {
            return false;
        }
        if (!source.is(DamageTypeTags.IS_LIGHTNING) && !source.is(DamageTypeTags.IS_FIRE)) {
            return false;
        }
        return isProtected(entity);
    }
}
