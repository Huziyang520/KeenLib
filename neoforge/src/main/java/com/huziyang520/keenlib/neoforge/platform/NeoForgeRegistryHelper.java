package com.huziyang520.keenlib.neoforge.platform;

import com.huziyang520.keenlib.platform.services.IRegistryHelper;
import com.huziyang520.keenlib.registry.KeenRegistry;
import com.huziyang520.keenlib.registry.KeenTabEntries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * NeoForge needs one deferred register set per mod id, attached to that mod's event bus.
 */
public class NeoForgeRegistryHelper implements IRegistryHelper {

    private final Map<String, ModRegisters> registers = new HashMap<>();
    private final Map<String, Map<ResourceKey<CreativeModeTab>, List<Supplier<Item>>>> tabItems = new HashMap<>();

    @Override
    public void bind(String modId, Object eventBus) {
        if (!(eventBus instanceof IEventBus bus)) {
            throw new IllegalArgumentException("NeoForge requires the mod event bus when binding " + modId);
        }
        DeferredRegister.Items items = DeferredRegister.createItems(modId);
        DeferredRegister.Blocks blocks = DeferredRegister.createBlocks(modId);
        DeferredRegister<BlockEntityType<?>> blockEntities = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, modId);
        DeferredRegister<MenuType<?>> menus = DeferredRegister.create(Registries.MENU, modId);
        DeferredRegister<EntityType<?>> entities = DeferredRegister.create(Registries.ENTITY_TYPE, modId);
        DeferredRegister<SoundEvent> sounds = DeferredRegister.create(Registries.SOUND_EVENT, modId);
        DeferredRegister.DataComponents components = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, modId);
        DeferredRegister<CreativeModeTab> tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, modId);
        DeferredRegister<RecipeType<?>> recipeTypes = DeferredRegister.create(Registries.RECIPE_TYPE, modId);
        DeferredRegister<RecipeSerializer<?>> recipeSerializers = DeferredRegister.create(Registries.RECIPE_SERIALIZER, modId);
        blocks.register(bus);
        items.register(bus);
        blockEntities.register(bus);
        menus.register(bus);
        entities.register(bus);
        sounds.register(bus);
        components.register(bus);
        tabs.register(bus);
        recipeTypes.register(bus);
        recipeSerializers.register(bus);
        Map<ResourceKey<CreativeModeTab>, List<Supplier<Item>>> perModTabs = new HashMap<>();
        tabItems.put(modId, perModTabs);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            for (Supplier<Item> item : perModTabs.getOrDefault(event.getTabKey(), List.of())) {
                event.accept(item.get());
            }
        });
        registers.put(modId, new ModRegisters(items, blocks, blockEntities, menus, entities, sounds, components,
                tabs, recipeTypes, recipeSerializers));
    }

    @Override
    public <T extends Item> Holder<Item> item(String modId, String path, Function<Item.Properties, T> factory) {
        return registers(modId).items.registerItem(path, factory);
    }

    @Override
    public <T extends Block> Holder<Block> block(String modId, String path,
                                                 Function<BlockBehaviour.Properties, T> factory) {
        return registers(modId).blocks.registerBlock(path, factory);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> Holder<BlockEntityType<T>> blockEntity(String modId, String path,
                                                                          BlockEntityType.BlockEntitySupplier<T> supplier,
                                                                          Supplier<Block[]> blocks) {
        return (Holder<BlockEntityType<T>>) (Holder<?>) registers(modId).blockEntities.register(path,
                () -> new BlockEntityType<>(supplier, Set.of(blocks.get())));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends AbstractContainerMenu> Holder<MenuType<T>> menu(String modId, String path,
                                                                      MenuType.MenuSupplier<T> supplier) {
        return (Holder<MenuType<T>>) (Holder<?>) registers(modId).menus.register(path,
                () -> new MenuType<>(supplier, FeatureFlagSet.of()));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends Entity> Supplier<EntityType<T>> entity(String modId, String path,
                                                               Supplier<EntityType.Builder<T>> builder) {
        var holder = registers(modId).entities.register(path,
                () -> builder.get().build(ResourceKey.create(Registries.ENTITY_TYPE,
                        KeenRegistry.of(modId).id(path))));
        return () -> (EntityType<T>) holder.get();
    }

    @Override
    public void addToTab(String modId, ResourceKey<CreativeModeTab> tab, Supplier<Item> item) {
        tabItems.computeIfAbsent(modId, ignored -> new HashMap<>())
                .computeIfAbsent(tab, ignored -> new ArrayList<>())
                .add(item);
    }

    @Override
    public Holder<SoundEvent> sound(String modId, String path) {
        return registers(modId).sounds.register(path, () -> SoundEvent.createVariableRangeEvent(
                com.huziyang520.keenlib.registry.KeenRegistry.of(modId).id(path)));
    }

    @Override
    public <T> Holder<DataComponentType<T>> component(String modId, String path, Codec<T> codec,
                                                      StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec) {
        return cast(registers(modId).components.<T>registerComponentType(path,
                builder -> builder.persistent(codec).networkSynchronized(streamCodec)));
    }

    @Override
    public Holder<CreativeModeTab> tab(String modId, String path, Component title, Supplier<ItemStack> icon,
                                       KeenTabEntries entries) {
        return registers(modId).tabs.register(path, () -> CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                .title(title)
                .icon(icon)
                .displayItems((parameters, output) -> entries.addTo(output::accept))
                .build());
    }

    @Override
    public <T extends Recipe<?>> RecipeType<T> recipeType(String modId, String path) {
        RecipeType<T> type = new RecipeType<T>() {
            @Override
            public String toString() {
                return modId + ":" + path;
            }
        };
        registers(modId).recipeTypes.register(path, () -> type);
        return type;
    }

    @Override
    public <T extends Recipe<?>> RecipeSerializer<T> recipeSerializer(String modId, String path,
                                                                        MapCodec<T> codec,
                                                                        StreamCodec<RegistryFriendlyByteBuf, T> streamCodec) {
        RecipeSerializer<T> serializer = new RecipeSerializer<>(codec, streamCodec);
        registers(modId).recipeSerializers.register(path, () -> serializer);
        return serializer;
    }

    private ModRegisters registers(String modId) {
        ModRegisters found = registers.get(modId);
        if (found == null) {
            throw new IllegalStateException("Registry helper is not bound for " + modId);
        }
        return found;
    }

    @SuppressWarnings("unchecked")
    private static <T> Holder<DataComponentType<T>> cast(Holder<DataComponentType<?>> holder) {
        return (Holder<DataComponentType<T>>) (Holder<?>) holder;
    }

    private record ModRegisters(DeferredRegister.Items items, DeferredRegister.Blocks blocks,
                                DeferredRegister<BlockEntityType<?>> blockEntities,
                                DeferredRegister<MenuType<?>> menus,
                                DeferredRegister<EntityType<?>> entities,
                                 DeferredRegister<SoundEvent> sounds,
                                 DeferredRegister.DataComponents components,
                                 DeferredRegister<CreativeModeTab> tabs,
                                 DeferredRegister<RecipeType<?>> recipeTypes,
                                 DeferredRegister<RecipeSerializer<?>> recipeSerializers) {
    }
}
