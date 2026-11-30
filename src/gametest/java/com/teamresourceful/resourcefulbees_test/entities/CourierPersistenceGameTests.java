package com.teamresourceful.resourcefulbees_test.entities;

import com.teamresourceful.resourcefulbees.common.blockentities.ColonyControllerBlockEntity;
import com.teamresourceful.resourcefulbees.common.entities.entity.ResourcefulBee;
import com.teamresourceful.resourcefulbees.common.logistics.*;
import com.teamresourceful.resourcefulbees.common.logistics.courier.CourierAssignment;
import com.teamresourceful.resourcefulbees.common.logistics.courier.CourierState;
import com.teamresourceful.resourcefulbees_test.util.CourierTestFixtures;
import com.teamresourceful.resourcefulbees_test.util.TestUtilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

import java.util.UUID;

public class CourierPersistenceGameTests {

    private static final BlockPos CONTROLLER_POS = new BlockPos(2, 2, 2);
    private static final BlockPos SOURCE_POS = new BlockPos(4, 2, 2);
    private static final BlockPos DESTINATION_POS = new BlockPos(12, 2, 2);
    private static final BlockPos BEE_START_POS = new BlockPos(8, 3, 6);

    public static void courierSerializationRoundTrip(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);

        ColonyControllerBlockEntity controller = fixture.controller();
        ChestBlockEntity source = fixture.source();
        ChestBlockEntity destination = fixture.destination();

        TestUtilities.setChestItem(source, Items.IRON_INGOT, 16);
        destination.clearContent();

        CourierRoute route = createRoute(helper, SOURCE_POS, DESTINATION_POS);

        helper.assertTrue(controller.addRoute(route), "Could not register courier route");

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        positionCourier(bee, helper.absolutePos(BEE_START_POS), 0.5D, 0.5D);

        CourierTestFixtures.registerCourier(helper, controller, bee);
        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER_POS, bee, route);

        final int[] ticks = {0};
        final int[] observationTicks = {0};

        final boolean[] restored = {false};
        final boolean[] finished = {false};
        final ResourcefulBee[] activeBee = {bee};

        helper.onEachTick(() -> {
            if (finished[0]) return;

            ticks[0]++;

            ResourcefulBee currentBee = activeBee[0];

            if (!currentBee.isAlive()) {
                finished[0] = true;
                helper.fail("Courier bee is not alive");
                return;
            }

            int sourceCount = countIron(source);
            int destinationCount = countIron(destination);
            int cargoCount = TestUtilities.countIronCargo(currentBee);

            if (sourceCount + cargoCount + destinationCount != 16) {
                finished[0] = true;
                helper.fail("Item conservation failed: source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount);
                return;
            }

            // Phase 1: Wait for a real pickup before serialization.
            if (!restored[0]) {
                if (sourceCount == 0 && cargoCount == 16 && destinationCount == 0) {

                    helper.assertTrue(!controller.removeRoute(route.id()), "Controller allowed removing an active route");

                    // Release the assignment before deleting the route.
                    currentBee.clearCourierAssignment();

                    helper.assertTrue(!currentBee.getCourierDelivery().isAssigned(), "Courier assignment was not cleared");
                    helper.assertTrue(TestUtilities.countIronCargo(currentBee) == 16, "Clearing assignment modified cargo");
                    helper.assertTrue(controller.removeRoute(route.id()), "Could not remove route after releasing assignment");
                    helper.assertTrue(!controller.getRoutes().containsKey(route.id()), "Removed route is still registered");

                    UUID originalId = currentBee.getUUID();

                    ResourcefulBee restoredBee = saveAndRestoreCourier(helper, currentBee);

                    if (restoredBee == null) {
                        finished[0] = true;
                        return;
                    }

                    helper.assertTrue(restoredBee != currentBee, "Entity was not reconstructed");
                    helper.assertTrue(originalId.equals(restoredBee.getUUID()), "Courier UUID changed during serialization");
                    helper.assertTrue(TestUtilities.countIronCargo(restoredBee) == 16, "Restored courier lost cargo");
                    helper.assertTrue(!restoredBee.getCourierDelivery().isAssigned(), "Restored courier unexpectedly has an assignment");
                    helper.assertTrue(restoredBee.getAssignedCourierRoute() == null, "Restored courier unexpectedly resolved a route");
                    helper.assertTrue(restoredBee.belongsToColony(controller.getColonyId()) && controller.isCourierRegistered(restoredBee.getUUID()), "Restored courier lost colony membership");

                    activeBee[0] = restoredBee;
                    restored[0] = true;
                    return;
                }

                if (ticks[0] >= 600) {
                    finished[0] = true;
                    helper.fail("Courier pickup timed out: source=" + sourceCount + ", cargo=" + cargoCount + ", state=" + currentBee.getCourierState());
                }

                return;
            }

            // Phase 2: Verify that stranded cargo remains intact.
            observationTicks[0]++;

            helper.assertTrue(!currentBee.getCourierDelivery().isAssigned(), "Stranded courier unexpectedly acquired an assignment");
            helper.assertTrue(currentBee.getAssignedCourierRoute() == null, "Stranded courier unexpectedly resolved a route");
            helper.assertTrue(sourceCount == 0 && cargoCount == 16 && destinationCount == 0, "Stranded cargo changed after restoration: source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount);
            helper.assertTrue(currentBee.belongsToColony(controller.getColonyId()) && controller.isCourierRegistered(currentBee.getUUID()), "Restored courier lost colony membership");

            if (observationTicks[0] >= 200) {
                finished[0] = true;
                helper.succeed();
                return;
            }

            if (ticks[0] >= 1200) {
                finished[0] = true;
                helper.fail("Cargo persistence timed out: state=" + currentBee.getCourierState() + ", cargo=" + cargoCount);
            }
        });
    }

    public static void courierActiveDeliveryReload(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);
        ColonyControllerBlockEntity controller = fixture.controller();
        ChestBlockEntity source = fixture.source();
        ChestBlockEntity destination = fixture.destination();

        source.clearContent();
        destination.clearContent();

        source.setItem(0, new ItemStack(Items.IRON_INGOT, 16));

        CourierRoute route = createRoute(helper, SOURCE_POS, DESTINATION_POS);

        if (!controller.addRoute(route)) {
            helper.fail("Could not register courier route");
            return;
        }

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        BlockPos start = helper.absolutePos(BEE_START_POS);

        positionCourier(bee, start, 0.5D, 0.5D);

        CourierTestFixtures.registerCourier(helper, controller, bee);
        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER_POS, bee, route);


        final int[] ticks = {0};
        final int[] deliveryTicks = {0};

        final boolean[] restored = {false};
        final ResourcefulBee[] activeBee = {bee};

        helper.onEachTick(() -> {
            ticks[0]++;

            ResourcefulBee currentBee = activeBee[0];

            if (!currentBee.isAlive()) {
                helper.fail("Courier bee is not alive");
                return;
            }

            int sourceCount = countIron(source);
            int destinationCount = countIron(destination);
            int cargoCount = TestUtilities.countIronCargo(currentBee);

            // Conservation must hold throughout the test.
            if (sourceCount + cargoCount + destinationCount != 16) {
                helper.fail("Item conservation failed: " + "source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount);
                return;
            }

            // Phase 1: Wait for pickup, then save and reload.
            if (!restored[0]) {
                if (sourceCount == 0 && cargoCount == 16 && destinationCount == 0) {

                    if (currentBee.getCourierState() != CourierState.TRAVELING_TO_DESTINATION) {
                        helper.fail("Unexpected state before reload: " + currentBee.getCourierState());
                        return;
                    }

                    ResourcefulBee restoredBee = saveAndRestoreCourier(helper, currentBee);

                    if (restoredBee == null) {
                        return;
                    }

                    if (restoredBee == currentBee) {
                        helper.fail("Bee was not reconstructed");
                        return;
                    }

                    if (TestUtilities.countIronCargo(restoredBee) != 16) {
                        helper.fail("Cargo not restored: " + TestUtilities.countIronCargo(restoredBee));
                        return;
                    }

                    if (!restoredBee.getCourierDelivery().isAssigned()) {
                        helper.fail("Courier assignment was not restored");
                        return;
                    }

                    if (restoredBee.getAssignedCourierRoute() == null) {
                        helper.fail("Active courier route was not restored");
                        return;
                    }

                    if (!restoredBee.getAssignedCourierRoute().id().equals(route.id())) {
                        helper.fail("Restored bee resolved wrong route");
                        return;
                    }

                    if (restoredBee.getCourierState() != CourierState.TRAVELING_TO_DESTINATION) {
                        helper.fail("Incorrect state after reload: " + restoredBee.getCourierState());
                        return;
                    }

                    activeBee[0] = restoredBee;
                    restored[0] = true;
                    return;
                }

                if (ticks[0] >= 600) {
                    helper.fail("Pickup timed out: " + "source=" + sourceCount + ", cargo=" + cargoCount + ", state=" + currentBee.getCourierState());
                }

                return;
            }

            // Phase 2: Wait for the restored bee to deliver.
            deliveryTicks[0]++;

            if (sourceCount == 0 && cargoCount == 0 && destinationCount == 16) {

                helper.succeed();
                return;
            }

            if (deliveryTicks[0] >= 600) {
                helper.fail("Restored courier failed to deliver: " + "source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount + ", state=" + currentBee.getCourierState());
            }
        });

    }

    public static void courierMembershipSurvivesReload(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);
        ColonyControllerBlockEntity controller = fixture.controller();
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        UUID colonyId = controller.getColonyId();
        BlockPos controllerPos = helper.absolutePos(CONTROLLER_POS);

        helper.assertTrue(bee.joinColony(colonyId, controllerPos), "Colony registration failed");

        helper.assertTrue(!bee.getCourierDelivery().isAssigned(), "Membership-only test should not have an assignment");

        ResourcefulBee restored = saveAndRestoreCourier(helper, bee);

        if (restored == null) {
            return; // Existing helper reports the failure.
        }

        helper.assertTrue(restored != bee, "Bee was not reconstructed");

        helper.assertTrue(restored.isColonyMember() && restored.belongsToColony(colonyId) && controllerPos.equals(restored.getColonyControllerPos()), "Colony membership did not survive serialization");

        helper.assertTrue(!restored.getCourierDelivery().isAssigned(), "Reload unexpectedly created a route assignment");

        helper.succeed();
    }

    public static void courierReloadStrandedCargoRemainsIdle(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);
        ColonyControllerBlockEntity controller = fixture.controller();

        fixture.source().clearContent();
        fixture.destination().clearContent();

        ResourcefulBee original = createLoadedPersistenceCourier(helper, controller);

        UUID originalId = original.getUUID();

        ResourcefulBee restored = saveAndRestoreCourier(helper, original);
        if (restored == null) return;

        helper.assertTrue(originalId.equals(restored.getUUID()), "Courier UUID changed after reload");

        assertStrandedCourier(helper, controller, restored);

        final int[] ticks = {0};

        helper.onEachTick(() -> {
            ticks[0]++;

            assertStrandedCourier(helper, controller, restored);

            helper.assertTrue(countIron(fixture.destination()) == 0, "Stranded cargo unexpectedly reached destination");

            if (ticks[0] >= 200) {
                helper.succeed();
            }
        });
    }

    public static void courierReloadInvalidRouteReconciles(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);
        ColonyControllerBlockEntity controller = fixture.controller();

        fixture.source().clearContent();
        fixture.destination().clearContent();

        CourierRoute route = createRoute(helper, SOURCE_POS, DESTINATION_POS);

        helper.assertTrue(controller.addRoute(route), "Could not register initial route");

        ResourcefulBee original = createLoadedPersistenceCourier(helper, controller);

        // Keep the courier stationary during the persistence checks.
        original.setNoAi(true);

        helper.assertTrue(original.assignCourierRoute(new CourierAssignment(controller.getColonyId(), route.id()), helper.absolutePos(CONTROLLER_POS)), "Could not assign initial route");

        CourierAssignment expectedAssignment = original.getCourierDelivery().getAssignment();

        helper.assertTrue(expectedAssignment != null, "Original courier has no assignment");

        ResourcefulBee restored = saveAndRestoreCourier(helper, original);

        if (restored == null) return;

        restored.setNoAi(true);

        helper.assertTrue(expectedAssignment.equals(restored.getCourierDelivery().getAssignment()), "Courier assignment was not persisted");
        helper.assertTrue(TestUtilities.countIronCargo(restored) == 8, "Courier cargo was not persisted");
        helper.assertTrue(!controller.removeRoute(route.id()), "Controller allowed deleting restored courier's active route");
        helper.assertTrue(controller.getRoutes().containsKey(route.id()), "Rejected removal deleted persisted route");
        helper.assertTrue(!restored.hasInvalidCourierAssignment(), "Restored courier incorrectly classified assignment as invalid");
        restored.reconcileCourierAssignment();
        helper.assertTrue(expectedAssignment.equals(restored.getCourierDelivery().getAssignment()), "Reconciliation changed restored assignment");
        helper.assertTrue(restored.getAssignedCourierRoute() != null && restored.getAssignedCourierRoute().id().equals(route.id()), "Restored courier cannot resolve its route");
        helper.assertTrue(TestUtilities.countIronCargo(restored) == 8, "Reconciliation modified restored cargo");
        helper.assertTrue(restored.belongsToColony(controller.getColonyId()) && controller.isCourierRegistered(restored.getUUID()), "Restored courier lost colony membership");

        helper.runAfterDelay(100, () -> {
            helper.assertTrue(!restored.hasInvalidCourierAssignment(), "Restored assignment became invalid after ticking");
            helper.assertTrue(expectedAssignment.equals(restored.getCourierDelivery().getAssignment()), "Restored assignment changed after ticking");
            helper.assertTrue(TestUtilities.countIronCargo(restored) == 8, "Restored cargo changed while AI was disabled");
            helper.assertTrue(controller.getRoutes().containsKey(route.id()), "Restored route disappeared");

            helper.succeed();
        });
    }

    public static void courierReloadAutoRecoversCargo(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);
        ColonyControllerBlockEntity controller = fixture.controller();

        fixture.source().clearContent();
        fixture.destination().clearContent();

        ResourcefulBee original = createLoadedPersistenceCourier(helper, controller);

        ResourcefulBee restored = saveAndRestoreCourier(helper, original);
        if (restored == null) return;

        assertStrandedCourier(helper, controller, restored);

        CourierFilter ironFilter = new CourierFilter(CourierFilterMode.WHITELIST, java.util.List.of(new CourierFilterEntry(net.minecraft.resources.Identifier.parse("minecraft:iron_ingot"))));

        CourierRoute recoveryRoute = new CourierRoute(UUID.randomUUID(), CourierResourceType.ITEM, new CourierEndpoint(helper.absolutePos(SOURCE_POS), Direction.UP), new CourierEndpoint(helper.absolutePos(DESTINATION_POS), Direction.UP), true, 10, CourierRouteExecutionMode.COURIER, ironFilter);

        final int[] ticks = {0};
        final boolean[] routeAdded = {false};
        final boolean[] observedAssignment = {false};
        final boolean[] observedDeliveryTravel = {false};

        helper.onEachTick(() -> {
            ticks[0]++;

            if (!restored.isAlive()) {
                helper.fail("Restored courier died");
                return;
            }

            int sourceCount = countIron(fixture.source());
            int cargoCount = TestUtilities.countIronCargo(restored);
            int destinationCount = countIron(fixture.destination());

            if (sourceCount + cargoCount + destinationCount != 8) {
                helper.fail("Cargo conservation failed: source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount);
                return;
            }

            // Verify that the restored bee remains stranded before
            // the compatible route becomes available.
            if (!routeAdded[0]) {
                assertStrandedCourier(helper, controller, restored);

                if (ticks[0] >= 100) {
                    helper.assertTrue(controller.addRoute(recoveryRoute), "Could not add compatible recovery route");
                    routeAdded[0] = true;
                }
                return;
            }

            CourierRoute assigned = restored.getAssignedCourierRoute();

            if (assigned != null) {
                helper.assertTrue(assigned.id().equals(recoveryRoute.id()), "Courier selected an unexpected recovery route");

                observedAssignment[0] = true;
            }

            if (restored.getCourierState() == CourierState.TRAVELING_TO_DESTINATION) {
                observedDeliveryTravel[0] = true;
            }

            if (destinationCount == 8 && cargoCount == 0) {
                helper.assertTrue(observedAssignment[0], "Delivery occurred without automatic assignment");

                helper.assertTrue(observedDeliveryTravel[0], "Delivery occurred without destination travel");

                helper.succeed();
                return;
            }

            if (ticks[0] >= 1200) {
                helper.fail("Automatic cargo recovery timed out: state=" + restored.getCourierState() + ", assigned=" + observedAssignment[0] + ", cargo=" + cargoCount + ", destination=" + destinationCount + ", beePos=" + restored.blockPosition());
            }
        });
    }

    public static void courierReloadControllerMembershipConsistent(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);
        ColonyControllerBlockEntity originalController = fixture.controller();

        ResourcefulBee originalBee = createLoadedPersistenceCourier(helper, originalController);

        UUID colonyId = originalController.getColonyId();
        UUID beeId = originalBee.getUUID();
        BlockPos controllerPos = helper.absolutePos(CONTROLLER_POS);

        // Serialize the controller independently of the bee.
        ServerLevel level = helper.getLevel();

        CompoundTag controllerData = originalController.saveWithFullMetadata(level.registryAccess());

        BlockEntity loadedEntity = BlockEntity.loadStatic(originalController.getBlockPos(), originalController.getBlockState(), controllerData, level.registryAccess());

        if (!(loadedEntity instanceof ColonyControllerBlockEntity restoredController)) {
            helper.fail("Controller could not be deserialized");
            return;
        }

        helper.assertTrue(restoredController != originalController, "Controller was not reconstructed");

        helper.assertTrue(colonyId.equals(restoredController.getColonyId()), "Restored controller has a different colony UUID");

        helper.assertTrue(restoredController.isCourierRegistered(beeId) && restoredController.getRegisteredCouriers().size() == 1, "Restored controller lost or duplicated courier registration");

        // Reconstruct the bee using the existing entity load helper.
        ResourcefulBee restoredBee = saveAndRestoreCourier(helper, originalBee);

        if (restoredBee == null) return;

        helper.assertTrue(beeId.equals(restoredBee.getUUID()), "Restored bee UUID does not match controller registry");

        helper.assertTrue(restoredBee.belongsToColony(restoredController.getColonyId()), "Restored bee and controller have different colony UUIDs");

        helper.assertTrue(controllerPos.equals(restoredBee.getColonyControllerPos()), "Restored bee has incorrect controller position");

        helper.assertTrue(restoredController.isCourierRegistered(restoredBee.getUUID()), "Restored controller does not recognize restored bee");

        helper.assertTrue(TestUtilities.countIronCargo(restoredBee) == 8, "Restored bee lost cargo");

        // Verify the live controller still recognizes the reloaded bee.
        // The reconstructed controller above validates its saved data;
        // it has not replaced the live world block entity.
        helper.assertTrue(originalController.isCourierRegistered(restoredBee.getUUID()), "Live controller does not recognize reloaded bee");

        helper.succeed();
    }

    private record CourierFixture(ColonyControllerBlockEntity controller, ChestBlockEntity source,
                                  ChestBlockEntity destination) {
    }

    private static CourierFixture createFixture(GameTestHelper helper) {
        return new CourierFixture(TestUtilities.createController(helper, CONTROLLER_POS), TestUtilities.createChest(helper, SOURCE_POS), TestUtilities.createChest(helper, DESTINATION_POS));
    }

    private static CourierRoute createRoute(GameTestHelper helper, BlockPos sourcePos, BlockPos destinationPos) {
        return CourierTestFixtures.createRoute(helper, UUID.randomUUID(), sourcePos, destinationPos, CourierResourceType.ITEM, CourierRouteExecutionMode.COURIER, 0);
    }

    private static void positionCourier(ResourcefulBee bee, BlockPos start, double x, double z) {
        bee.setPos(start.getX() + x, start.getY() + 0.5D, start.getZ() + z);
        bee.setNoAi(false);
    }

    private static int countIron(ChestBlockEntity chest) {
        return TestUtilities.countItems(chest, Items.IRON_INGOT);
    }

    private static ResourcefulBee saveAndRestoreCourier(GameTestHelper helper, ResourcefulBee original) {
        ServerLevel level = helper.getLevel();

        CompoundTag savedData;

        // Serialize the complete entity.
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(original.problemPath(), org.slf4j.LoggerFactory.getLogger("CourierCargoPersistenceTest"))) {

            TagValueOutput output = TagValueOutput.createWithContext(reporter, level.registryAccess());

            if (!original.save(output)) {
                helper.fail("Failed to serialize courier bee");
                return null;
            }

            savedData = output.buildResult();
        }

        // Remove the original entity before reconstructing it.
        // This avoids duplicate bees and duplicate inventories.
        original.discard();

        // Deserialize into a new entity instance.
        try (ProblemReporter.ScopedCollector reporter = new ProblemReporter.ScopedCollector(org.slf4j.LoggerFactory.getLogger("CourierCargoPersistenceTest"))) {

            TagValueInput input = (TagValueInput) TagValueInput.create(reporter, level.registryAccess(), savedData);

            Entity restoredEntity = EntityType.create(input, level, new net.minecraft.world.entity.EntitySpawnRequest(EntitySpawnReason.LOAD, false)).orElse(null);

            if (!(restoredEntity instanceof ResourcefulBee restoredBee)) {
                helper.fail("Restored entity is not a ResourcefulBee");
                return null;
            }

            if (!level.addFreshEntity(restoredBee)) {
                helper.fail("Failed to add restored courier to level");
                return null;
            }

            return restoredBee;
        }
    }

    private static ResourcefulBee createLoadedPersistenceCourier(GameTestHelper helper, ColonyControllerBlockEntity controller) {
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        positionCourier(bee, helper.absolutePos(BEE_START_POS), 0.5D, 0.5D);

        CourierTestFixtures.registerCourier(helper, controller, bee);

        ItemResource iron = ItemResource.of(new ItemStack(Items.IRON_INGOT));

        ((ItemStacksResourceHandler) bee.getCourierCargo()).set(0, iron, 8);

        helper.assertTrue(TestUtilities.countIronCargo(bee) == 8, "Could not initialize persistence test cargo");

        return bee;
    }

    private static void assertStrandedCourier(GameTestHelper helper, ColonyControllerBlockEntity controller, ResourcefulBee bee) {
        helper.assertTrue(bee.isAlive(), "Restored courier is not alive");

        helper.assertTrue(!bee.getCourierDelivery().isAssigned() && bee.getCourierState() == CourierState.IDLE, "Stranded courier acquired an assignment or left IDLE");

        helper.assertTrue(TestUtilities.countIronCargo(bee) == 8, "Stranded courier lost its eight iron ingots");

        helper.assertTrue(bee.belongsToColony(controller.getColonyId()) && helper.absolutePos(CONTROLLER_POS).equals(bee.getColonyControllerPos()) && controller.isCourierRegistered(bee.getUUID()), "Restored courier membership or registration is inconsistent");
    }
}
