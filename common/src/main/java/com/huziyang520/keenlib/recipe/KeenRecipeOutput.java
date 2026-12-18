package com.huziyang520.keenlib.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

import java.util.Optional;

/**
 * One weighted item or fluid output entry. Exactly one of item/fluid is set.
 */
public record KeenRecipeOutput(Item item, Fluid fluid, int count, double chance,
                               KeenOutputProtection protection) {

    public KeenRecipeOutput {
        if ((item == null) == (fluid == null)) {
            throw new IllegalArgumentException("Output needs exactly one of 'item' or 'fluid'");
        }
        if (item != null) {
            if (count < 1 || count > 99) {
                throw new IllegalArgumentException("Item output count must be between 1 and 99");
            }
        } else {
            count = 1;
        }
        if (!(chance >= 0.0 && chance <= 1.0)) {
            throw new IllegalArgumentException("Output chance must be between 0 and 1");
        }
    }

    public boolean isItem() {
        return item != null;
    }

    public boolean isFluid() {
        return fluid != null;
    }

    public ItemStack createStack() {
        return item == null ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    private static Optional<String> encodeItem(Item item) {
        return item == null ? Optional.empty() : Optional.of(BuiltInRegistries.ITEM.getKey(item).toString());
    }

    private static Optional<String> encodeFluid(Fluid fluid) {
        return fluid == null ? Optional.empty() : Optional.of(BuiltInRegistries.FLUID.getKey(fluid).toString());
    }

    public static final Codec<KeenRecipeOutput> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("item").forGetter(o -> encodeItem(o.item())),
            Codec.STRING.optionalFieldOf("fluid").forGetter(o -> encodeFluid(o.fluid())),
            Codec.intRange(1, 99).optionalFieldOf("count", 1).forGetter(KeenRecipeOutput::count),
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("chance", 1.0).forGetter(KeenRecipeOutput::chance),
            KeenOutputProtection.CODEC.optionalFieldOf("protection").forGetter(o -> Optional.ofNullable(o.protection()))
    ).apply(instance, KeenRecipeOutput::fromJson));

    private static KeenRecipeOutput fromJson(Optional<String> itemId, Optional<String> fluidId, int count,
                                             double chance, Optional<KeenOutputProtection> protection) {
        boolean hasItem = itemId.isPresent();
        boolean hasFluid = fluidId.isPresent();
        if (hasItem == hasFluid) {
            throw new IllegalArgumentException("Output needs exactly one of 'item' or 'fluid'");
        }
        if (hasItem) {
            Identifier id = Identifier.parse(itemId.get());
            Item item = BuiltInRegistries.ITEM.getOptional(id)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown output item: " + id));
            return new KeenRecipeOutput(item, null, count, chance, protection.orElse(null));
        }
        Identifier id = Identifier.parse(fluidId.get());
        Fluid fluid = BuiltInRegistries.FLUID.getOptional(id)
                .orElseThrow(() -> new IllegalArgumentException("Unknown output fluid: " + id));
        return new KeenRecipeOutput(null, fluid, 1, chance, protection.orElse(null));
    }
}
