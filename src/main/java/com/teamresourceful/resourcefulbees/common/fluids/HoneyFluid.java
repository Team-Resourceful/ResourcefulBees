
package com.teamresourceful.resourcefulbees.common.fluids;

import com.teamresourceful.resourcefullib.common.fluid.ResourcefulFlowingFluid;
import com.teamresourceful.resourcefullib.common.fluid.data.FluidData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.NonNull;

public class HoneyFluid extends ResourcefulFlowingFluid {

    public HoneyFluid(FluidData data) {
        super(data);
    }

    @Override
    protected boolean canBeReplacedWith(@NonNull FluidState state, @NonNull BlockGetter level, @NonNull BlockPos pos, @NonNull FluidState other, @NonNull Direction direction) {
        return false;
    }
}
