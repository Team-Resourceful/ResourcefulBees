
package com.teamresourceful.resourcefulbees.common.registries.minecraft;

import com.teamresourceful.resourcefulbees.common.lib.constants.ModIdentifier;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;

import java.util.List;

public final class ModDispenseBehaviorKeys {

    public static final ResourceKey<List<DispenseBehavior>> SCRAPER = ResourceKey.create(Registries.DISPENSE_BEHAVIOR, ModIdentifier.of("scraper"));

    private ModDispenseBehaviorKeys() {}
}
