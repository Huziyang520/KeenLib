package com.huziyang520.keenlib.neoforge;

import com.huziyang520.keenlib.Constants;
import com.huziyang520.keenlib.KeenLib;
import com.huziyang520.keenlib.neoforge.platform.NeoForgeConfigSpecHelper;
import com.huziyang520.keenlib.recipe.KeenRecipes;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

@Mod(Constants.MOD_ID)
public class KeenLibNeoForge {

    // The side comes from NeoForge rather than a class-presence check: the client screen API is present in
    // the universal jar on a dedicated server too, so a lookup succeeds and then dies on Minecraft client classes.
    public KeenLibNeoForge(IEventBus eventBus, ModContainer container, Dist dist) {

        Constants.LOG.debug("KeenNeoForge constructor");
        KeenLib.init();
        KeenRecipes.bootstrap(eventBus);
        NeoForgeConfigSpecHelper.install(eventBus);
        if (dist.isClient()) {
            KeenLibNeoForgeClient.registerConfigScreen(container);
        }
    }
}
