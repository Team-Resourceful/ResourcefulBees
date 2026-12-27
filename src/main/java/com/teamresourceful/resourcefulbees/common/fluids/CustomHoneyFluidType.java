package com.teamresourceful.resourcefulbees.common.fluids;

import com.teamresourceful.resourcefulbees.api.data.honey.fluid.HoneyFluidAttributesData;
import com.teamresourceful.resourcefullib.common.fluid.data.FluidProperties;
import net.minecraft.sounds.SoundEvents;

public final class CustomHoneyFluidType {

    public static FluidProperties.Builder create(HoneyFluidAttributesData attributes) {
        return FluidProperties.builder()
                .supportsBoating(attributes.supportsBoating())
                .canDrown(attributes.canDrownIn())
                .canExtinguish(attributes.canExtinguish())
                .canConvertToSource(attributes.canConvertToSource())
                .fallDistanceModifier(0.15f)
                .pathfindable(false)
                .drag(0.5f)
                .itemMovementMultiplier(0.5D)
                .tickRate(30)
                .slopeFindDistance(4)
                .dropOff(1)
                .sounds("bucket_fill", attributes.bucketFill().get())
                .sounds("bucket_empty", attributes.bucketEmpty().get())
                .sounds("fluid_vaporize", SoundEvents.FIRE_EXTINGUISH);
    }
}
