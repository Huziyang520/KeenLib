package com.huziyang520.keenlib.neoforge.client;

import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/**
 * Attaches the native configuration screen to a business mod's own mod list entry.
 *
 * <p>Client-only: NeoForge shows no config button for a container that registered no factory.
 */
public final class NeoForgeScreenBridge {

    private NeoForgeScreenBridge() {
    }

    /** Gives that container its own entry; the caller is responsible for the client-side guard. */
    public static void attachTo(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class,
                (minecraft, parent) -> new ConfigurationScreen(container, parent,
                        (context, key, element) -> element));
    }
}
