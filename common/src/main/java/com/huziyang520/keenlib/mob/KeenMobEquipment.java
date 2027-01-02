package com.huziyang520.keenlib.mob;

import com.huziyang520.keenlib.Constants;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;

import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.DoubleSupplier;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Gives matching mobs equipment once, when they spawn. Rules are evaluated after the mob finishes
 * spawning and joining the server level, so vanilla's own equipment rolls cannot replace the result.
 */
public final class KeenMobEquipment {

    private record Rule(Predicate<LivingEntity> target, EquipmentSlot slot, Supplier<ItemStack> stack,
                        DoubleSupplier chance) {
    }

    private static final List<Rule> RULES = new CopyOnWriteArrayList<>();
    private static final ReferenceQueue<Mob> FRESH_QUEUE = new ReferenceQueue<>();
    private static final Set<FreshMob> FRESH = new HashSet<>();

    private KeenMobEquipment() {
    }

    /**
     * Registers one rule; {@code chance} is 0..1 and is only read when a mob of {@code target} spawns.
     */
    public static void register(Predicate<LivingEntity> target, EquipmentSlot slot, Supplier<ItemStack> stack,
                                DoubleSupplier chance) {
        if (target == null || slot == null || stack == null || chance == null) {
            return;
        }
        RULES.add(new Rule(target, slot, stack, chance));
    }

    /** True for vanilla humanoid monsters: zombies, skeletons, illagers, piglins and witches. */
    public static boolean isHumanoidMonster(LivingEntity entity) {
        return entity instanceof Monster && (entity instanceof Zombie || entity instanceof AbstractSkeleton
                || entity instanceof AbstractIllager || entity instanceof AbstractPiglin || entity instanceof Witch);
    }

    /** Called when {@code Mob.finalizeSpawn} starts; only freshly created mobs pass through it. */
    public static void markSpawned(Mob mob) {
        if (mob == null) {
            return;
        }
        synchronized (FRESH) {
            expungeFresh();
            FRESH.add(new FreshMob(mob));
        }
    }

    /** Called from the loader's entity-join hook; ignores mobs that did not pass through spawn finalization. */
    public static void applyOnJoin(Mob mob) {
        if (mob == null) {
            return;
        }
        boolean fresh;
        synchronized (FRESH) {
            expungeFresh();
            fresh = FRESH.remove(new FreshMob(mob));
        }
        if (!fresh || mob.level().isClientSide()) {
            return;
        }
        for (Rule rule : RULES) {
            try {
                if (!rule.target().test(mob)) {
                    continue;
                }
                double chance = rule.chance().getAsDouble();
                if (!(chance > 0.0) || (chance < 1.0 && mob.getRandom().nextDouble() >= chance)) {
                    continue;
                }
                ItemStack stack = rule.stack().get();
                if (stack == null || stack.isEmpty() || !mob.getItemBySlot(rule.slot()).isEmpty()) {
                    continue;
                }
                mob.setItemSlot(rule.slot(), stack.copy());
            } catch (Throwable t) {
                Constants.LOG.warn("Mob equipment rule failed for {}", mob.getType(), t);
            }
        }
    }

    private static void expungeFresh() {
        Reference<? extends Mob> ref;
        while ((ref = FRESH_QUEUE.poll()) != null) {
            FRESH.remove(ref);
        }
    }

    /**
     * Identity-based weak key: Entity.hashCode() reads the entity id, which is unset before the
     * entity joins a level and throws when queried.
     */
    private static final class FreshMob extends WeakReference<Mob> {
        private final int hash;

        private FreshMob(Mob mob) {
            super(mob, FRESH_QUEUE);
            this.hash = System.identityHashCode(mob);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof FreshMob that)) {
                return false;
            }
            Mob self = get();
            return self != null && self == that.get();
        }
    }
}
