package com.huziyang520.keenlib.recipe;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Runtime state for output protection. Infinite protection is stored on the stack so it
 * survives a pickup and re-drop; timed and until-picked-up protection belong to the entity.
 */
public final class KeenRecipeProtection {

    private static final String INFINITE_KEY = "keenlib:stormproof";
    private static final Map<ItemEntity, Long> PROTECTED = Collections.synchronizedMap(new WeakHashMap<>());

    private KeenRecipeProtection() {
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
    }

    public static void tick(ItemEntity entity) {
        if (entity == null || entity.level().isClientSide()) {
            return;
        }
        Long expiry = PROTECTED.get(entity);
        if (expiry == null) {
            return;
        }
        if (entity.isRemoved()
                || (expiry != Long.MAX_VALUE && entity.level().getGameTime() >= expiry)) {
            PROTECTED.remove(entity);
        }
    }

    /**
     * True while the entity is protected against lightning and fire/lava damage.
     */
    public static boolean isProtected(ItemEntity entity) {
        if (entity == null || entity.isRemoved()) {
            return false;
        }
        if (hasInfinite(entity.getItem())) {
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
     * Only lightning and fire/lava damage are blocked; other damage sources behave normally.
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
