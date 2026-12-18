package com.huziyang520.keenlib.recipe;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Shared data model for the five in-world item conversion recipe types.
 *
 * <p>Matching and crafting are performed by {@link KeenRecipeRuntime}; the vanilla
 * {@link Recipe} methods exist only so the datapack registry can load and sync the entry.
 */
public final class KeenConversionRecipe implements Recipe<RecipeInput> {

    private final KeenRecipeKind kind;
    private final List<KeenItemInput> inputs;
    private final List<KeenRecipeOutput> outputs;
    private final List<KeenRecipeOutput> byproducts;
    private final double chance;
    private final boolean consumeOnFailure;
    private final KeenOutputProtection protection;
    private final int duration;
    private final double radius;
    private final double minFallDistance;
    private final KeenFluidIngredient fluid;
    private final double consumeFluid;
    private final boolean sourceOnly;
    private final double minPower;
    private final double maxPower;

    public KeenConversionRecipe(KeenRecipeKind kind, List<KeenItemInput> inputs, List<KeenRecipeOutput> outputs,
                                List<KeenRecipeOutput> byproducts, double chance, boolean consumeOnFailure,
                                KeenOutputProtection protection, int duration, double radius,
                                double minFallDistance, KeenFluidIngredient fluid, double consumeFluid,
                                boolean sourceOnly, double minPower, double maxPower) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.inputs = List.copyOf(Objects.requireNonNull(inputs, "inputs"));
        this.outputs = List.copyOf(Objects.requireNonNull(outputs, "outputs"));
        this.byproducts = List.copyOf(Objects.requireNonNull(byproducts, "byproducts"));
        this.protection = protection == null ? kind.defaultProtection() : protection;
        this.fluid = fluid == null ? KeenFluidIngredient.EMPTY : fluid;

        if (this.inputs.isEmpty()) {
            throw new IllegalArgumentException("At least one input is required");
        }
        if (this.outputs.isEmpty() && this.byproducts.isEmpty()) {
            throw new IllegalArgumentException("At least one output or byproduct is required");
        }
        if (!(chance >= 0.0 && chance <= 1.0)) {
            throw new IllegalArgumentException("Recipe chance must be between 0 and 1");
        }
        if (duration < 0) {
            throw new IllegalArgumentException("Duration cannot be negative");
        }
        if (radius < 0.0 || Double.isNaN(radius)) {
            throw new IllegalArgumentException("Radius cannot be negative");
        }
        if (minFallDistance < 0.0 || Double.isNaN(minFallDistance)) {
            throw new IllegalArgumentException("min_fall_distance cannot be negative");
        }
        if (!(consumeFluid >= 0.0 && consumeFluid <= 1.0)) {
            throw new IllegalArgumentException("consume_fluid must be between 0 and 1");
        }
        if (minPower < 0.0 || maxPower < minPower) {
            throw new IllegalArgumentException("Invalid explosion power range");
        }

        int fluidOutputs = 0;
        for (KeenRecipeOutput output : this.outputs) {
            fluidOutputs += output.isFluid() ? 1 : 0;
        }
        for (KeenRecipeOutput output : this.byproducts) {
            fluidOutputs += output.isFluid() ? 1 : 0;
        }
        if (kind == KeenRecipeKind.FLUID_CRAFTING) {
            if (this.fluid.isEmpty()) {
                throw new IllegalArgumentException("Fluid crafting recipes require a 'fluid' input");
            }
        } else if (!this.fluid.isEmpty()) {
            throw new IllegalArgumentException("'fluid' is only valid for fluid_crafting recipes");
        }
        if (fluidOutputs > 0 && kind != KeenRecipeKind.FLUID_CRAFTING) {
            throw new IllegalArgumentException("Fluid outputs are only valid for fluid_crafting recipes");
        }
        if (fluidOutputs > 1) {
            throw new IllegalArgumentException("Only one fluid output is allowed per recipe");
        }

        this.chance = chance;
        this.consumeOnFailure = consumeOnFailure;
        this.duration = duration;
        this.radius = radius;
        this.minFallDistance = minFallDistance;
        this.consumeFluid = consumeFluid;
        this.sourceOnly = sourceOnly;
        this.minPower = minPower;
        this.maxPower = maxPower;
    }

    public KeenRecipeKind kind() {
        return kind;
    }

    public List<KeenItemInput> inputs() {
        return inputs;
    }

    public List<KeenRecipeOutput> outputs() {
        return outputs;
    }

    public List<KeenRecipeOutput> byproducts() {
        return byproducts;
    }

    public double chance() {
        return chance;
    }

    public boolean consumeOnFailure() {
        return consumeOnFailure;
    }

    public KeenOutputProtection protection() {
        return protection;
    }

    public int duration() {
        return duration;
    }

    public double radius() {
        return radius;
    }

    public double minFallDistance() {
        return minFallDistance;
    }

    public KeenFluidIngredient fluid() {
        return fluid;
    }

    /**
     * Chance (0..1) that the input fluid block is removed when no fluid output is placed.
     */
    public double consumeFluid() {
        return consumeFluid;
    }

    public boolean sourceOnly() {
        return sourceOnly;
    }

    public double minPower() {
        return minPower;
    }

    public double maxPower() {
        return maxPower;
    }

    public boolean matchesFluid(FluidState state) {
        return kind == KeenRecipeKind.FLUID_CRAFTING && fluid.matches(state, sourceOnly);
    }

    public List<KeenRecipeOutput> allOutputs() {
        List<KeenRecipeOutput> all = new ArrayList<>(outputs.size() + byproducts.size());
        all.addAll(outputs);
        all.addAll(byproducts);
        return all;
    }

    @Override
    public boolean matches(RecipeInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput input) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public RecipeSerializer<? extends Recipe<RecipeInput>> getSerializer() {
        return KeenRecipes.serializer(kind);
    }

    @Override
    public RecipeType<? extends Recipe<RecipeInput>> getType() {
        return KeenRecipes.type(kind);
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    public static MapCodec<KeenConversionRecipe> codec(KeenRecipeKind kind) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                KeenItemInput.CODEC.listOf().fieldOf("inputs").forGetter(KeenConversionRecipe::inputs),
                KeenRecipeOutput.CODEC.listOf().optionalFieldOf("outputs", List.of()).forGetter(KeenConversionRecipe::outputs),
                KeenRecipeOutput.CODEC.listOf().optionalFieldOf("byproducts", List.of()).forGetter(KeenConversionRecipe::byproducts),
                Codec.doubleRange(0.0, 1.0).optionalFieldOf("chance", 1.0).forGetter(KeenConversionRecipe::chance),
                Codec.BOOL.optionalFieldOf("consume_on_failure", true).forGetter(KeenConversionRecipe::consumeOnFailure),
                KeenOutputProtection.CODEC.optionalFieldOf("protection").forGetter(r -> java.util.Optional.ofNullable(r.protection)),
                Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("duration", 0).forGetter(KeenConversionRecipe::duration),
                Codec.DOUBLE.optionalFieldOf("radius").forGetter(r -> java.util.Optional.of(r.radius)),
                Codec.DOUBLE.optionalFieldOf("min_fall_distance", 0.0).forGetter(KeenConversionRecipe::minFallDistance),
                KeenFluidIngredient.CODEC.optionalFieldOf("fluid").forGetter(r -> r.fluid.isEmpty() ? java.util.Optional.empty() : java.util.Optional.of(r.fluid)),
                CONSUME_FLUID_CODEC.optionalFieldOf("consume_fluid", 0.0).forGetter(KeenConversionRecipe::consumeFluid),
                Codec.BOOL.optionalFieldOf("source_only", true).forGetter(KeenConversionRecipe::sourceOnly),
                Codec.DOUBLE.optionalFieldOf("min_power", 0.0).forGetter(KeenConversionRecipe::minPower),
                Codec.DOUBLE.optionalFieldOf("max_power", Double.MAX_VALUE).forGetter(KeenConversionRecipe::maxPower)
        ).apply(instance, (inputs, outputs, byproducts, chance, consumeOnFailure, protection, duration, radius,
                           minFall, fluid, consumeFluid, sourceOnly, minPower, maxPower) ->
                new KeenConversionRecipe(kind, inputs, outputs, byproducts, chance, consumeOnFailure,
                        protection.orElse(null), duration, radius.orElse(kind.defaultRadius()), minFall,
                        fluid.orElse(KeenFluidIngredient.EMPTY), consumeFluid, sourceOnly, minPower, maxPower)));
    }

    private static final Codec<Double> CONSUME_FLUID_CODEC = Codec.either(Codec.BOOL, Codec.doubleRange(0.0, 1.0)).xmap(
            either -> either.left().isPresent()
                    ? (either.left().get() ? 1.0 : 0.0)
                    : either.right().orElse(0.0),
            Either::right);

    public static StreamCodec<RegistryFriendlyByteBuf, KeenConversionRecipe> streamCodec(KeenRecipeKind kind) {
        return StreamCodec.of((buf, recipe) -> write(buf, recipe), buf -> read(kind, buf));
    }

    private static void write(RegistryFriendlyByteBuf buf, KeenConversionRecipe recipe) {
        buf.writeVarInt(recipe.inputs.size());
        for (KeenItemInput input : recipe.inputs) {
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, input.ingredient());
            buf.writeVarInt(input.count());
        }
        writeOutputs(buf, recipe.outputs);
        writeOutputs(buf, recipe.byproducts);
        buf.writeDouble(recipe.chance);
        buf.writeBoolean(recipe.consumeOnFailure);
        writeProtection(buf, recipe.protection);
        buf.writeVarInt(recipe.duration);
        buf.writeDouble(recipe.radius);
        buf.writeDouble(recipe.minFallDistance);
        if (recipe.fluid.isEmpty()) {
            buf.writeBoolean(false);
        } else {
            buf.writeBoolean(true);
            buf.writeBoolean(recipe.fluid.isTag());
            if (recipe.fluid.isTag()) {
                buf.writeUtf(recipe.fluid.tag().location().toString());
            } else {
                buf.writeUtf(BuiltInRegistries.FLUID.getKey(recipe.fluid.fluid()).toString());
            }
        }
        buf.writeDouble(recipe.consumeFluid);
        buf.writeBoolean(recipe.sourceOnly);
        buf.writeDouble(recipe.minPower);
        buf.writeDouble(recipe.maxPower);
    }

    private static KeenConversionRecipe read(KeenRecipeKind kind, RegistryFriendlyByteBuf buf) {
        int inputCount = buf.readVarInt();
        List<KeenItemInput> inputs = new ArrayList<>(inputCount);
        for (int i = 0; i < inputCount; i++) {
            Ingredient ingredient = Ingredient.CONTENTS_STREAM_CODEC.decode(buf);
            inputs.add(new KeenItemInput(ingredient, buf.readVarInt()));
        }
        List<KeenRecipeOutput> outputs = readOutputs(buf);
        List<KeenRecipeOutput> byproducts = readOutputs(buf);
        double chance = buf.readDouble();
        boolean consumeOnFailure = buf.readBoolean();
        KeenOutputProtection protection = readProtection(buf);
        int duration = buf.readVarInt();
        double radius = buf.readDouble();
        double minFall = buf.readDouble();
        KeenFluidIngredient fluid = KeenFluidIngredient.EMPTY;
        if (buf.readBoolean()) {
            boolean tag = buf.readBoolean();
            String id = buf.readUtf();
            if (tag) {
                fluid = KeenFluidIngredient.ofTag(TagKey.create(Registries.FLUID, Identifier.parse(id)));
            } else {
                Fluid resolved = BuiltInRegistries.FLUID.getOptional(Identifier.parse(id))
                        .orElseThrow(() -> new IllegalArgumentException("Unknown fluid on network: " + id));
                fluid = KeenFluidIngredient.ofFluid(resolved);
            }
        }
        double consumeFluid = buf.readDouble();
        boolean sourceOnly = buf.readBoolean();
        double minPower = buf.readDouble();
        double maxPower = buf.readDouble();
        return new KeenConversionRecipe(kind, inputs, outputs, byproducts, chance, consumeOnFailure, protection,
                duration, radius, minFall, fluid, consumeFluid, sourceOnly, minPower, maxPower);
    }

    private static void writeOutputs(RegistryFriendlyByteBuf buf, List<KeenRecipeOutput> outputs) {
        buf.writeVarInt(outputs.size());
        for (KeenRecipeOutput output : outputs) {
            buf.writeBoolean(output.isFluid());
            if (output.isFluid()) {
                buf.writeUtf(BuiltInRegistries.FLUID.getKey(output.fluid()).toString());
                buf.writeVarInt(1);
            } else {
                buf.writeUtf(BuiltInRegistries.ITEM.getKey(output.item()).toString());
                buf.writeVarInt(output.count());
            }
            buf.writeDouble(output.chance());
            if (output.protection() == null) {
                buf.writeBoolean(false);
            } else {
                buf.writeBoolean(true);
                writeProtection(buf, output.protection());
            }
        }
    }

    private static List<KeenRecipeOutput> readOutputs(RegistryFriendlyByteBuf buf) {
        int size = buf.readVarInt();
        List<KeenRecipeOutput> outputs = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            boolean fluid = buf.readBoolean();
            String id = buf.readUtf();
            int count = buf.readVarInt();
            double chance = buf.readDouble();
            KeenOutputProtection protection = buf.readBoolean() ? readProtection(buf) : null;
            if (fluid) {
                Fluid resolved = BuiltInRegistries.FLUID.getOptional(Identifier.parse(id))
                        .orElseThrow(() -> new IllegalArgumentException("Unknown fluid output on network: " + id));
                outputs.add(new KeenRecipeOutput(null, resolved, 1, chance, protection));
            } else {
                Item resolved = BuiltInRegistries.ITEM.getOptional(Identifier.parse(id))
                        .orElseThrow(() -> new IllegalArgumentException("Unknown item output on network: " + id));
                outputs.add(new KeenRecipeOutput(resolved, null, count, chance, protection));
            }
        }
        return outputs;
    }

    private static void writeProtection(RegistryFriendlyByteBuf buf, KeenOutputProtection protection) {
        buf.writeVarInt(protection.mode().ordinal());
        buf.writeVarInt(protection.ticks());
    }

    private static KeenOutputProtection readProtection(RegistryFriendlyByteBuf buf) {
        int ordinal = buf.readVarInt();
        int ticks = buf.readVarInt();
        KeenOutputProtection.Mode[] modes = KeenOutputProtection.Mode.values();
        if (ordinal < 0 || ordinal >= modes.length) {
            throw new IllegalArgumentException("Unknown protection mode ordinal: " + ordinal);
        }
        return new KeenOutputProtection(modes[ordinal], ticks);
    }
}
