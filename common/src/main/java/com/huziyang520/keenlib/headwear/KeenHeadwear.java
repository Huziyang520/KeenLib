package com.huziyang520.keenlib.headwear;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Draws any item worn in a living entity's head slot on that entity, including mobs whose renderer
 * has no vanilla {@code CustomHeadLayer}. Placement is fitted from the model's head geometry, and a
 * single entity type can be nudged through {@link #register(EntityType, HeadwearTuning)}.
 *
 * <p>Server-safe: the client renderer behind this API is only reached from the client mixin.
 */
public final class KeenHeadwear {

    private static final Map<EntityType<?>, HeadwearTuning> TUNINGS = new ConcurrentHashMap<>();

    private KeenHeadwear() {
    }

    /**
     * Registers a tuning override for one entity type. Offsets are in blocks relative to the fitted
     * head anchor, {@code scale} multiplies the fitted size and {@code yaw} is in degrees.
     */
    public static void register(EntityType<? extends LivingEntity> type, HeadwearTuning tuning) {
        if (type == null || tuning == null) {
            return;
        }
        TUNINGS.put(type, tuning);
    }

    /** Removes a tuning override, returning the entity type to pure automatic placement. */
    public static void clear(EntityType<? extends LivingEntity> type) {
        if (type != null) {
            TUNINGS.remove(type);
        }
    }

    /** The override for {@code type}, or {@link HeadwearTuning#DEFAULT} when none is registered. */
    public static HeadwearTuning tuning(EntityType<?> type) {
        if (type == null) {
            return HeadwearTuning.DEFAULT;
        }
        HeadwearTuning tuning = TUNINGS.get(type);
        return tuning == null ? HeadwearTuning.DEFAULT : tuning;
    }
}
