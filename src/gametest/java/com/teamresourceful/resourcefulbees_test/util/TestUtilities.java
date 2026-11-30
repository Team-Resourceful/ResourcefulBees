package com.teamresourceful.resourcefulbees_test.util;

import com.teamresourceful.resourcefulbees.common.blockentities.ColonyControllerBlockEntity;
import com.teamresourceful.resourcefulbees.common.entities.CustomBeeEntityType;
import com.teamresourceful.resourcefulbees.common.entities.entity.ResourcefulBee;
import com.teamresourceful.resourcefulbees.common.registries.minecraft.ModBlocks;
import com.teamresourceful.resourcefulbees.common.registries.minecraft.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.transfer.item.ItemResource;

public class TestUtilities {

    private static final Identifier TEST_BEE_ID = Identifier.fromNamespaceAndPath("resourcefulbees_test", "gametest_bee");

    public static ResourcefulBee createSpawnedTestBee(GameTestHelper helper) {
        ResourcefulBee bee = createUnspawnedTestBee(helper);

        BlockPos pos = helper.absolutePos(new BlockPos(4, 3, 4));
        bee.setPos(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);

        if (!helper.getLevel().addFreshEntity(bee)) {
            throw new IllegalStateException("Failed to spawn ResourcefulBee for GameTest");
        }

        return bee;
    }

    public static ResourcefulBee createUnspawnedTestBee(GameTestHelper helper) {
        ResourcefulBee bee = createBee(helper);

        if (bee == null) {
            helper.fail("Failed to construct test bee");
            throw new IllegalStateException("Missing GameTest bee: " + TEST_BEE_ID);
        }

        helper.assertTrue(bee.hasCourierAbility(), "GameTest bee should have the COURIER ability");
        helper.assertTrue(bee.getCourierAbility() != null, "GameTest bee should resolve CourierAbility");

        return bee;
    }

    private static ResourcefulBee createBee(GameTestHelper helper) {
        var entry = ModEntities.getModBees().get(TEST_BEE_ID);

        if (entry == null) {
            helper.fail("Missing GameTest bee: " + TEST_BEE_ID);
            throw new IllegalStateException("Missing GameTest bee: " + TEST_BEE_ID);
        }

        CustomBeeEntityType<ResourcefulBee> type = entry.get();

        return type.create(helper.getLevel(), EntitySpawnReason.COMMAND);
    }


    public static ChestBlockEntity createChest(GameTestHelper helper, BlockPos relativePos) {
        helper.setBlock(relativePos, Blocks.CHEST);

        ChestBlockEntity chest = helper.getBlockEntity(relativePos, ChestBlockEntity.class);

        chest.clearContent();
        return chest;
    }

    public static ColonyControllerBlockEntity createController(GameTestHelper helper, BlockPos relativePos) {
        helper.setBlock(relativePos, ModBlocks.COLONY_CONTROLLER.get());

        return helper.getBlockEntity(relativePos, ColonyControllerBlockEntity.class);
    }

    public static int countItems(Container container, Item item) {
        int count = 0;

        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);

            if (stack.is(item)) {
                count += stack.getCount();
            }
        }

        return count;
    }

    public static void setChestItem(ChestBlockEntity chest, Item item, int amount) {
        chest.clearContent();

        if (amount > 0) {
            chest.setItem(0, new ItemStack(item, amount));
        }
    }

    public static int countAllItems(Container container) {
        int total = 0;

        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            total += container.getItem(slot).getCount();
        }

        return total;
    }

    public static int countIronCargo(ResourcefulBee bee) {
        int total = 0;

        var cargo = bee.getCourierCargo();

        for (int slot = 0; slot < cargo.size(); slot++) {
            ItemResource resource = cargo.getResource(slot);
            int amount = cargo.getAmountAsInt(slot);

            if (amount <= 0 || resource.isEmpty()) {
                continue;
            }

            ItemStack stack = resource.toStack(amount);

            if (stack.is(Items.IRON_INGOT)) {
                total += stack.getCount();
            }
        }

        return total;
    }
}
