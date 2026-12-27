package com.teamresourceful.resourcefulbees.client.registries.minecraft;

import com.mojang.serialization.MapCodec;
import com.teamresourceful.resourcefulbees.client.tints.*;
import com.teamresourceful.resourcefulbees.common.lib.constants.ModConstants;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.core.registries.ClientRegistries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModTintSources {

    private static final DeferredRegister<MapCodec<? extends ItemTintSource>> ITEM_TINT_SOURCES = DeferredRegister.create(ClientRegistries.ITEM_TINT_SOURCE_TYPE, ModConstants.MOD_ID);

    static {
        ITEM_TINT_SOURCES.register("honeycomb", () -> HoneycombTintSource.CODEC);
        ITEM_TINT_SOURCES.register("honeycomb_block", () -> HoneycombBlockItemTintSource.CODEC);
        ITEM_TINT_SOURCES.register("honey_block", () -> HoneyBlockBlockItemTintSource.CODEC);
        ITEM_TINT_SOURCES.register("honey_bottle", () -> HoneyBottleTintSource.CODEC);
        ITEM_TINT_SOURCES.register("filled_bee_jar", () -> FilledBeeJarTintSource.CODEC);
        ITEM_TINT_SOURCES.register("bee_spawn_egg", () -> BeeSpawnEggTintSource.CODEC);
        ITEM_TINT_SOURCES.register("pollen", () -> PollenTintSource.CODEC);
    }

    public static void init(IEventBus modEventBus) {
        ITEM_TINT_SOURCES.register(modEventBus);
    }
}
