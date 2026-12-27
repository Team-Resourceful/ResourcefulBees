package com.teamresourceful.resourcefulbees.common.fluids;

import com.teamresourceful.resourcefullib.common.fluid.data.FluidProperties;
import net.minecraft.sounds.SoundEvents;

public final class HoneyFluidType {

    public static FluidProperties.Builder create() {
        return FluidProperties.builder()
                .supportsBoating(true)
                .canDrown(true)
                .canExtinguish(true)
                .canConvertToSource(false)
                .fallDistanceModifier(0.15f)
                .pathfindable(false)
                .drag(0.5f)
                .itemMovementMultiplier(0.5D)
                .tickRate(30)
                .slopeFindDistance(4)
                .dropOff(1)
                .sounds("bucket_fill", SoundEvents.BUCKET_FILL)
                .sounds("bucket_empty", SoundEvents.BUCKET_EMPTY)
                .sounds("fluid_vaporize", SoundEvents.GENERIC_EXTINGUISH_FIRE);
    }
}
