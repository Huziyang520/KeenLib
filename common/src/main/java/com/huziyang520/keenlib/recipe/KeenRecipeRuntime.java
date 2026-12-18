package com.huziyang520.keenlib.recipe;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * Server-side matching, batch consumption and output delivery for the in-world recipes.
 * One event or one block tick converts every matching batch in the affected area.
 */
public final class KeenRecipeRuntime {

    private static final Map<LightningBolt, PendingCraft> PENDING_LIGHTNING = new WeakHashMap<>();
    private static final Map<ServerExplosion, PendingCraft> PENDING_EXPLOSIONS = new WeakHashMap<>();
    private static final Map<DurationKey, Long> DURATION_START = new HashMap<>();
    private static final Set<ItemEntity> NO_EXCLUSIONS = Collections.emptySet();
    private static final int MAX_BATCHES = 4096;

    private KeenRecipeRuntime() {
    }

    private record DurationKey(ResourceKey<Level> dimension, BlockPos pos, String recipeId) {
    }

    private record PendingItem(ItemStack stack, KeenOutputProtection protection, Vec3 pos) {
    }

    private static final class PendingCraft {
        private final List<PendingItem> items = new ArrayList<>();
        private final Set<ItemEntity> protectedInputs = Collections.newSetFromMap(new IdentityHashMap<>());
    }

    private record MatchPlan(Map<ItemEntity, Integer> used) {
    }

    public static void onAnvilLand(ServerLevel level, BlockPos pos, FallingBlockEntity falling) {
        List<RecipeHolder<KeenConversionRecipe>> recipes = KeenRecipes.recipes(level, KeenRecipeKind.ANVIL_SMASHING);
        if (recipes.isEmpty()) {
            return;
        }
        double fall = Math.max(0.0, Math.max(falling.getStartPos().getY() - pos.getY(), falling.fallDistance));
        double maxRadius = recipes.stream().mapToDouble(h -> h.value().radius()).max().orElse(0.25);
        List<ItemEntity> pool = itemEntities(level, new AABB(pos).inflate(maxRadius + 0.5), null);
        Vec3 spawn = new Vec3(pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5);
        for (RecipeHolder<KeenConversionRecipe> holder : recipes) {
            KeenConversionRecipe recipe = holder.value();
            if (fall + 1.0E-6 < recipe.minFallDistance()) {
                continue;
            }
            AABB area = new AABB(pos).inflate(recipe.radius());
            List<ItemEntity> candidates = new ArrayList<>();
            for (ItemEntity item : pool) {
                if (!item.isRemoved() && area.contains(item.position())) {
                    candidates.add(item);
                }
            }
            if (!candidates.isEmpty()) {
                craftBatches(level, recipe, candidates, spawn, null, null, null);
                pool.removeIf(ItemEntity::isRemoved);
            }
        }
    }

    public static void prepareLightning(ServerLevel level, LightningBolt bolt) {
        List<RecipeHolder<KeenConversionRecipe>> recipes = KeenRecipes.recipes(level, KeenRecipeKind.LIGHTNING);
        if (recipes.isEmpty()) {
            return;
        }
        Vec3 origin = bolt.position();
        double maxRadius = recipes.stream().mapToDouble(h -> h.value().radius()).max().orElse(3.0);
        List<ItemEntity> pool = itemEntities(level, lightningArea(origin, maxRadius), null);
        PendingCraft pending = new PendingCraft();
        for (RecipeHolder<KeenConversionRecipe> holder : recipes) {
            KeenConversionRecipe recipe = holder.value();
            AABB area = lightningArea(origin, recipe.radius());
            List<ItemEntity> candidates = new ArrayList<>();
            for (ItemEntity item : pool) {
                if (!item.isRemoved() && area.contains(item.position())) {
                    candidates.add(item);
                }
            }
            if (!candidates.isEmpty()) {
                craftBatches(level, recipe, candidates, origin, null, pending, pending.protectedInputs);
                pool.removeIf(ItemEntity::isRemoved);
            }
        }
        if (!pending.items.isEmpty() || !pending.protectedInputs.isEmpty()) {
            PENDING_LIGHTNING.put(bolt, pending);
        }
    }

    public static void finishLightning(ServerLevel level, LightningBolt bolt) {
        PendingCraft pending = PENDING_LIGHTNING.remove(bolt);
        if (pending != null) {
            spawnPending(level, pending);
            endEventProtection(pending);
        }
    }

    public static void prepareExplosion(ServerLevel level, ServerExplosion explosion) {
        List<RecipeHolder<KeenConversionRecipe>> recipes = KeenRecipes.recipes(level, KeenRecipeKind.EXPLOSION_TRANSMUTATION);
        if (recipes.isEmpty()) {
            return;
        }
        double power = explosion.radius();
        if (power <= 0.0) {
            return;
        }
        // Vanilla blast damage reaches entities within radius * 2.
        double reach = power * 2.0;
        Vec3 center = explosion.center();
        List<ItemEntity> pool = itemEntities(level, box(center, reach), null);
        PendingCraft pending = new PendingCraft();
        for (RecipeHolder<KeenConversionRecipe> holder : recipes) {
            KeenConversionRecipe recipe = holder.value();
            if (power < recipe.minPower() || power > recipe.maxPower()) {
                continue;
            }
            double reachSq = reach * reach;
            List<ItemEntity> candidates = new ArrayList<>();
            for (ItemEntity item : pool) {
                if (!item.isRemoved() && item.position().distanceToSqr(center) <= reachSq) {
                    candidates.add(item);
                }
            }
            if (!candidates.isEmpty()) {
                craftBatches(level, recipe, candidates, center, null, pending, pending.protectedInputs);
                pool.removeIf(ItemEntity::isRemoved);
            }
        }
        if (!pending.items.isEmpty() || !pending.protectedInputs.isEmpty()) {
            PENDING_EXPLOSIONS.put(explosion, pending);
        }
    }

    public static void finishExplosion(ServerLevel level, ServerExplosion explosion) {
        PendingCraft pending = PENDING_EXPLOSIONS.remove(explosion);
        if (pending != null) {
            spawnPending(level, pending);
            endEventProtection(pending);
        }
    }

    /**
     * Called at the start of {@code ItemEntity.tick} on the server. Returns true when the ticking
     * entity was consumed and its vanilla tick should be skipped.
     */
    public static boolean onItemTick(ServerLevel level, ItemEntity entity) {
        KeenRecipeProtection.tick(entity);
        if (entity.isRemoved()) {
            return true;
        }
        BlockPos pos = entity.blockPosition();
        if (level.getBlockState(pos).getBlock() instanceof BaseFireBlock) {
            applyBlockRecipes(level, KeenRecipeKind.FIRE_TRANSMUTATION, entity, pos, null);
        } else {
            FluidState fluidState = level.getFluidState(pos);
            if (!fluidState.isEmpty()) {
                applyBlockRecipes(level, KeenRecipeKind.FLUID_CRAFTING, entity, pos, fluidState);
            } else {
                boolean nearFire = false;
                if (!KeenRecipes.recipes(level, KeenRecipeKind.FIRE_TRANSMUTATION).isEmpty()) {
                    for (BlockPos firePos : nearbyFirePositions(level, pos)) {
                        nearFire = true;
                        applyBlockRecipes(level, KeenRecipeKind.FIRE_TRANSMUTATION, entity, firePos, null);
                        if (entity.isRemoved()) {
                            return true;
                        }
                    }
                }
                if (!nearFire && !DURATION_START.isEmpty()) {
                    removeDurationKeys(level, pos);
                }
            }
        }
        return entity.isRemoved();
    }

    /**
     * Items can land in a block adjacent to the fire block when thrown. Match the whole small
     * area around the fire so a multi-input recipe is not lost to item scatter or the next
     * fire-damage tick.
     */
    private static AABB fireArea(BlockPos pos) {
        return new AABB(pos.getX() - 0.75, pos.getY() - 0.5, pos.getZ() - 0.75,
                pos.getX() + 1.75, pos.getY() + 1.5, pos.getZ() + 1.75);
    }

    private static List<BlockPos> nearbyFirePositions(ServerLevel level, BlockPos center) {
        List<BlockPos> fires = new ArrayList<>(2);
        for (BlockPos candidate : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 1, 1))) {
            if (level.getBlockState(candidate).getBlock() instanceof BaseFireBlock) {
                fires.add(candidate.immutable());
            }
        }
        return fires;
    }

    private static void applyBlockRecipes(ServerLevel level, KeenRecipeKind kind, ItemEntity ticking,
                                          BlockPos pos, FluidState fluidState) {
        List<RecipeHolder<KeenConversionRecipe>> recipes = KeenRecipes.recipes(level, kind);
        if (recipes.isEmpty()) {
            return;
        }
        List<ItemEntity> candidates;
        if (kind == KeenRecipeKind.FIRE_TRANSMUTATION) {
            AABB area = fireArea(pos);
            candidates = itemEntities(level, area, item -> area.contains(item.position()));
        } else {
            candidates = itemEntities(level, new AABB(pos).inflate(0.75),
                    item -> item.blockPosition().equals(pos));
        }
        if (candidates.isEmpty()) {
            removeDurationKeys(level, pos);
            return;
        }
        for (RecipeHolder<KeenConversionRecipe> holder : recipes) {
            KeenConversionRecipe recipe = holder.value();
            DurationKey key = new DurationKey(level.dimension(), pos, holder.id().identifier().toString());
            if (kind == KeenRecipeKind.FIRE_TRANSMUTATION
                    && !(level.getBlockState(pos).getBlock() instanceof BaseFireBlock)) {
                DURATION_START.remove(key);
                continue;
            }
            if (kind == KeenRecipeKind.FLUID_CRAFTING
                    && (fluidState == null || !recipe.matchesFluid(level.getFluidState(pos)))) {
                DURATION_START.remove(key);
                continue;
            }
            if (match(recipe, candidates, NO_EXCLUSIONS) == null) {
                DURATION_START.remove(key);
                continue;
            }
            if (recipe.duration() > 0) {
                long now = level.getGameTime();
                Long start = DURATION_START.get(key);
                if (start == null) {
                    DURATION_START.put(key, now);
                    continue;
                }
                if (now - start < recipe.duration()) {
                    continue;
                }
                DURATION_START.remove(key);
            }
            Vec3 spawn = kind == KeenRecipeKind.FLUID_CRAFTING
                    ? new Vec3(pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5)
                    : ticking.position();
            craftBatches(level, recipe, candidates, spawn, kind == KeenRecipeKind.FLUID_CRAFTING ? pos : null,
                    null, null);
            candidates.removeIf(ItemEntity::isRemoved);
            if (ticking.isRemoved()) {
                return;
            }
        }
    }

    private static void removeDurationKeys(ServerLevel level, BlockPos pos) {
        if (DURATION_START.isEmpty()) {
            return;
        }
        ResourceKey<Level> dimension = level.dimension();
        DURATION_START.keySet().removeIf(key -> key.dimension().equals(dimension) && key.pos().equals(pos));
    }

    /**
     * Converts every possible batch of one recipe in the given candidate list. A failed roll that
     * keeps inputs excludes those inputs for this pass and continues with the remaining batches.
     */
    private static void craftBatches(ServerLevel level, KeenConversionRecipe recipe, List<ItemEntity> candidates,
                                     Vec3 spawnPos, BlockPos fluidPos, PendingCraft pending,
                                     Set<ItemEntity> eventProtected) {
        Set<ItemEntity> excluded = Collections.newSetFromMap(new IdentityHashMap<>());
        int batches = 0;
        while (batches++ < MAX_BATCHES) {
            MatchPlan plan = match(recipe, candidates, excluded);
            if (plan == null) {
                return;
            }
            if (eventProtected != null) {
                for (ItemEntity entity : plan.used().keySet()) {
                    if (!entity.isRemoved()) {
                        eventProtected.add(entity);
                        KeenRecipeProtection.beginEvent(entity);
                    }
                }
            }
            boolean consumed = executeCraft(level, recipe, plan, spawnPos, fluidPos, pending);
            candidates.removeIf(ItemEntity::isRemoved);
            if (!consumed) {
                excluded.addAll(plan.used().keySet());
            }
        }
    }

    /**
     * @return true when the inputs of this batch were consumed (success, or failure with
     *         {@code consume_on_failure}); false when the batch failed and its inputs were kept.
     */
    private static boolean executeCraft(ServerLevel level, KeenConversionRecipe recipe, MatchPlan plan,
                                        Vec3 spawnPos, BlockPos fluidPos, PendingCraft pending) {
        boolean success = level.getRandom().nextDouble() < recipe.chance();
        if (!success && !recipe.consumeOnFailure()) {
            return false;
        }
        for (Map.Entry<ItemEntity, Integer> entry : plan.used().entrySet()) {
            ItemEntity entity = entry.getKey();
            int take = entry.getValue();
            ItemStack stack = entity.getItem();
            int left = stack.getCount() - take;
            if (left <= 0) {
                entity.discard();
            } else {
                entity.setItem(stack.copyWithCount(left));
            }
        }
        if (!success) {
            return true;
        }

        Fluid fluidOut = null;
        for (KeenRecipeOutput output : recipe.outputs()) {
            if (level.getRandom().nextDouble() >= output.chance()) {
                continue;
            }
            if (output.isFluid()) {
                fluidOut = output.fluid();
            } else {
                deliverItem(level, recipe, output, spawnPos, pending);
            }
        }
        for (KeenRecipeOutput output : recipe.byproducts()) {
            if (level.getRandom().nextDouble() >= output.chance()) {
                continue;
            }
            if (output.isFluid()) {
                fluidOut = output.fluid();
            } else {
                deliverItem(level, recipe, output, spawnPos, pending);
            }
        }

        if (fluidPos != null) {
            if (fluidOut != null) {
                level.setBlockAndUpdate(fluidPos, fluidOut.defaultFluidState().createLegacyBlock());
            } else if (recipe.consumeFluid() > 0.0 && level.getRandom().nextDouble() < recipe.consumeFluid()) {
                level.setBlockAndUpdate(fluidPos, Blocks.AIR.defaultBlockState());
            }
        }
        return true;
    }

    private static void deliverItem(ServerLevel level, KeenConversionRecipe recipe, KeenRecipeOutput output,
                                    Vec3 spawnPos, PendingCraft pending) {
        KeenOutputProtection protection = output.protection() != null ? output.protection() : recipe.protection();
        ItemStack base = output.createStack();
        int max = Math.max(1, base.getMaxStackSize());
        int remaining = base.getCount();
        while (remaining > 0) {
            int size = Math.min(max, remaining);
            ItemStack stack = base.copyWithCount(size);
            if (protection.mode() == KeenOutputProtection.Mode.INFINITE) {
                KeenRecipeProtection.markInfinite(stack);
            }
            if (pending != null) {
                pending.items.add(new PendingItem(stack, protection, spawnPos));
            } else {
                spawnItem(level, stack, protection, spawnPos);
            }
            remaining -= size;
        }
    }

    private static void spawnPending(ServerLevel level, PendingCraft pending) {
        for (PendingItem item : pending.items) {
            spawnItem(level, item.stack(), item.protection(), item.pos());
        }
    }

    private static void endEventProtection(PendingCraft pending) {
        for (ItemEntity entity : pending.protectedInputs) {
            KeenRecipeProtection.endEvent(entity);
        }
    }

    private static void spawnItem(ServerLevel level, ItemStack stack, KeenOutputProtection protection, Vec3 pos) {
        double x = pos.x + (level.getRandom().nextDouble() - 0.5) * 0.5;
        double y = pos.y + 0.1;
        double z = pos.z + (level.getRandom().nextDouble() - 0.5) * 0.5;
        ItemEntity entity = new ItemEntity(level, x, y, z, stack);
        entity.setDeltaMovement((level.getRandom().nextDouble() - 0.5) * 0.08,
                0.14 + level.getRandom().nextDouble() * 0.06,
                (level.getRandom().nextDouble() - 0.5) * 0.08);
        entity.setDefaultPickUpDelay();
        level.addFreshEntity(entity);
        KeenRecipeProtection.activate(entity, protection);
    }

    private static MatchPlan match(KeenConversionRecipe recipe, List<ItemEntity> candidates, Set<ItemEntity> excluded) {
        Map<ItemEntity, Integer> used = new IdentityHashMap<>();
        for (KeenItemInput input : recipe.inputs()) {
            int need = input.count();
            for (ItemEntity entity : candidates) {
                if (entity.isRemoved() || excluded.contains(entity) || entity.getItem().isEmpty()) {
                    continue;
                }
                int already = used.getOrDefault(entity, 0);
                int available = entity.getItem().getCount() - already;
                if (available <= 0 || !input.ingredient().test(entity.getItem())) {
                    continue;
                }
                int take = Math.min(need, available);
                used.put(entity, already + take);
                need -= take;
                if (need == 0) {
                    break;
                }
            }
            if (need > 0) {
                return null;
            }
        }
        return new MatchPlan(used);
    }

    private static List<ItemEntity> itemEntities(ServerLevel level, AABB box, Predicate<ItemEntity> filter) {
        List<ItemEntity> result = new ArrayList<>();
        for (Entity entity : level.getEntities((Entity) null, box,
                e -> e instanceof ItemEntity item && (filter == null || filter.test(item)))) {
            if (entity instanceof ItemEntity item && item.isAlive()) {
                result.add(item);
            }
        }
        result.sort(Comparator.comparingInt(Entity::getId));
        return result;
    }

    private static AABB box(Vec3 center, double radius) {
        return new AABB(center.x - radius, center.y - radius, center.z - radius,
                center.x + radius, center.y + radius, center.z + radius);
    }

    /**
     * Vanilla lightning damages entities in a box of 3 horizontal and -3/+6 vertical around
     * the bolt. Match that full box so anything the strike can destroy is converted instead.
     */
    private static AABB lightningArea(Vec3 origin, double radius) {
        double horizontal = Math.max(radius, 3.0);
        return new AABB(origin.x - horizontal, origin.y - 3.0, origin.z - horizontal,
                origin.x + horizontal, origin.y + 6.0, origin.z + horizontal);
    }
}
