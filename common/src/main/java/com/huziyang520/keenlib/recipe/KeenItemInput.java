package com.huziyang520.keenlib.recipe;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.Objects;

/**
 * One item-kind input, with a count that can be satisfied by one or more item entities.
 */
public record KeenItemInput(Ingredient ingredient, int count) {

    public KeenItemInput {
        Objects.requireNonNull(ingredient, "ingredient");
        if (count < 1 || count > 99) {
            throw new IllegalArgumentException("Input count must be between 1 and 99");
        }
    }

    private static final Codec<KeenItemInput> OBJECT_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Ingredient.CODEC.fieldOf("ingredient").forGetter(KeenItemInput::ingredient),
            Codec.intRange(1, 99).optionalFieldOf("count", 1).forGetter(KeenItemInput::count)
    ).apply(instance, KeenItemInput::new));

    public static final Codec<KeenItemInput> CODEC = Codec.either(OBJECT_CODEC, Ingredient.CODEC).xmap(
            either -> either.map(input -> input, ingredient -> new KeenItemInput(ingredient, 1)),
            Either::left);
}
