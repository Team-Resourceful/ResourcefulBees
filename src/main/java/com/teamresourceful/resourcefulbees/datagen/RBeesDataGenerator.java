package com.teamresourceful.resourcefulbees.datagen;

import com.teamresourceful.resourcefulbees.common.lib.constants.ModConstants;
import com.teamresourceful.resourcefulbees.common.registries.minecraft.ModDecoratedPotPatterns;
import com.teamresourceful.resourcefulbees.common.registries.minecraft.ModFuels;
import com.teamresourceful.resourcefulbees.datagen.providers.BeekeeperTradeProvider;
import com.teamresourceful.resourcefulbees.datagen.providers.RBeesDataMapProvider;
import com.teamresourceful.resourcefulbees.datagen.providers.RBeesModelProvider;
import com.teamresourceful.resourcefulbees.datagen.providers.lang.RBeesLanguageProvider;
import com.teamresourceful.resourcefulbees.datagen.providers.loottables.RBeesLootTableProvider;
import com.teamresourceful.resourcefulbees.datagen.providers.recipes.RBeesRecipeProvider;
import com.teamresourceful.resourcefulbees.datagen.providers.tags.RBeesBlockTagProvider;
import com.teamresourceful.resourcefulbees.datagen.providers.tags.RBeesFluidTagProvider;
import com.teamresourceful.resourcefulbees.datagen.providers.tags.RBeesItemTagProvider;
import com.teamresourceful.resourcefullib.common.exceptions.UtilityClassException;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.data.event.GatherDataRegistryEntriesEvent;

@EventBusSubscriber
public final class RBeesDataGenerator {

    private RBeesDataGenerator() throws UtilityClassException {
        throw new UtilityClassException();
    }

    @SubscribeEvent
    public static void gatherData(GatherDataEvent.Client event) {
        ModConstants.LOGGER.info("Data Generator Loaded!");

        event.addProvider(RBeesModelProvider::new);
        event.addProvider(RBeesFluidTagProvider::new);
        event.addProvider(RBeesBlockTagProvider::new);
        event.addProvider(BeekeeperTradeProvider::new);
        event.addProvider(RBeesLanguageProvider::new);
        event.addProvider(RBeesItemTagProvider::new);
        event.addProvider(RBeesDataMapProvider::new);
    }

    @SubscribeEvent
    public static void gatherRegistries(GatherDataRegistryEntriesEvent event) {
        event.gatherFor(ModConstants.MOD_ID, "minecraft")
                .recipe(RBeesRecipeProvider::new)
                .add(Registries.LOOT_TABLE, new RBeesLootTableProvider())
                .add(Registries.CONTEXT_INT_PROVIDER, ModFuels::bootstrap);

        event.add(Registries.DECORATED_POT_PATTERN, ModDecoratedPotPatterns::bootstrap);
    }
}
