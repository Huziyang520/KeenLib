package com.huziyang520.keenlib.registry;

import com.huziyang520.keenlib.platform.Services;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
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
 * Loader-neutral registration entry point; obtain one instance per mod id.
 */
public final class KeenRegistry {

    private final String modId;

    private KeenRegistry(String modId) {
        this.modId = modId;
    }

    public static KeenRegistry of(String modId) {
        return new KeenRegistry(modId);
    }

    /**
     * Wires this mod id to the current loader context; Fabric ignores the bus.
     */
    public void bind(Object eventBus) {
        Services.REGISTRY.bind(modId, eventBus);
    }

    public String modId() {
        return modId;
    }

    public Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(modId, path);
    }

    public <T extends Item> Holder<Item> item(String path, Function<Item.Properties, T> factory) {
        return Services.REGISTRY.item(modId, path, factory);
    }

    public Holder<Item> item(String path, ItemFactory factory) {
        return Services.REGISTRY.item(modId, path, factory);
    }

    public Holder<Item> item(String path) {
        return item(path, Item::new);
    }

    public <T extends Entity> Supplier<EntityType<T>> entity(String path, Supplier<EntityType.Builder<T>> builder) {
        return Services.REGISTRY.entity(modId, path, builder);
    }

    public <T extends Block> Holder<Block> block(String path, Function<BlockBehaviour.Properties, T> factory) {
        return Services.REGISTRY.block(modId, path, factory);
    }

    public <T extends Block> Holder<Block> blockWithItem(String path,
                                                        Function<BlockBehaviour.Properties, T> factory) {
        return Services.REGISTRY.blockWithItem(modId, path, factory);
    }

    public <T extends Block> Holder<Block> blockWithItem(String path,
                                                        Function<BlockBehaviour.Properties, T> factory,
                                                        BiFunction<Block, Item.Properties, BlockItem> itemFactory) {
        return Services.REGISTRY.blockWithItem(modId, path, factory, itemFactory);
    }

    public <T extends BlockEntity> Holder<BlockEntityType<T>> blockEntity(String path,
                                                                         BlockEntityType.BlockEntitySupplier<T> supplier,
                                                                         Supplier<Block[]> blocks) {
        return Services.REGISTRY.blockEntity(modId, path, supplier, blocks);
    }

    public <T extends AbstractContainerMenu> Holder<MenuType<T>> menu(String path,
                                                                      MenuType.MenuSupplier<T> supplier) {
        return Services.REGISTRY.menu(modId, path, supplier);
    }

    public void addToTab(ResourceKey<CreativeModeTab> tab, Supplier<Item> item) {
        Services.REGISTRY.addToTab(modId, tab, item);
    }

    public Holder<SoundEvent> sound(String path) {
        return Services.REGISTRY.sound(modId, path);
    }

    public <T> Holder<DataComponentType<T>> component(String path, Codec<T> codec,
                                                      StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec) {
        return Services.REGISTRY.component(modId, path, codec, streamCodec);
    }

    public Holder<CreativeModeTab> tab(String path, Component title, Supplier<ItemStack> icon,
                                       KeenTabEntries entries) {
        return Services.REGISTRY.tab(modId, path, title, icon, entries);
    }

    /**
     * Registers a custom recipe type; bind this registry to the mod event bus first on NeoForge.
     */
    public <T extends Recipe<?>> RecipeType<T> recipeType(String path) {
        return Services.REGISTRY.recipeType(modId, path);
    }

    /**
     * Registers a custom recipe serializer; bind this registry to the mod event bus first on NeoForge.
     */
    public <T extends Recipe<?>> RecipeSerializer<T> recipeSerializer(String path, MapCodec<T> codec,
                                                                       StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) {
        return Services.REGISTRY.recipeSerializer(modId, path, codec, streamCodec);
    }
}
