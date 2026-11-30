
package com.teamresourceful.resourcefulbees_test.logistics;

import com.teamresourceful.resourcefulbees.common.logistics.*;
import com.teamresourceful.resourcefulbees_test.util.CourierTestFixtures;
import com.teamresourceful.resourcefulbees_test.util.TestUtilities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.Map;
import java.util.UUID;

public final class CourierTransferGameTests {

    private static final BlockPos SOURCE = new BlockPos(1, 2, 1);
    private static final BlockPos DESTINATION = new BlockPos(3, 2, 1);

    private static final int CHEST_STACK_SIZE = 64;

    private CourierTransferGameTests() {
    }

    private record Fixture(
            ChestBlockEntity source,
            ChestBlockEntity destination,
            CourierRoute route
    ) {
    }

    private static Fixture setup(GameTestHelper helper, boolean enabled) {
        ChestBlockEntity source = TestUtilities.createChest(helper, SOURCE);

        ChestBlockEntity destination = TestUtilities.createChest(helper, DESTINATION);

        CourierRoute route = CourierTestFixtures.createRoute(helper, UUID.randomUUID(), SOURCE, DESTINATION, CourierResourceType.ITEM, CourierRouteExecutionMode.COURIER, 0).withEnabled(enabled);

        return new Fixture(source, destination, route);
    }

    private static Fixture setup(GameTestHelper helper) {
        return setup(helper, true);
    }

    private static int count(ChestBlockEntity chest) {
        return TestUtilities.countAllItems(chest);
    }

    private static void fillDestination(ChestBlockEntity destination) {
        for (int slot = 0; slot < destination.getContainerSize(); slot++) {
            destination.setItem(slot, new ItemStack(Items.IRON_INGOT, CourierTransferGameTests.CHEST_STACK_SIZE));
        }
    }

    private static void assertInventoryCounts(GameTestHelper helper, Fixture fixture, int expectedSource, int expectedDestination) {
        int source = count(fixture.source());
        int destination = count(fixture.destination());

        helper.assertTrue(source == expectedSource && destination == expectedDestination, "Unexpected inventory counts: source=" + source + ", destination=" + destination + ", expected=" + expectedSource + "/" + expectedDestination);
    }

    public static void transfersItems(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        TestUtilities.setChestItem(fixture.source(), Items.IRON_INGOT, 32);

        var result = CourierTransferEngine.transfer(helper.getLevel(), fixture.route(), 16);

        helper.assertTrue(result.amountMoved() == 16, "Expected 16 transferred items, got " + result.amountMoved());

        assertInventoryCounts(helper, fixture, 16, 16);

        helper.succeed();
    }

    public static void emptySource(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        var result = CourierTransferEngine.transfer(helper.getLevel(), fixture.route(), 16);

        helper.assertTrue(result.status() == TransferStatus.SOURCE_EMPTY, "Expected SOURCE_EMPTY, got " + result.status());

        helper.succeed();
    }

    public static void disabledRoute(GameTestHelper helper) {
        Fixture fixture = setup(helper, false);

        TestUtilities.setChestItem(fixture.source(), Items.IRON_INGOT, 32);

        var result = CourierTransferEngine.transfer(helper.getLevel(), fixture.route(), 16);

        helper.assertTrue(result.status() == TransferStatus.DISABLED && result.amountMoved() == 0, "Disabled route performed a transfer");

        assertInventoryCounts(helper, fixture, 32, 0);

        helper.succeed();
    }

    public static void partialTransfer(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        TestUtilities.setChestItem(fixture.source(), Items.IRON_INGOT, 32);

        // All destination slots are full except for five
        // available spaces in slot zero.
        fillDestination(fixture.destination());

        fixture.destination().setItem(0, new ItemStack(Items.IRON_INGOT, 59));

        var result = CourierTransferEngine.transfer(helper.getLevel(), fixture.route(), 16);

        helper.assertTrue(result.status() == TransferStatus.PARTIAL && result.amountMoved() == 5, "Expected PARTIAL transfer of 5, got " + result.status() + " / " + result.amountMoved());

        helper.assertTrue(fixture.source().getItem(0).getCount() == 27 && fixture.destination().getItem(0).getCount() == 64, "Partial transfer produced incorrect inventory counts");

        helper.succeed();
    }

    public static void fullDestination(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        TestUtilities.setChestItem(fixture.source(), Items.IRON_INGOT, 32);

        fillDestination(fixture.destination());

        int initialDestination = count(fixture.destination());

        var result = CourierTransferEngine.transfer(helper.getLevel(), fixture.route(), 16);

        helper.assertTrue(result.status() == TransferStatus.DESTINATION_FULL && result.amountMoved() == 0, "Expected DESTINATION_FULL with zero items moved");

        assertInventoryCounts(helper, fixture, 32, initialDestination);

        helper.succeed();
    }

    public static void respectsTransferLimit(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        TestUtilities.setChestItem(fixture.source(), Items.IRON_INGOT, 32);

        var result = CourierTransferEngine.transfer(helper.getLevel(), fixture.route(), 4);

        helper.assertTrue(result.amountMoved() == 4 && result.status() == TransferStatus.SUCCESS, "Expected exactly 4 transferred items");

        assertInventoryCounts(helper, fixture, 28, 4);

        helper.succeed();
    }

    public static void preservesItemCount(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        fixture.source().setItem(0, new ItemStack(Items.IRON_INGOT, 64));

        fixture.source().setItem(1, new ItemStack(Items.IRON_INGOT, 32));

        int originalTotal = count(fixture.source()) + count(fixture.destination());

        int totalMoved = 0;

        for (int attempt = 0; attempt < 8; attempt++) {
            var result = CourierTransferEngine.transfer(helper.getLevel(), fixture.route(), 16);

            totalMoved += result.amountMoved();

            int currentTotal = count(fixture.source()) + count(fixture.destination());

            helper.assertTrue(currentTotal == originalTotal, "Items were created or destroyed on attempt " + attempt);
        }

        helper.assertTrue(totalMoved == 96, "Expected 96 transferred items, got " + totalMoved);

        assertInventoryCounts(helper, fixture, 0, 96);

        helper.succeed();
    }

    public static void differentItemTypes(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        TestUtilities.setChestItem(fixture.source(), Items.IRON_INGOT, 32);

        TestUtilities.setChestItem(fixture.destination(), Items.GOLD_INGOT, 32);

        var result = CourierTransferEngine.transfer(helper.getLevel(), fixture.route(), 16);

        helper.assertTrue(result.amountMoved() == 16, "Expected 16 iron ingots transferred");

        helper.assertTrue(fixture.destination().getItem(0).is(Items.GOLD_INGOT) && fixture.destination().getItem(0).getCount() == 32, "Existing gold stack was modified");

        helper.assertTrue(TestUtilities.countItems(fixture.destination(), Items.IRON_INGOT) == 16 && count(fixture.source()) == 16, "Item types were merged or transferred incorrectly");

        helper.succeed();
    }

    public static void missingDestination(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        TestUtilities.setChestItem(fixture.source(), Items.IRON_INGOT, 32);

        // Remove the destination inventory after route creation.
        helper.setBlock(DESTINATION, Blocks.AIR);

        var result = CourierTransferEngine.transfer(helper.getLevel(), fixture.route(), 16);

        helper.assertTrue(result.status() == TransferStatus.DESTINATION_UNAVAILABLE && result.amountMoved() == 0, "Expected DESTINATION_UNAVAILABLE");

        helper.assertTrue(count(fixture.source()) == 32, "Missing destination caused item loss");

        helper.succeed();
    }

    public static void unsupportedResource(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        for (CourierResourceType type : new CourierResourceType[]{CourierResourceType.FLUID, CourierResourceType.ENERGY}) {
            CourierRoute route = fixture.route().withResourceType(type);

            var result = CourierTransferEngine.transfer(helper.getLevel(), route, 16);

            helper.assertTrue(result.status() == TransferStatus.UNSUPPORTED_RESOURCE && result.amountMoved() == 0, "Expected unsupported resource rejection for " + type);
        }

        helper.succeed();
    }

    public static void schedulerRespectsInterval(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        TestUtilities.setChestItem(fixture.source(), Items.IRON_INGOT, 64);

        CourierRouteScheduler scheduler = new CourierRouteScheduler();
        scheduler.setInterval(20);
        scheduler.setTransferLimit(4);

        Map<UUID, CourierRoute> routes = Map.of(fixture.route().id(), fixture.route());

        scheduler.tick(helper.getLevel(), routes, 100);

        helper.assertTrue(count(fixture.destination()) == 4, "First scheduler execution did not transfer 4 items");

        scheduler.tick(helper.getLevel(), routes, 110);

        helper.assertTrue(count(fixture.destination()) == 4, "Scheduler executed before interval elapsed");

        scheduler.tick(helper.getLevel(), routes, 120);

        helper.assertTrue(count(fixture.destination()) == 8, "Scheduler did not execute at the next interval");

        helper.succeed();
    }
}
