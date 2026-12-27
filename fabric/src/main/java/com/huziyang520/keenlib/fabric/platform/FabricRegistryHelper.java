package com.huziyang520.keenlib.fabric.platform;

import com.huziyang520.keenlib.Constants;
import com.huziyang520.keenlib.platform.services.IRegistryHelper;
import com.huziyang520.keenlib.registry.KeenTabEntries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Fabric registrations go straight into the built-in registries.
 */
public class FabricRegistryHelper implements IRegistryHelper {

    @Override
    public void bind(String modId, Object eventBus) {
        // Fabric needs no per-mod registration context.
    }

    @Override
    public <T extends Item> Holder<Item> item(String modId, String path, Function<Item.Properties, T> factory) {
        Identifier id = Identifier.fromNamespaceAndPath(modId, path);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        Item item = Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
        return BuiltInRegistries.ITEM.wrapAsHolder(item);
    }

    @Override
    public <T extends Entity> Supplier<EntityType<T>> entity(String modId, String path,
                                                               Supplier<EntityType.Builder<T>> builder) {
        Identifier id = Identifier.fromNamespaceAndPath(modId, path);
        EntityType<T> type = builder.get().build(ResourceKey.create(Registries.ENTITY_TYPE, id));
        Registry.register(BuiltInRegistries.ENTITY_TYPE, id, type);
        return () -> type;
    }

    @Override
    public <T extends Block> Holder<Block> block(String modId, String path,
                                                 Function<BlockBehaviour.Properties, T> factory) {
        Identifier id = Identifier.fromNamespaceAndPath(modId, path);
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
        Block block = Registry.register(BuiltInRegistries.BLOCK, key,
                factory.apply(BlockBehaviour.Properties.of().setId(key)));
        return BuiltInRegistries.BLOCK.wrapAsHolder(block);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> Holder<BlockEntityType<T>> blockEntity(String modId, String path,
                                                                          BlockEntityType.BlockEntitySupplier<T> supplier,
                                                                          Supplier<Block[]> blocks) {
        Identifier id = Identifier.fromNamespaceAndPath(modId, path);
        BlockEntityType<T> type = new BlockEntityType<>(supplier, Set.of(blocks.get()));
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id, type);
        return (Holder<BlockEntityType<T>>) (Holder<?>) BuiltInRegistries.BLOCK_ENTITY_TYPE.wrapAsHolder(type);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends AbstractContainerMenu> Holder<MenuType<T>> menu(String modId, String path,
                                                                      MenuType.MenuSupplier<T> supplier) {
        Identifier id = Identifier.fromNamespaceAndPath(modId, path);
        MenuType<T> type = new MenuType<>(supplier, FeatureFlagSet.of());
        Registry.register(BuiltInRegistries.MENU, id, type);
        return (Holder<MenuType<T>>) (Holder<?>) BuiltInRegistries.MENU.wrapAsHolder(type);
    }

    @Override
    public void addToTab(String modId, ResourceKey<CreativeModeTab> tab, Supplier<Item> item) {
        try {
            Class<?> events = Class.forName("net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents");
            Object event = events.getMethod("modifyOutputEvent", ResourceKey.class).invoke(null, tab);
            java.util.function.Consumer<Object> listener = output -> ((CreativeModeTab.Output) output).accept(item.get());
            java.lang.reflect.Method register = event.getClass().getMethod("register", java.util.function.Consumer.class);
            register.setAccessible(true);
            register.invoke(event, listener);
        } catch (Throwable throwable) {
            Constants.LOG.error("Creative tab modification of {} failed", modId, throwable);
        }
    }

    @Override
    public Holder<SoundEvent> sound(String modId, String path) {
        Identifier id = Identifier.fromNamespaceAndPath(modId, path);
        SoundEvent event = Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
        return BuiltInRegistries.SOUND_EVENT.wrapAsHolder(event);
    }

    @Override
    public <T> Holder<DataComponentType<T>> component(String modId, String path, Codec<T> codec,
                                                      StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec) {
        Identifier id = Identifier.fromNamespaceAndPath(modId, path);
        DataComponentType<T> type = DataComponentType.<T>builder()
                .persistent(codec)
                .networkSynchronized(streamCodec)
                .build();
        DataComponentType<?> registered = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id, type);
        return wrapComponent(registered);
    }

    @Override
    public Holder<CreativeModeTab> tab(String modId, String path, Component title, Supplier<ItemStack> icon,
                                       KeenTabEntries entries) {
        Identifier id = Identifier.fromNamespaceAndPath(modId, path);
        CreativeModeTab tab = tabBuilder()
                .title(title)
                .icon(icon)
                .displayItems((parameters, output) -> entries.addTo(output::accept))
                .build();
        CreativeModeTab registered = Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id, tab);
        return BuiltInRegistries.CREATIVE_MODE_TAB.wrapAsHolder(registered);
    }

    @Override
    public <T extends Recipe<?>> RecipeType<T> recipeType(String modId, String path) {
        Identifier id = Identifier.fromNamespaceAndPath(modId, path);
        RecipeType<T> type = new RecipeType<T>() {
            @Override
            public String toString() {
                return id.toString();
            }
        };
        Registry.register(BuiltInRegistries.RECIPE_TYPE, id, type);
        return type;
    }

    @Override
    public <T extends Recipe<?>> RecipeSerializer<T> recipeSerializer(String modId, String path,
                                                                        MapCodec<T> codec,
                                                                        StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) {
        Identifier id = Identifier.fromNamespaceAndPath(modId, path);
        RecipeSerializer<T> serializer = new RecipeSerializer<>(codec, streamCodec);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, id, serializer);
        return serializer;
    }

    /**
     * Fabric API places custom tabs after the vanilla ones; without it fall back to the vanilla builder.
     */
    private static CreativeModeTab.Builder tabBuilder() {
        try {
            Class<?> factory = Class.forName("net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab");
            return (CreativeModeTab.Builder) factory.getMethod("builder").invoke(null);
        } catch (Throwable ignored) {
            return CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> Holder<DataComponentType<T>> wrapComponent(DataComponentType<?> type) {
        return (Holder<DataComponentType<T>>) (Holder<?>) BuiltInRegistries.DATA_COMPONENT_TYPE.wrapAsHolder(type);
    }
}
