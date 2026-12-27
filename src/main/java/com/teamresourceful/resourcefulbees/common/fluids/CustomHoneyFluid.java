
package com.teamresourceful.resourcefulbees.common.fluids;

import com.teamresourceful.resourcefulbees.api.data.honey.fluid.HoneyFluidData;
import com.teamresourceful.resourcefullib.common.color.Color;
import com.teamresourceful.resourcefullib.common.fluid.ResourcefulFlowingFluid;
import com.teamresourceful.resourcefullib.common.fluid.data.FluidData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.NonNull;

public class CustomHoneyFluid extends ResourcefulFlowingFluid {

    private final HoneyFluidData honeyFluidData;
    private final Color color;

    public CustomHoneyFluid(HoneyFluidData honeyFluidData, FluidData data) {
        super(data);
        this.honeyFluidData = honeyFluidData;
        this.color = honeyFluidData.renderData().color();
    }

    public HoneyFluidData getHoneyFluidData() {
        return honeyFluidData;
    }

    public int color() {
        return color.getOpaqueValue();
    }

    @Override
    protected boolean canBeReplacedWith(@NonNull FluidState state, @NonNull BlockGetter level, @NonNull BlockPos pos, @NonNull FluidState other, @NonNull Direction direction) {
        return false;
    }

    @Override
    public boolean canHydrate(@NonNull FluidState state, @NonNull BlockGetter getter, @NonNull BlockState source, @NonNull BlockPos sourcePos) {
        return this.honeyFluidData.fluidAttributesData().canHydrate();
    }

    @Override
    public boolean canHydrate(@NonNull Entity entity) {
        return this.honeyFluidData.fluidAttributesData().canHydrate();
    }
}
