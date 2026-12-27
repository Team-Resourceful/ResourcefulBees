package com.teamresourceful.resourcefulbees.client.registries;

import com.teamresourceful.resourcefulbees.client.registries.minecraft.*;
import net.neoforged.bus.api.IEventBus;

public class ClientRegistryHandler {

    public static void init(IEventBus modEventBus) {
        ModEntityRenderers.init();
        ModTintSources.init(modEventBus);
        ModConditionalProperties.init(modEventBus);
        ModBlockEntityRenderers.init(modEventBus);
        ModMenuScreens.init(modEventBus);
    }
}
