package com.huziyang520.keenlib.fabric;

import com.huziyang520.keenlib.KeenLib;
import com.huziyang520.keenlib.mob.KeenMobEquipment;
import com.huziyang520.keenlib.platform.Services;
import com.huziyang520.keenlib.recipe.KeenRecipes;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.world.entity.Mob;

public class KeenLibFabric implements ModInitializer, ClientModInitializer {

    @Override
    public void onInitialize() {
        KeenLib.init();
        KeenRecipes.bootstrap(null);
        FabricRecipeSync.register();
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob) {
                KeenMobEquipment.applyOnJoin(mob);
            }
        });
    }

    @Override
    public void onInitializeClient() {
        KeenLib.init();
        if (Services.PLATFORM.isModLoaded("forgeconfigapiport")) {
            com.huziyang520.keenlib.fabric.client.FcapScreenBridge.installKeenLib();
        }
    }
}
