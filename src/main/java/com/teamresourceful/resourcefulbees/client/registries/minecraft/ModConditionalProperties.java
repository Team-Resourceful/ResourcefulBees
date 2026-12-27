package com.teamresourceful.resourcefulbees.client.registries.minecraft;

import com.mojang.serialization.MapCodec;
import com.teamresourceful.resourcefulbees.client.model.property.FilledBeeJarProperty;
import com.teamresourceful.resourcefulbees.common.lib.constants.ModConstants;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModConditionalProperties {

    private static final DeferredRegister<MapCodec<? extends ConditionalItemModelProperty>> CONDITIONAL_PROPERTIES = DeferredRegister.create(ClientRegistries.CONDITIONAL_ITEM_MODEL_PROPERTY_TYPE, ModConstants.MOD_ID);

    static {
        CONDITIONAL_PROPERTIES.register("filled_bee_jar", () -> FilledBeeJarProperty.MAP_CODEC);
    }

    public static void init(IEventBus modEventBus) {
        CONDITIONAL_PROPERTIES.register(modEventBus);
    }
}
