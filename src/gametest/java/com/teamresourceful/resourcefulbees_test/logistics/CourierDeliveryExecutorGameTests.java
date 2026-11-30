package com.teamresourceful.resourcefulbees_test.logistics;

import com.teamresourceful.resourcefulbees.common.blockentities.ColonyControllerBlockEntity;
import com.teamresourceful.resourcefulbees.common.entities.entity.ResourcefulBee;
import com.teamresourceful.resourcefulbees.common.logistics.CourierResourceType;
import com.teamresourceful.resourcefulbees.common.logistics.CourierRoute;
import com.teamresourceful.resourcefulbees.common.logistics.CourierRouteExecutionMode;
import com.teamresourceful.resourcefulbees.common.logistics.TransferStatus;
import com.teamresourceful.resourcefulbees.common.logistics.courier.CourierAssignment;
import com.teamresourceful.resourcefulbees.common.logistics.courier.CourierDeliveryExecutor;
import com.teamresourceful.resourcefulbees.common.logistics.courier.CourierState;
import com.teamresourceful.resourcefulbees_test.util.CourierTestFixtures;
import com.teamresourceful.resourcefulbees_test.util.TestUtilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public final class CourierDeliveryExecutorGameTests {

    private static final BlockPos SOURCE = new BlockPos(1, 2, 1);
    private static final BlockPos DESTINATION = new BlockPos(3, 2, 1);
    private static final BlockPos FAR_AWAY = new BlockPos(10, 2, 10);

    private static final ItemResource IRON = ItemResource.of(Items.IRON_INGOT);


    private CourierDeliveryExecutorGameTests() {
    }

    private static ItemStacksResourceHandler cargo() {
        return new ItemStacksResourceHandler(1) {
            @Override
            protected int getCapacity(int index, @NonNull ItemResource resource) {
                return Math.min(16, super.getCapacity(index, resource));
            }
        };
    }

    private record Fixture(ChestBlockEntity source, ChestBlockEntity destination, CourierRoute route) {
    }

    private static CourierRoute route(GameTestHelper helper, BlockPos source, BlockPos destination) {
        return CourierTestFixtures.createRoute(helper, UUID.randomUUID(), source, destination, CourierResourceType.ITEM, CourierRouteExecutionMode.COURIER, 0);
    }

    private static Fixture setup(GameTestHelper helper) {
        ChestBlockEntity source = TestUtilities.createChest(helper, SOURCE);

        ChestBlockEntity destination = TestUtilities.createChest(helper, DESTINATION);

        return new Fixture(source, destination, route(helper, SOURCE, DESTINATION));
    }

    private static int count(ChestBlockEntity chest) {
        return TestUtilities.countAllItems(chest);
    }

    private static void fill(ItemStacksResourceHandler cargo, ItemResource resource, int amount) {
        try (Transaction tx = Transaction.openRoot()) {
            int inserted = cargo.insert(resource, amount, tx);

            if (inserted != amount) {
                throw new IllegalStateException("Could not initialize courier cargo: expected " + amount + ", inserted " + inserted);
            }

            tx.commit();
        }
    }

    private static void fill(ItemStacksResourceHandler cargo, int amount) {
        fill(cargo, IRON, amount);
    }


    public static void courierPickup(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        TestUtilities.setChestItem(fixture.source(), Items.IRON_INGOT, 32);

        ItemStacksResourceHandler cargo = cargo();

        var result = CourierDeliveryExecutor.pickup(helper.getLevel(), fixture.route(), cargo, 16);

        helper.assertTrue(result.amountMoved() == 16 && result.status() == TransferStatus.SUCCESS && count(fixture.source()) == 16 && cargo.getAmountAsInt(0) == 16, "Courier pickup failed");

        helper.succeed();
    }

    public static void courierDelivery(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        ItemStacksResourceHandler cargo = cargo();
        fill(cargo, 16);

        var result = CourierDeliveryExecutor.deliver(helper.getLevel(), fixture.route(), cargo, 16);

        helper.assertTrue(result.amountMoved() == 16 && result.status() == TransferStatus.SUCCESS && cargo.getAmountAsInt(0) == 0 && count(fixture.destination()) == 16, "Courier delivery failed");

        helper.succeed();
    }

    public static void courierRejectsOccupiedPickup(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        TestUtilities.setChestItem(fixture.source(), Items.IRON_INGOT, 32);

        ItemStacksResourceHandler cargo = cargo();
        fill(cargo, 8);

        var result = CourierDeliveryExecutor.pickup(helper.getLevel(), fixture.route(), cargo, 16);

        helper.assertTrue(result.amountMoved() == 0 && count(fixture.source()) == 32 && cargo.getAmountAsInt(0) == 8, "Occupied courier picked up more items");

        helper.succeed();
    }

    public static void courierUnavailableDestination(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        // Remove the destination inventory capability.
        helper.setBlock(DESTINATION, Blocks.STONE);

        ItemStacksResourceHandler cargo = cargo();
        fill(cargo, 12);

        var result = CourierDeliveryExecutor.deliver(helper.getLevel(), fixture.route(), cargo, 16);

        helper.assertTrue(result.status() == TransferStatus.DESTINATION_UNAVAILABLE && result.amountMoved() == 0 && cargo.getAmountAsInt(0) == 12 && IRON.equals(cargo.getResource(0)), "Courier lost cargo when destination was unavailable");

        helper.succeed();
    }


    public static void courierRejectsRemotePickup(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        ResourcefulBee bee = CourierTestFixtures.spawnCourier(helper, FAR_AWAY);

        TestUtilities.setChestItem(fixture.source(), Items.IRON_INGOT, 16);

        var result = CourierDeliveryExecutor.pickup(bee, fixture.route(), 16);

        helper.assertTrue(result.amountMoved() == 0 && count(fixture.source()) == 16 && bee.getCourierCargo().getAmountAsInt(0) == 0, "Courier picked up items remotely");

        helper.succeed();
    }

    public static void courierRejectsRemoteDelivery(GameTestHelper helper) {
        Fixture fixture = setup(helper);

        ResourcefulBee bee = CourierTestFixtures.spawnCourier(helper, FAR_AWAY);

        fill((ItemStacksResourceHandler) bee.getCourierCargo(), IRON, 16);

        var result = CourierDeliveryExecutor.deliver(bee, fixture.route(), 16);

        helper.assertTrue(result.amountMoved() == 0 && bee.getCourierCargo().getAmountAsInt(0) == 16 && count(fixture.destination()) == 0, "Courier delivered items remotely");

        helper.succeed();
    }


    public static void courierDeathDropsCargo(GameTestHelper helper) {
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        ItemResource diamonds = ItemResource.of(Items.DIAMOND);

        fill((ItemStacksResourceHandler) bee.getCourierCargo(), diamonds, 16);

        AABB dropArea = bee.getBoundingBox().inflate(3.0D);

        bee.hurtServer(helper.getLevel(), helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);

        helper.runAfterDelay(2, () -> {
            int dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, dropArea).stream().filter(item -> item.getItem().is(Items.DIAMOND)).mapToInt(item -> item.getItem().getCount()).sum();

            helper.assertTrue(dropped == 16, "Expected 16 diamonds dropped on death, found " + dropped);

            helper.assertTrue(bee.getCourierCargo().getAmountAsInt(0) == 0, "Courier cargo was not emptied after death");

            helper.succeed();
        });
    }


    public static void courierEntityPersistence(GameTestHelper helper) {

        ServerLevel level = helper.getLevel();

        BlockPos controllerPos = new BlockPos(1, 2, 1);
        BlockPos sourcePos = new BlockPos(2, 2, 1);
        BlockPos destinationPos = new BlockPos(3, 2, 1);

        ColonyControllerBlockEntity controller = TestUtilities.createController(helper, controllerPos);

        CourierRoute route = route(helper, sourcePos, destinationPos);

        CourierTestFixtures.addRoute(helper, controller, route);

        CourierAssignment assignment = new CourierAssignment(controller.getColonyId(), route.id());

        ResourcefulBee original = TestUtilities.createSpawnedTestBee(helper);

        // Keep the original registration assertion here for its
        // detailed failure diagnostics.
        helper.assertTrue(controller.registerCourier(original), "Registration failed: beePos=" + original.blockPosition() + ", controllerPos=" + controller.getBlockPos() + ", radius=" + controller.getOperatingRadius() + ", beeColony=" + original.getColonyId() + ", beeController=" + original.getColonyControllerPos() + ", alive=" + original.isAlive());

        CourierTestFixtures.assignCourier(helper, controller, controllerPos, original, route);

        ItemResource diamonds = ItemResource.of(Items.DIAMOND);
        fill((ItemStacksResourceHandler) original.getCourierCargo(), diamonds, 16);


        // 5. Serialize the original bee.
        // Use the same registry access as your existing
        // TagValueOutput/TagValueInput GameTests.
        RegistryAccess registryAccess = level.registryAccess();

        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registryAccess);

        original.addAdditionalSaveData(output);

        CompoundTag savedData = output.buildResult();

        // 6. Deserialize into a separate bee instance.
        ResourcefulBee restored = TestUtilities.createSpawnedTestBee(helper);

        TagValueInput input = (TagValueInput) TagValueInput.create(ProblemReporter.DISCARDING, registryAccess, savedData);

        restored.readAdditionalSaveData(input);

        // 7. Verify the assignment.
        CourierAssignment restoredAssignment = restored.getCourierDelivery().getAssignment();

        if (restoredAssignment == null) {
            helper.fail("Courier assignment was not restored");
            return;
        }

        if (!restoredAssignment.colonyId().equals(assignment.colonyId())) {
            helper.fail("Courier colony UUID changed after reload");
            return;
        }

        if (!restoredAssignment.routeId().equals(assignment.routeId())) {
            helper.fail("Courier route UUID changed after reload");
            return;
        }

        // 8. Verify cargo contents.
        var cargo = restored.getCourierCargo();

        if (cargo.getAmountAsInt(0) != 16) {
            helper.fail("Courier cargo amount was not restored");
            return;
        }

        if (!cargo.getResource(0).equals(diamonds)) {
            helper.fail("Courier cargo item was not restored");
            return;
        }

        // 9. Verify recovery state.
        if (restored.getCourierState() != CourierState.TRAVELING_TO_DESTINATION) {
            helper.fail("Courier did not resume delivery with cargo");
            return;
        }

        // 10. Verify the restored assignment resolves to
        // the correct controller and route.
        CourierRoute resolved = restored.getAssignedCourierRoute();

        if (resolved == null || !resolved.id().equals(route.id())) {
            helper.fail("Restored courier assignment could not resolve its route");
            return;
        }

        helper.succeed();
    }

}
