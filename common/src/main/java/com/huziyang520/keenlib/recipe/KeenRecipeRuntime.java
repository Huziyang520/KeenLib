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
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Server-side matching, consumption and output delivery for the in-world recipes.
 */
public final class KeenRecipeRuntime {

    private static final Map<LightningBolt, PendingCraft> PENDING_LIGHTNING = new WeakHashMap<>();
    private static final Map<ServerExplosion, PendingCraft> PENDING_EXPLOSIONS = new WeakHashMap<>();
    private static final Map<DurationKey, Long> DURATION_START = new HashMap<>();

    private KeenRecipeRuntime() {
    }

    private record DurationKey(ResourceKey<Level> dimension, BlockPos pos, String recipeId, int entityId) {
    }

    private record PendingItem(ItemStack stack, KeenOutputProtection protection, Vec3 pos) {
    }

    private static final class PendingCraft {
        private final List<PendingItem> items = new ArrayList<>();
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
        Vec3 spawn = new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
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
                craftRecipe(level, recipe, candidates, spawn, null, null);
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
        List<ItemEntity> pool = itemEntities(level, box(origin, maxRadius), null);
        PendingCraft pending = new PendingCraft();
        for (RecipeHolder<KeenConversionRecipe> holder : recipes) {
            KeenConversionRecipe recipe = holder.value();
            double radiusSq = recipe.radius() * recipe.radius();
            List<ItemEntity> candidates = new ArrayList<>();
            for (ItemEntity item : pool) {
                if (!item.isRemoved() && item.position().distanceToSqr(origin) <= radiusSq) {
                    candidates.add(item);
                }
            }
            if (!candidates.isEmpty()) {
                craftRecipe(level, recipe, candidates, origin, null, pending);
                pool.removeIf(ItemEntity::isRemoved);
            }
        }
        if (!pending.items.isEmpty()) {
            PENDING_LIGHTNING.put(bolt, pending);
        }
    }

    public static void finishLightning(ServerLevel level, LightningBolt bolt) {
        PendingCraft pending = PENDING_LIGHTNING.remove(bolt);
        if (pending != null) {
            spawnPending(level, pending);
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
        Vec3 center = explosion.center();
        List<ItemEntity> pool = itemEntities(level, box(center, power), null);
        PendingCraft pending = new PendingCraft();
        for (RecipeHolder<KeenConversionRecipe> holder : recipes) {
            KeenConversionRecipe recipe = holder.value();
            if (power < recipe.minPower() || power > recipe.maxPower()) {
                continue;
            }
            double radiusSq = power * power;
            List<ItemEntity> candidates = new ArrayList<>();
            for (ItemEntity item : pool) {
                if (!item.isRemoved() && item.position().distanceToSqr(center) <= radiusSq) {
                    candidates.add(item);
                }
            }
            if (!candidates.isEmpty()) {
                craftRecipe(level, recipe, candidates, center, null, pending);
                pool.removeIf(ItemEntity::isRemoved);
            }
        }
        if (!pending.items.isEmpty()) {
            PENDING_EXPLOSIONS.put(explosion, pending);
        }
    }

    public static void finishExplosion(ServerLevel level, ServerExplosion explosion) {
        PendingCraft pending = PENDING_EXPLOSIONS.remove(explosion);
        if (pending != null) {
            spawnPending(level, pending);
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
            } else if (!DURATION_START.isEmpty()) {
                ResourceKey<Level> dimension = level.dimension();
                DURATION_START.keySet().removeIf(key -> key.dimension().equals(dimension) && key.pos().equals(pos));
            }
        }
        return entity.isRemoved();
    }

    private static void applyBlockRecipes(ServerLevel level, KeenRecipeKind kind, ItemEntity ticking,
                                          BlockPos pos, FluidState fluidState) {
        List<RecipeHolder<KeenConversionRecipe>> recipes = KeenRecipes.recipes(level, kind);
        if (recipes.isEmpty()) {
            return;
        }
        List<ItemEntity> candidates = itemEntities(level, new AABB(pos).inflate(0.75),
                item -> item.blockPosition().equals(pos));
        if (candidates.isEmpty()) {
            return;
        }
        for (RecipeHolder<KeenConversionRecipe> holder : recipes) {
            KeenConversionRecipe recipe = holder.value();
            DurationKey key = new DurationKey(level.dimension(), pos, holder.id().identifier().toString(),
                    ticking.getId());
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
            if (match(recipe, candidates) == null) {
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
                    ? new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)
                    : ticking.position();
            craftRecipe(level, recipe, candidates, spawn, kind == KeenRecipeKind.FLUID_CRAFTING ? pos : null, null);
            candidates.removeIf(ItemEntity::isRemoved);
            if (ticking.isRemoved()) {
                return;
            }
        }
    }

    private static boolean craftRecipe(ServerLevel level, KeenConversionRecipe recipe, List<ItemEntity> candidates,
                                       Vec3 spawnPos, BlockPos fluidPos, PendingCraft pending) {
        MatchPlan plan = match(recipe, candidates);
        if (plan == null) {
            return false;
        }
        boolean success = level.getRandom().nextDouble() < recipe.chance();
        if (!success && !recipe.consumeOnFailure()) {
            return true;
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
        candidates.removeIf(ItemEntity::isRemoved);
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

    private static void spawnItem(ServerLevel level, ItemStack stack, KeenOutputProtection protection, Vec3 pos) {
        double x = pos.x + (level.getRandom().nextDouble() - 0.5) * 0.4;
        double y = pos.y + 0.1;
        double z = pos.z + (level.getRandom().nextDouble() - 0.5) * 0.4;
        ItemEntity entity = new ItemEntity(level, x, y, z, stack);
        entity.setDeltaMovement((level.getRandom().nextDouble() - 0.5) * 0.05, 0.15, (level.getRandom().nextDouble() - 0.5) * 0.05);
        entity.setDefaultPickUpDelay();
        level.addFreshEntity(entity);
        KeenRecipeProtection.activate(entity, protection);
    }

    private static MatchPlan match(KeenConversionRecipe recipe, List<ItemEntity> candidates) {
        Map<ItemEntity, Integer> used = new LinkedHashMap<>();
        for (KeenItemInput input : recipe.inputs()) {
            int need = input.count();
            for (ItemEntity entity : candidates) {
                if (entity.isRemoved() || entity.getItem().isEmpty()) {
                    continue;
                }
                int available = entity.getItem().getCount() - used.getOrDefault(entity, 0);
                if (available <= 0 || !input.ingredient().test(entity.getItem())) {
                    continue;
                }
                int take = Math.min(need, available);
                used.merge(entity, take, Integer::sum);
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

    private static List<ItemEntity> itemEntities(ServerLevel level, AABB box, java.util.function.Predicate<ItemEntity> filter) {
        List<ItemEntity> result = new ArrayList<>();
        for (Entity entity : level.getEntities((Entity) null, box, e -> e instanceof ItemEntity item
                && (filter == null || filter.test(item)))) {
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
}
