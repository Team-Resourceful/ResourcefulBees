
package com.teamresourceful.resourcefulbees.common.items.dispenser;

import com.mojang.serialization.MapCodec;
import com.teamresourceful.resourcefulbees.common.blocks.TieredBeehiveBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.NonNull;

public final class ScraperDispenserBehavior implements DispenseBehavior {

    public static final ScraperDispenserBehavior INSTANCE = new ScraperDispenserBehavior();
    public static final MapCodec<ScraperDispenserBehavior> MAP_CODEC = MapCodec.unit(INSTANCE);

    private ScraperDispenserBehavior() {}

    @Override
    public @NonNull MapCodec<? extends DispenseBehavior> codec() {
        return MAP_CODEC;
    }

    @Override
    public @NonNull DispenseResult execute(BlockSource source, @NonNull ItemStack stack) {
        ServerLevel level = source.level();
        BlockPos targetPos = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
        BlockState state = level.getBlockState(targetPos);

        if (!(state.getBlock() instanceof TieredBeehiveBlock hive)) {
            return DispenseResult.failure();
        }

        if (state.getValue(BeehiveBlock.HONEY_LEVEL) < 5) {
            return DispenseResult.failure();
        }

        if (TieredBeehiveBlock.dropResourceHoneycomb(hive, level, targetPos, true)) {
            hive.releaseBeesAndResetHoneyLevel(level, state, targetPos, null, BeehiveBlockEntity.BeeReleaseStatus.BEE_RELEASED);
        }

        return DispenseResult.success(stack);
    }
}
