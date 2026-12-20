package com.huziyang520.keenlib.config;

import net.minecraft.network.chat.Component;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class KeenConfigApi {

    // Mods may register business configs from parallel modloading-worker threads.
    private static final Map<String, KeenBusinessConfig> BUSINESS = new ConcurrentHashMap<>();

    private KeenConfigApi() {
    }
    public static KeenBusinessConfig business(String modId, String displayName) {
        return business(modId, Component.literal(displayName));
    }
    public static KeenBusinessConfig business(String modId, Component displayName) {
        return BUSINESS.computeIfAbsent(modId, id -> new KeenBusinessConfig(id, displayName));
    }
    public static Collection<KeenBusinessConfig> businesses() {
        return BUSINESS.values();
    }
    public static KeenBusinessConfig find(String modId) {
        return BUSINESS.get(modId);
    }
    public static boolean hasBusinesses() {
        return !BUSINESS.isEmpty();
    }
}
