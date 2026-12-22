package com.huziyang520.keenlib.accessory;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.Item;

final class TrinketsEquipment {

    private static final String PACKAGE = "eu.pb4.trinkets.api.";

    private TrinketsEquipment() {
    }

    /**
     * Uses reflection so the library compiles without Trinkets Updated on the classpath.
     */
    static Item.Properties addEquipment(Item.Properties properties, String slotId) throws ReflectiveOperationException {
        Class<?> components = Class.forName(PACKAGE + "component.TrinketDataComponents");
        Object equipmentType = components.getField("EQUIPMENT").get(null);
        Class<?> equippable = Class.forName(PACKAGE + "component.TrinketEquippable");
        Object defaults = equippable.getField("DEFAULT").get(null);
        Object value = equippable.getMethod("withSlots", String[].class)
                .invoke(defaults, (Object) new String[]{slotId});
        return (Item.Properties) Item.Properties.class
                .getMethod("component", DataComponentType.class, Object.class)
                .invoke(properties, equipmentType, value);
    }
}
