package com.huziyang520.keenlib.registry;

import net.minecraft.world.item.Item;

import java.util.function.Function;

@FunctionalInterface
public interface ItemFactory extends Function<Item.Properties, Item> {

    Item create(Item.Properties properties);

    @Override
    default Item apply(Item.Properties properties) {
        return create(properties);
    }
}