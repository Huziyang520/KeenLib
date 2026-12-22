package com.huziyang520.keenlib.accessory;

/**
 * Accessory slot families that KeenLib can expose vanilla-style wearable items to.
 */
public enum AccessorySlot {

    /** Head slot: Curios {@code head}, Trinkets Updated {@code head/hat}. */
    HEAD("head", "head/hat");

    private final String curiosId;
    private final String trinketsId;

    AccessorySlot(String curiosId, String trinketsId) {
        this.curiosId = curiosId;
        this.trinketsId = trinketsId;
    }

    public String curiosId() {
        return curiosId;
    }

    public String trinketsId() {
        return trinketsId;
    }
}
