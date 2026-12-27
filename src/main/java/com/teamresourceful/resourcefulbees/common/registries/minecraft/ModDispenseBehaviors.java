
package com.teamresourceful.resourcefulbees.common.registries.minecraft;

import com.mojang.serialization.MapCodec;
import com.teamresourceful.resourcefulbees.common.items.dispenser.ScraperDispenserBehavior;
import com.teamresourceful.resourcefulbees.common.items.dispenser.ShearsDispenserBehavior;
import com.teamresourceful.resourcefulbees.common.lib.constants.ModConstants;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDispenseBehaviors {

    public static final DeferredRegister<MapCodec<? extends DispenseBehavior>> BEHAVIORS = DeferredRegister.create(Registries.DISPENSE_BEHAVIOR_TYPE, ModConstants.MOD_ID);

    static {
        BEHAVIORS.register("scraper", () -> ScraperDispenserBehavior.MAP_CODEC);
        BEHAVIORS.register("tiered_hive_shears", () -> ShearsDispenserBehavior.MAP_CODEC);
    }

    private ModDispenseBehaviors() {}

    public static void init(IEventBus modEventBus) {
        BEHAVIORS.register(modEventBus);
    }
}
