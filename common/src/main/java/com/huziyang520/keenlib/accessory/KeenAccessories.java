package com.huziyang520.keenlib.accessory;

import com.huziyang520.keenlib.platform.Services;
import net.minecraft.world.item.Item;

/**
 * Optional accessory-mod integration for wearable items. Curios and Trinkets Updated are never required;
 * every entry point degrades to a no-op when the matching mod is absent.
 */
public final class KeenAccessories {

    private static final String CURIOS = "curios";
    private static final String TRINKETS = "trinkets_updated";

    private KeenAccessories() {
    }

    /**
     * Adds the accessory data for {@code slot} to item properties; call before the item is registered.
     *
     * <p>Trinkets Updated receives its equipment component here. Curios membership stays data-driven: the item
     * must be tagged in {@code curios:<slot>}. Both mods also need the slot granted to players through their
     * entity-slot data files, which a library cannot supply for an arbitrary mod id.
     */
    public static Item.Properties wearable(Item.Properties properties, AccessorySlot slot) {
        if (slot == null || !Services.PLATFORM.isModLoaded(TRINKETS)) {
            return properties;
        }
        try {
            return TrinketsEquipment.addEquipment(properties, slot.trinketsId());
        } catch (Throwable t) {
            return properties;
        }
    }

    /**
     * Client only: draws the item on its owner's head while it is equipped in an accessory slot.
     * Call from the loader's client entry point after the item exists.
     */
    public static void registerHeadRenderer(Item item) {
        if (item == null) {
            return;
        }
        if (!Services.PLATFORM.isModLoaded(TRINKETS) && !Services.PLATFORM.isModLoaded(CURIOS)) {
            return;
        }
        AccessoryRenderers.register(item);
    }
}
