
package com.teamresourceful.resourcefulbees_test.entities;

import com.teamresourceful.resourcefulbees.common.blockentities.ColonyControllerBlockEntity;
import com.teamresourceful.resourcefulbees.common.entities.entity.ResourcefulBee;
import com.teamresourceful.resourcefulbees.common.logistics.CourierResourceType;
import com.teamresourceful.resourcefulbees.common.logistics.CourierRoute;
import com.teamresourceful.resourcefulbees.common.logistics.CourierRouteExecutionMode;
import com.teamresourceful.resourcefulbees.common.logistics.CourierRouteScheduler;
import com.teamresourceful.resourcefulbees_test.util.CourierTestFixtures;
import com.teamresourceful.resourcefulbees_test.util.TestUtilities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * INSTANT scheduler fairness, priority, and persistence tests.
 */
public final class CourierSchedulerFairnessGameTests {

    private static final BlockPos CONTROLLER = new BlockPos(2, 2, 2);
    private static final BlockPos SOURCE_A = new BlockPos(4, 2, 2);
    private static final BlockPos DEST_A = new BlockPos(6, 2, 2);
    private static final BlockPos SOURCE_B = new BlockPos(4, 2, 5);
    private static final BlockPos DEST_B = new BlockPos(6, 2, 5);
    private static final BlockPos BEE_START = new BlockPos(8, 3, 6);

    private static final long START_TICK = 1_000_000_000L;
    private static final int INITIAL_ITEMS = 16;

    private CourierSchedulerFairnessGameTests() {
    }

    private record Lane(ChestBlockEntity source, ChestBlockEntity destination, CourierRoute route) {
    }

    private static Lane lane(GameTestHelper helper, BlockPos sourcePos, BlockPos destinationPos, UUID id, int priority, CourierRouteExecutionMode mode) {
        ChestBlockEntity source = TestUtilities.createChest(helper, sourcePos);

        ChestBlockEntity destination = TestUtilities.createChest(helper, destinationPos);

        TestUtilities.setChestItem(source, Items.IRON_INGOT, INITIAL_ITEMS);

        CourierRoute route = CourierTestFixtures.createRoute(helper, id, sourcePos, destinationPos, CourierResourceType.ITEM, mode, priority);

        return new Lane(source, destination, route);
    }

    private static int iron(ChestBlockEntity chest) {
        return TestUtilities.countItems(chest, Items.IRON_INGOT);
    }

    private static void assertLane(GameTestHelper helper, Lane lane, int expectedSource, int expectedDestination) {
        int source = iron(lane.source());
        int destination = iron(lane.destination());

        helper.assertTrue(source + destination == INITIAL_ITEMS, "Item conservation violated for route " + lane.route().id());

        helper.assertTrue(source == expectedSource && destination == expectedDestination, "Unexpected lane inventory: source=" + source + ", destination=" + destination + ", expected=" + expectedSource + "/" + expectedDestination);
    }

    private static CourierRouteScheduler scheduler() {
        CourierRouteScheduler scheduler = new CourierRouteScheduler();
        scheduler.setInterval(1);
        scheduler.setTransferLimit(1);
        return scheduler;
    }

    private static Map<UUID, CourierRoute> routes(Lane... lanes) {
        Map<UUID, CourierRoute> result = new LinkedHashMap<>();

        for (Lane lane : lanes) {
            result.put(lane.route().id(), lane.route());
        }

        return result;
    }

    /**
     * Equal-priority routes alternate in UUID order
     * regardless of map insertion order.
     */
    public static void equalPriorityRoundRobin(GameTestHelper helper) {
        Lane a = lane(helper, SOURCE_A, DEST_A, new UUID(0, 1), 5, CourierRouteExecutionMode.INSTANT);

        Lane b = lane(helper, SOURCE_B, DEST_B, new UUID(0, 2), 5, CourierRouteExecutionMode.INSTANT);

        CourierRouteScheduler scheduler = scheduler();

        // Deliberately reversed insertion order.
        Map<UUID, CourierRoute> routes = routes(b, a);

        for (int i = 0; i < 8; i++) {
            scheduler.tick(helper.getLevel(), routes, START_TICK + i);

            assertLane(helper, a, INITIAL_ITEMS - ((i + 2) / 2), (i + 2) / 2);

            assertLane(helper, b, INITIAL_ITEMS - ((i + 1) / 2), (i + 1) / 2);
        }

        helper.succeed();
    }

    /**
     * Higher-priority INSTANT routes always win
     * while eligible.
     */
    public static void highestPriorityFirst(GameTestHelper helper) {
        Lane low = lane(helper, SOURCE_A, DEST_A, new UUID(0, 1), 1, CourierRouteExecutionMode.INSTANT);

        Lane high = lane(helper, SOURCE_B, DEST_B, new UUID(0, 2), 10, CourierRouteExecutionMode.INSTANT);

        CourierRouteScheduler scheduler = scheduler();
        Map<UUID, CourierRoute> routes = routes(low, high);

        for (int i = 0; i < 5; i++) {
            scheduler.tick(helper.getLevel(), routes, START_TICK + i);
        }

        assertLane(helper, high, 11, 5);
        assertLane(helper, low, 16, 0);

        helper.succeed();
    }

    /**
     * Lower-priority routes execute only when
     * higher-priority routes become ineligible.
     */
    public static void lowerPriorityWaitsForEligibility(GameTestHelper helper) {
        Lane low = lane(helper, SOURCE_A, DEST_A, new UUID(0, 1), 1, CourierRouteExecutionMode.INSTANT);

        Lane high = lane(helper, SOURCE_B, DEST_B, new UUID(0, 2), 10, CourierRouteExecutionMode.INSTANT);

        CourierRouteScheduler scheduler = scheduler();
        Map<UUID, CourierRoute> routes = routes(low, high);

        for (int i = 0; i < 6; i++) {
            scheduler.tick(helper.getLevel(), routes, START_TICK + i);
        }

        assertLane(helper, low, 16, 0);
        assertLane(helper, high, 10, 6);

        routes.remove(high.route().id());

        for (int i = 6; i < 9; i++) {
            scheduler.tick(helper.getLevel(), routes, START_TICK + i);
        }

        assertLane(helper, low, 13, 3);
        assertLane(helper, high, 10, 6);

        helper.succeed();
    }

    /**
     * INSTANT transfers must not replace the
     * assignment of an already busy COURIER bee.
     */
    public static void busyCourierNotReassigned(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = TestUtilities.createController(helper, CONTROLLER);

        Lane courierLane = lane(helper, SOURCE_A, DEST_A, UUID.randomUUID(), 10, CourierRouteExecutionMode.COURIER);

        Lane instantLane = lane(helper, SOURCE_B, DEST_B, UUID.randomUUID(), 20, CourierRouteExecutionMode.INSTANT);

        CourierTestFixtures.addRoute(helper, controller, courierLane.route());

        CourierTestFixtures.addRoute(helper, controller, instantLane.route());

        ResourcefulBee bee = CourierTestFixtures.spawnCourier(helper, BEE_START);

        bee.setNoAi(true);

        CourierTestFixtures.registerCourier(helper, controller, bee);

        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER, bee, courierLane.route());

        CourierRouteScheduler scheduler = scheduler();

        Map<UUID, CourierRoute> routes = routes(courierLane, instantLane);

        for (int i = 0; i < 4; i++) {
            scheduler.tick(helper.getLevel(), routes, START_TICK + i);
        }

        helper.assertTrue(bee.getCourierDelivery().isAssigned(), "Busy bee lost its assignment");

        CourierRoute assigned = bee.getAssignedCourierRoute();

        helper.assertTrue(assigned != null && courierLane.route().id().equals(assigned.id()), "Instant scheduler reassigned busy courier");

        assertLane(helper, instantLane, 12, 4);
        assertLane(helper, courierLane, 16, 0);

        helper.succeed();
    }

    /**
     * Controller NBT preserves scheduler settings
     * and route identity.
     */
    public static void schedulerSettingsSurviveReload(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = TestUtilities.createController(helper, CONTROLLER);

        controller.setTransferInterval(7);
        controller.setTransferLimit(3);

        Lane lane = lane(helper, SOURCE_A, DEST_A, UUID.randomUUID(), 4, CourierRouteExecutionMode.INSTANT);

        CourierTestFixtures.addRoute(helper, controller, lane.route());

        CompoundTag saved = controller.saveWithFullMetadata(helper.getLevel().registryAccess());

        BlockEntity loaded = BlockEntity.loadStatic(controller.getBlockPos(), controller.getBlockState(), saved, helper.getLevel().registryAccess());

        if (!(loaded instanceof ColonyControllerBlockEntity restored)) {
            helper.fail("Controller NBT did not restore a colony controller");
            return;
        }

        helper.assertTrue(restored.getTransferInterval() == 7, "Transfer interval was not persisted");

        helper.assertTrue(restored.getTransferLimit() == 3, "Transfer limit was not persisted");

        helper.assertTrue(restored.getColonyId().equals(controller.getColonyId()), "Colony ID changed");

        helper.assertTrue(restored.getRoutes().containsKey(lane.route().id()), "Scheduler route was not persisted");

        helper.succeed();
    }
}
