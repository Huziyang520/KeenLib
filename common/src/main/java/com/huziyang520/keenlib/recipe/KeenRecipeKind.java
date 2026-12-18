package com.huziyang520.keenlib.recipe;

/**
 * The five in-world conversion families provided by KeenLib.
 */
public enum KeenRecipeKind {
    ANVIL_SMASHING("anvil_smashing"),
    LIGHTNING("lightning"),
    FLUID_CRAFTING("fluid_crafting"),
    FIRE_TRANSMUTATION("fire_transmutation"),
    EXPLOSION_TRANSMUTATION("explosion_transmutation");

    private final String id;

    KeenRecipeKind(String id) {
        this.id = id;
    }

    /**
     * The path used for both the recipe type and the recipe serializer.
     */
    public String id() {
        return id;
    }

    public String translationKey() {
        return "jei.keenlib.category." + id;
    }

    public KeenOutputProtection defaultProtection() {
        return this == LIGHTNING || this == FIRE_TRANSMUTATION || this == EXPLOSION_TRANSMUTATION
                ? KeenOutputProtection.UNTIL_PICKED_UP
                : KeenOutputProtection.NONE;
    }

    public double defaultRadius() {
        return switch (this) {
            case ANVIL_SMASHING -> 0.25;
            case LIGHTNING -> 3.0;
            default -> 0.0;
        };
    }
}
