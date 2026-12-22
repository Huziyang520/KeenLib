package com.huziyang520.keenlib.accessory;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.TooltipDisplay;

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
        Item.Properties updated = (Item.Properties) Item.Properties.class
                .getMethod("component", DataComponentType.class, Object.class)
                .invoke(properties, equipmentType, value);
        // Trinkets shows "Equippable in the ... slot" for every valid item; hide its tooltip block
        // through TooltipDisplay so the slot stays an implementation detail.
        Object attributeType = components.getField("ATTRIBUTE_MODIFIERS").get(null);
        TooltipDisplay display = TooltipDisplay.DEFAULT.withHidden((DataComponentType<?>) attributeType, true);
        return (Item.Properties) Item.Properties.class
                .getMethod("component", DataComponentType.class, Object.class)
                .invoke(updated, DataComponents.TOOLTIP_DISPLAY, display);
    }
}
