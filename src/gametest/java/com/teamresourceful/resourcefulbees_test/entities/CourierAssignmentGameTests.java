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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.UUID;

public class CourierAssignmentGameTests {

    private static final BlockPos CONTROLLER_POS = new BlockPos(2, 2, 2);
    private static final BlockPos SOURCE_POS = new BlockPos(4, 2, 2);
    private static final BlockPos DESTINATION_POS = new BlockPos(12, 2, 2);
    private static final BlockPos BEE_START_POS = new BlockPos(8, 3, 6);

    public static void courierReassignmentWithCargo(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);

        ColonyControllerBlockEntity controller = fixture.controller();
        ChestBlockEntity source = fixture.source();
        ChestBlockEntity destinationA = fixture.destination();

        BlockPos destinationBPos = new BlockPos(12, 2, 5);
        ChestBlockEntity destinationB = TestUtilities.createChest(helper, destinationBPos);

        TestUtilities.setChestItem(source, Items.IRON_INGOT, 16);
        destinationA.clearContent();

        CourierRoute routeA = createRoute(helper, SOURCE_POS, DESTINATION_POS);

        // The replacement route explicitly accepts the retained iron cargo.
        CourierFilter ironFilter = new CourierFilter(CourierFilterMode.WHITELIST, java.util.List.of(new CourierFilterEntry(net.minecraft.resources.Identifier.parse("minecraft:iron_ingot"))));

        CourierRoute routeB = CourierTestFixtures.createRoute(helper, UUID.randomUUID(), SOURCE_POS, destinationBPos, CourierResourceType.ITEM, CourierRouteExecutionMode.COURIER, 0).withItemFilter(ironFilter);

        helper.assertTrue(controller.addRoute(routeA), "Could not register route A");

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        positionCourier(bee, helper.absolutePos(BEE_START_POS), 0.5D, 0.5D);


        CourierTestFixtures.registerCourier(helper, controller, bee);
        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER_POS, bee, routeA);

        final int[] ticks = {0};
        final int[] reassignmentTick = {-1};
        final boolean[] reassigned = {false};
        final boolean[] finished = {false};

        helper.onEachTick(() -> {
            if (finished[0]) return;

            ticks[0]++;

            if (!bee.isAlive()) {
                finished[0] = true;
                helper.fail("Courier died during reassignment");
                return;
            }

            int sourceCount = countIron(source);
            int cargoCount = bee.getCourierCargo().getAmountAsInt(0);
            int destinationACount = countIron(destinationA);
            int destinationBCount = countIron(destinationB);

            CourierState state = bee.getCourierState();

            // Phase 1: Observe a real pickup from route A.
            if (!reassigned[0]) {
                helper.assertTrue(sourceCount + cargoCount + destinationACount + destinationBCount == 16, "Conservation failed before reassignment");

                if (sourceCount == 0 && cargoCount == 16 && destinationACount == 0 && destinationBCount == 0) {

                    // An assigned route cannot be deleted.
                    helper.assertTrue(!controller.removeRoute(routeA.id()), "Controller allowed removal of assigned route A");

                    // Explicitly release the assignment first.
                    bee.clearCourierAssignment();

                    helper.assertTrue(!bee.getCourierDelivery().isAssigned(), "Courier assignment was not cleared");
                    helper.assertTrue(bee.getCourierCargo().getAmountAsInt(0) == 16, "Cargo lost while clearing assignment");
                    helper.assertTrue(controller.removeRoute(routeA.id()), "Could not remove route A after releasing assignment");
                    helper.assertTrue(controller.addRoute(routeB), "Could not register route B");

                    // Add new source items. They must not be collected
                    // before the retained cargo reaches destination B.
                    TestUtilities.setChestItem(source, Items.IRON_INGOT, 16);

                    helper.assertTrue(bee.assignCourierRoute(new CourierAssignment(controller.getColonyId(), routeB.id()), helper.absolutePos(CONTROLLER_POS)), "Could not assign route B");
                    helper.assertTrue(bee.getCourierCargo().getAmountAsInt(0) == 16, "Cargo lost during reassignment");
                    helper.assertTrue(bee.getCourierState() == CourierState.TRAVELING_TO_DESTINATION, "Retained cargo did not resume destination travel");

                    reassigned[0] = true;
                    reassignmentTick[0] = ticks[0];
                    return;
                }

                if (ticks[0] >= 600) {
                    finished[0] = true;
                    helper.fail("Initial pickup timed out: state=" + state + ", source=" + sourceCount + ", cargo=" + cargoCount);
                }

                return;
            }

            // Phase 2: Verify the replacement route and conservation.
            helper.assertTrue(!controller.getRoutes().containsKey(routeA.id()), "Removed route A reappeared");

            helper.assertTrue(controller.getRoutes().containsKey(routeB.id()), "Replacement route B disappeared");

            CourierRoute assignedRoute = bee.getAssignedCourierRoute();

            // The courier must stay on route B while carrying cargo.
            if (cargoCount > 0) {
                helper.assertTrue(assignedRoute != null && assignedRoute.id().equals(routeB.id()), "Courier lost route B while carrying cargo");
            }

            helper.assertTrue(sourceCount + cargoCount + destinationACount + destinationBCount == 32, "Conservation failed after reassignment: source=" + sourceCount + ", cargo=" + cargoCount + ", destinationA=" + destinationACount + ", destinationB=" + destinationBCount);

            helper.assertTrue(destinationACount == 0, "Retained cargo reached old destination A");

            // Until retained cargo is delivered, new source items
            // must remain untouched.
            if (destinationBCount < 16) {
                helper.assertTrue(sourceCount == 16, "Courier collected new items before retained delivery");
            }

            if (destinationBCount == 16 && cargoCount == 0 && sourceCount == 16) {

                helper.assertTrue(bee.belongsToColony(controller.getColonyId()) && controller.isCourierRegistered(bee.getUUID()), "Courier lost colony membership");

                finished[0] = true;
                helper.succeed();
                return;
            }

            if (ticks[0] - reassignmentTick[0] >= 1000) {
                finished[0] = true;
                helper.fail("Reassignment timed out: state=" + state + ", source=" + sourceCount + ", cargo=" + cargoCount + ", destinationA=" + destinationACount + ", destinationB=" + destinationBCount + ", beePos=" + bee.blockPosition());
            }
        });
    }

    public static void courierMembershipIndependentOfAssignment(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);
        ColonyControllerBlockEntity controller = fixture.controller();
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        BlockPos controllerPos = helper.absolutePos(CONTROLLER_POS);

        helper.assertTrue(!bee.getCourierDelivery().isAssigned(), "New colony member should not have a route assignment");

        CourierRoute route = createRoute(helper, SOURCE_POS, DESTINATION_POS);

        helper.assertTrue(controller.addRoute(route), "Could not register courier route");

        CourierAssignment assignment = new CourierAssignment(controller.getColonyId(), route.id());

        helper.assertTrue(controller.registerCourier(bee), "Registration failed: beePos=" + bee.blockPosition() + ", controllerPos=" + controller.getBlockPos() + ", radius=" + controller.getOperatingRadius() + ", beeColony=" + bee.getColonyId() + ", beeController=" + bee.getColonyControllerPos() + ", alive=" + bee.isAlive());

        helper.assertTrue(bee.assignCourierRoute(assignment, controllerPos), "Could not assign registered courier");

        bee.clearCourierAssignment();

        helper.assertTrue(!bee.getCourierDelivery().isAssigned(), "Route assignment was not cleared");

        helper.assertTrue(bee.belongsToColony(controller.getColonyId()) && controllerPos.equals(bee.getColonyControllerPos()), "Clearing assignment removed colony membership");

        helper.succeed();
    }

    public static void controllerAutomaticallyAssignsIdleCourier(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);
        ColonyControllerBlockEntity controller = fixture.controller();

        // Ensure the route has actual transferable work.
        fixture.source().clearContent();
        fixture.destination().clearContent();

        fixture.source().setItem(0, new ItemStack(Items.IRON_INGOT, 16));
        fixture.source().setChanged();
        fixture.destination().setChanged();

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        // Prevent movement so the assignment remains observable.
        bee.setNoAi(true);

        CourierRoute route = new CourierRoute(UUID.randomUUID(), CourierResourceType.ITEM, new CourierEndpoint(helper.absolutePos(SOURCE_POS), Direction.UP), new CourierEndpoint(helper.absolutePos(DESTINATION_POS), Direction.UP), true, 10, CourierRouteExecutionMode.COURIER, CourierFilter.NONE);

        helper.assertTrue(controller.addRoute(route), "Failed to add Courier route");

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(controller.isCourierRegistered(bee.getUUID()), "Bee was not automatically recruited");

            helper.assertTrue(bee.getCourierDelivery().isAssigned(), "Registered Courier did not receive an assignment");

            helper.assertTrue(route.id().equals(bee.getCourierDelivery().getAssignment().routeId()), "Courier received incorrect route");

            helper.succeed();
        });
    }

    public static void courierReassignmentAfterExtendedIdle(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);

        ColonyControllerBlockEntity controller = fixture.controller();
        ChestBlockEntity source = fixture.source();
        ChestBlockEntity destinationA = fixture.destination();

        BlockPos destinationBPos = new BlockPos(12, 2, 5);
        ChestBlockEntity destinationB = TestUtilities.createChest(helper, destinationBPos);

        TestUtilities.setChestItem(source, Items.IRON_INGOT, 16);
        destinationA.clearContent();

        CourierRoute routeA = createRoute(helper, SOURCE_POS, DESTINATION_POS);

        // Match the cargo-compatible replacement route used in
        // courierReassignmentWithCargo.
        CourierFilter ironFilter = new CourierFilter(CourierFilterMode.WHITELIST, java.util.List.of(new CourierFilterEntry(net.minecraft.resources.Identifier.parse("minecraft:iron_ingot"))));

        CourierRoute routeB = CourierTestFixtures.createRoute(helper, UUID.randomUUID(), SOURCE_POS, destinationBPos, CourierResourceType.ITEM, CourierRouteExecutionMode.COURIER, 0).withItemFilter(ironFilter);

        helper.assertTrue(controller.addRoute(routeA), "Could not register route A");

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        positionCourier(bee, helper.absolutePos(BEE_START_POS), 0.5D, 0.5D);

        CourierTestFixtures.registerCourier(helper, controller, bee);
        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER_POS, bee, routeA);

        final int expectedTotal = 16;
        final int idleDuration = 200;
        final int timeoutTicks = 1400;

        // 0 = waiting for pickup
        // 1 = unassigned, retaining cargo
        // 2 = delivering retained cargo to destination B
        final int[] phase = {0};
        final int[] ticks = {0};
        final int[] idleStartTick = {-1};
        final boolean[] completed = {false};

        helper.onEachTick(() -> {
            if (completed[0]) return;

            ticks[0]++;

            if (!bee.isAlive()) {
                completed[0] = true;
                helper.fail("Courier died during extended idle test");
                return;
            }

            int sourceCount = countIron(source);
            int cargoCount = TestUtilities.countIronCargo(bee);
            int destinationACount = countIron(destinationA);
            int destinationBCount = countIron(destinationB);

            int total = sourceCount + cargoCount + destinationACount + destinationBCount;

            if (total != expectedTotal) {
                completed[0] = true;
                helper.fail("Item conservation failed: phase=" + phase[0] + ", source=" + sourceCount + ", cargo=" + cargoCount + ", destinationA=" + destinationACount + ", destinationB=" + destinationBCount + ", total=" + total);
                return;
            }

            if (phase[0] == 0) {
                // Wait until the courier physically collects all cargo.
                if (sourceCount == 0 && cargoCount == expectedTotal && destinationACount == 0 && destinationBCount == 0) {

                    helper.assertTrue(!controller.removeRoute(routeA.id()), "Controller allowed removal of assigned route A");
                    bee.clearCourierAssignment();
                    helper.assertTrue(!bee.getCourierDelivery().isAssigned(), "Courier assignment was not cleared");
                    helper.assertTrue(bee.getCourierState() == CourierState.IDLE, "Courier did not return to IDLE");
                    helper.assertTrue(TestUtilities.countIronCargo(bee) == expectedTotal, "Clearing assignment lost cargo");
                    helper.assertTrue(controller.removeRoute(routeA.id()), "Could not remove unassigned route A");
                    helper.assertTrue(!controller.getRoutes().containsKey(routeA.id()), "Route A remains after removal");

                    idleStartTick[0] = ticks[0];
                    phase[0] = 1;
                    return;
                }

            } else if (phase[0] == 1) {
                // Observe stranded cargo for 200 ticks.
                helper.assertTrue(!bee.getCourierDelivery().isAssigned(), "Courier unexpectedly acquired an assignment");
                helper.assertTrue(bee.getCourierState() == CourierState.IDLE, "Courier left IDLE while unassigned");
                helper.assertTrue(bee.getAssignedCourierRoute() == null, "Courier unexpectedly resolved a route");
                helper.assertTrue(sourceCount == 0 && cargoCount == expectedTotal && destinationACount == 0 && destinationBCount == 0, "Cargo changed during idle observation");

                if (ticks[0] - idleStartTick[0] >= idleDuration) {
                    helper.assertTrue(controller.addRoute(routeB), "Could not register replacement route B");
                    helper.assertTrue(bee.assignCourierRoute(new CourierAssignment(controller.getColonyId(), routeB.id()), helper.absolutePos(CONTROLLER_POS)), "Could not assign route B");
                    helper.assertTrue(bee.getCourierState() == CourierState.TRAVELING_TO_DESTINATION, "Courier did not resume destination travel");
                    helper.assertTrue(TestUtilities.countIronCargo(bee) == expectedTotal, "Cargo lost during reassignment");

                    phase[0] = 2;
                    return;
                }

            } else {
                // Retained cargo must reach destination B, never A.
                helper.assertTrue(!controller.getRoutes().containsKey(routeA.id()), "Removed route A reappeared");
                helper.assertTrue(controller.getRoutes().containsKey(routeB.id()), "Replacement route B disappeared");
                helper.assertTrue(destinationACount == 0, "Cargo delivered to obsolete destination A");

                if (cargoCount > 0) {
                    CourierRoute assignedRoute = bee.getAssignedCourierRoute();

                    helper.assertTrue(assignedRoute != null && assignedRoute.id().equals(routeB.id()), "Courier lost route B while carrying cargo");
                }

                if (sourceCount == 0 && cargoCount == 0 && destinationBCount == expectedTotal) {

                    helper.assertTrue(bee.belongsToColony(controller.getColonyId()) && controller.isCourierRegistered(bee.getUUID()), "Courier lost colony membership");

                    completed[0] = true;
                    helper.succeed();
                    return;
                }
            }

            if (ticks[0] >= timeoutTicks) {
                completed[0] = true;
                helper.fail("Extended idle reassignment timed out: phase=" + phase[0] + ", state=" + bee.getCourierState() + ", source=" + sourceCount + ", cargo=" + cargoCount + ", destinationA=" + destinationACount + ", destinationB=" + destinationBCount);
            }
        });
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

}
