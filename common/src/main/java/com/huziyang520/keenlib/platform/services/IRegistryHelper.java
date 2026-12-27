package com.huziyang520.keenlib.platform.services;

import com.huziyang520.keenlib.registry.ItemFactory;
import com.huziyang520.keenlib.registry.KeenTabEntries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Registry abstraction so common code can register content without touching loader APIs.
 */
public interface IRegistryHelper {

    /**
     * Binds one mod id to its loader registration context; call once per mod before registering.
     */
    void bind(String modId, Object eventBus);

    <T extends Item> Holder<Item> item(String modId, String path, Function<Item.Properties, T> factory);

    default Holder<Item> item(String modId, String path, ItemFactory factory) {
        return item(modId, path, (Function<Item.Properties, Item>) factory::create);
    }

    default <T extends Entity> Supplier<EntityType<T>> entity(String modId, String path,
                                                               Supplier<EntityType.Builder<T>> builder) {
        throw new UnsupportedOperationException("Entity registration is not supported by this registry helper");
    }

    default <T extends Block> Holder<Block> block(String modId, String path,
                                                  Function<BlockBehaviour.Properties, T> factory) {
        throw new UnsupportedOperationException("Block registration is not supported by this registry helper");
    }

    default <T extends Block> Holder<Block> blockWithItem(String modId, String path,
                                                         Function<BlockBehaviour.Properties, T> factory) {
        return blockWithItem(modId, path, factory, BlockItem::new);
    }

    default <T extends Block> Holder<Block> blockWithItem(String modId, String path,
                                                         Function<BlockBehaviour.Properties, T> factory,
                                                         BiFunction<Block, Item.Properties, BlockItem> itemFactory) {
        Holder<Block> block = block(modId, path, factory);
        item(modId, path, properties -> itemFactory.apply(block.value(), properties));
        return block;
    }

    default <T extends BlockEntity> Holder<BlockEntityType<T>> blockEntity(String modId, String path,
                                                                          BlockEntityType.BlockEntitySupplier<T> supplier,
                                                                          Supplier<Block[]> blocks) {
        throw new UnsupportedOperationException("Block entity registration is not supported by this registry helper");
    }

    default <T extends AbstractContainerMenu> Holder<MenuType<T>> menu(String modId, String path,
                                                                      MenuType.MenuSupplier<T> supplier) {
        throw new UnsupportedOperationException("Menu registration is not supported by this registry helper");
    }

    default void addToTab(String modId, ResourceKey<CreativeModeTab> tab, Supplier<Item> item) {
        throw new UnsupportedOperationException("Creative tab modification is not supported by this registry helper");
    }

    Holder<SoundEvent> sound(String modId, String path);

    <T> Holder<DataComponentType<T>> component(String modId, String path, Codec<T> codec,
                                               StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec);

    Holder<CreativeModeTab> tab(String modId, String path, Component title, Supplier<ItemStack> icon,
                                KeenTabEntries entries);

    /**
     * Registers a custom recipe type in the loader's recipe-type registry.
     */
    default <T extends Recipe<?>> RecipeType<T> recipeType(String modId, String path) {
        throw new UnsupportedOperationException("Recipe types are not supported by this registry helper");
    }

    /**
     * Registers a custom recipe serializer backed by a codec and a network stream codec.
     */
    default <T extends Recipe<?>> RecipeSerializer<T> recipeSerializer(String modId, String path,
                                                                        MapCodec<T> codec,
                                                                        StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) {
        throw new UnsupportedOperationException("Recipe serializers are not supported by this registry helper");
    }
}
