package com.huziyang520.keenlib.recipe;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A single-block fluid input, by fluid id or fluid tag.
 */
public record KeenFluidIngredient(Fluid fluid, TagKey<Fluid> tag) {

    public static final KeenFluidIngredient EMPTY = new KeenFluidIngredient(null, null);

    public KeenFluidIngredient {
        if (fluid != null && tag != null) {
            throw new IllegalArgumentException("Fluid ingredient needs exactly one of 'fluid' or 'tag'");
        }
    }

    public boolean isEmpty() {
        return fluid == null && tag == null;
    }

    public boolean isFluid() {
        return fluid != null;
    }

    public boolean isTag() {
        return tag != null;
    }

    public boolean matches(FluidState state, boolean sourceOnly) {
        if (isEmpty() || state == null || state.isEmpty()) {
            return false;
        }
        if (sourceOnly && !state.isSource()) {
            return false;
        }
        if (fluid != null) {
            return state.getType() == fluid;
        }
        return state.getType().builtInRegistryHolder().is(tag);
    }

    /**
     * Fluids represented by this ingredient, resolved against the current fluid registry and tags.
     */
    public List<Fluid> matchingFluids() {
        if (fluid != null) {
            return fluid == Fluids.EMPTY ? List.of() : List.of(fluid);
        }
        if (tag == null) {
            return List.of();
        }
        Optional<? extends Iterable<Holder<Fluid>>> named = BuiltInRegistries.FLUID.get(tag);
        if (named.isPresent()) {
            List<Fluid> fromTag = java.util.stream.StreamSupport.stream(named.get().spliterator(), false)
                    .map(Holder::value)
                    .filter(f -> f != Fluids.EMPTY)
                    .toList();
            if (!fromTag.isEmpty()) {
                return fromTag;
            }
        }
        // Tags may not be bound yet when JEI builds a layout preview; resolve holders directly.
        List<Fluid> resolved = BuiltInRegistries.FLUID.listElements()
                .filter(holder -> holder.is(tag))
                .map(Holder::value)
                .filter(f -> f != Fluids.EMPTY)
                .toList();
        if (!resolved.isEmpty()) {
            return resolved;
        }
        // Last-resort preview for the two vanilla fluid tags used by most datapacks.
        if ("minecraft".equals(tag.location().getNamespace())) {
            String path = tag.location().getPath();
            if ("water".equals(path)) {
                return List.of(Fluids.WATER);
            }
            if ("lava".equals(path)) {
                return List.of(Fluids.LAVA);
            }
        }
        return List.of();
    }

    public static KeenFluidIngredient ofFluid(Fluid fluid) {
        Objects.requireNonNull(fluid, "fluid");
        return new KeenFluidIngredient(fluid, null);
    }

    public static KeenFluidIngredient ofTag(TagKey<Fluid> tag) {
        Objects.requireNonNull(tag, "tag");
        return new KeenFluidIngredient(null, tag);
    }

    private record RawFluid(Optional<String> fluid, Optional<String> tag) {
        private static final Codec<RawFluid> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.optionalFieldOf("fluid").forGetter(RawFluid::fluid),
                Codec.STRING.optionalFieldOf("tag").forGetter(RawFluid::tag)
        ).apply(instance, RawFluid::new));
    }

    private static final Codec<KeenFluidIngredient> STRING_CODEC = Codec.STRING.xmap(
            KeenFluidIngredient::parse,
            ingredient -> ingredient.fluid != null
                    ? BuiltInRegistries.FLUID.getKey(ingredient.fluid).toString()
                    : "#" + ingredient.tag.location());

    private static final Codec<KeenFluidIngredient> OBJECT_CODEC = RawFluid.CODEC.xmap(
            raw -> {
                boolean hasFluid = raw.fluid().isPresent();
                boolean hasTag = raw.tag().isPresent();
                if (hasFluid == hasTag) {
                    throw new IllegalArgumentException("Fluid ingredient needs exactly one of 'fluid' or 'tag'");
                }
                return hasFluid ? parse(raw.fluid().get()) : parse("#" + raw.tag().get());
            },
            ingredient -> new RawFluid(
                    ingredient.fluid != null
                            ? Optional.of(BuiltInRegistries.FLUID.getKey(ingredient.fluid).toString())
                            : Optional.empty(),
                    ingredient.tag != null ? Optional.of(ingredient.tag.location().toString()) : Optional.empty()));

    public static final Codec<KeenFluidIngredient> CODEC = Codec.either(STRING_CODEC, OBJECT_CODEC).xmap(
            either -> either.left().isPresent() ? either.left().get() : either.right().orElseThrow(),
            Either::left);

    private static KeenFluidIngredient parse(String raw) {
        String value = raw.trim();
        if (value.startsWith("#")) {
            Identifier id = Identifier.parse(value.substring(1));
            return ofTag(TagKey.create(Registries.FLUID, id));
        }
        Identifier id = Identifier.parse(value);
        Fluid fluid = BuiltInRegistries.FLUID.getOptional(id)
                .orElseThrow(() -> new IllegalArgumentException("Unknown fluid: " + id));
        if (fluid == Fluids.EMPTY) {
            throw new IllegalArgumentException("Fluid input cannot be empty");
        }
        return ofFluid(fluid);
    }
}
