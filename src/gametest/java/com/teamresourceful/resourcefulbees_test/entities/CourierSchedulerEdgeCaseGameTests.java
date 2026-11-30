
package com.teamresourceful.resourcefulbees_test.entities;

import com.teamresourceful.resourcefulbees.common.logistics.CourierResourceType;
import com.teamresourceful.resourcefulbees.common.logistics.CourierRoute;
import com.teamresourceful.resourcefulbees.common.logistics.CourierRouteExecutionMode;
import com.teamresourceful.resourcefulbees.common.logistics.CourierRouteScheduler;
import com.teamresourceful.resourcefulbees_test.util.CourierTestFixtures;
import com.teamresourceful.resourcefulbees_test.util.TestUtilities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Deterministic INSTANT scheduler boundary and mutation tests.
 */
public final class CourierSchedulerEdgeCaseGameTests {

    private static final BlockPos SOURCE_A = new BlockPos(4, 2, 2);
    private static final BlockPos DEST_A = new BlockPos(6, 2, 2);
    private static final BlockPos SOURCE_B = new BlockPos(4, 2, 5);
    private static final BlockPos DEST_B = new BlockPos(6, 2, 5);
    private static final BlockPos SOURCE_C = new BlockPos(4, 2, 8);
    private static final BlockPos DEST_C = new BlockPos(6, 2, 8);

    private static final long START = 1_000_000_000L;
    private static final int INITIAL_ITEMS = 32;

    private CourierSchedulerEdgeCaseGameTests() {
    }

    private record Lane(ChestBlockEntity source, ChestBlockEntity destination, CourierRoute route) {
    }

    private static Lane lane(GameTestHelper helper, BlockPos sourcePos, BlockPos destinationPos, UUID id, int priority) {
        ChestBlockEntity source = TestUtilities.createChest(helper, sourcePos);

        ChestBlockEntity destination = TestUtilities.createChest(helper, destinationPos);

        TestUtilities.setChestItem(source, Items.IRON_INGOT, INITIAL_ITEMS);

        CourierRoute route = CourierTestFixtures.createRoute(helper, id, sourcePos, destinationPos, CourierResourceType.ITEM, CourierRouteExecutionMode.INSTANT, priority);

        return new Lane(source, destination, route);
    }

    private static Map<UUID, CourierRoute> routes(Lane... lanes) {
        Map<UUID, CourierRoute> result = new LinkedHashMap<>();

        for (Lane lane : lanes) {
            result.put(lane.route().id(), lane.route());
        }

        return result;
    }

    private static int iron(ChestBlockEntity chest) {
        return TestUtilities.countItems(chest, Items.IRON_INGOT);
    }

    private static void assertTransferred(GameTestHelper helper, Lane lane, int expected) {
        int source = iron(lane.source());
        int destination = iron(lane.destination());

        int total = source + destination;

        helper.assertTrue(total == INITIAL_ITEMS, "Item conservation violated for route " + lane.route().id() + ": total=" + total);

        helper.assertTrue(source == INITIAL_ITEMS - expected && destination == expected, "Unexpected transfer for route " + lane.route().id() + ": source=" + source + ", destination=" + destination + ", expected transferred=" + expected);
    }

    private static void tick(GameTestHelper helper, CourierRouteScheduler scheduler, Map<UUID, CourierRoute> routes, long time) {
        scheduler.tick(helper.getLevel(), routes, time);
    }

    /**
     * Only START, START+5, and START+10 execute.
     */
    public static void intervalBoundaries(GameTestHelper helper) {
        Lane a = lane(helper, SOURCE_A, DEST_A, new UUID(0, 1), 1);

        CourierRouteScheduler scheduler = new CourierRouteScheduler();
        scheduler.setInterval(5);
        scheduler.setTransferLimit(1);

        Map<UUID, CourierRoute> routes = routes(a);

        tick(helper, scheduler, routes, START);
        assertTransferred(helper, a, 1);

        tick(helper, scheduler, routes, START + 1);
        tick(helper, scheduler, routes, START + 4);
        assertTransferred(helper, a, 1);

        tick(helper, scheduler, routes, START + 5);
        assertTransferred(helper, a, 2);

        tick(helper, scheduler, routes, START + 9);
        assertTransferred(helper, a, 2);

        tick(helper, scheduler, routes, START + 10);
        assertTransferred(helper, a, 3);

        helper.succeed();
    }

    /**
     * Enforces the transfer cap, including a smaller remainder.
     */
    public static void transferLimitEnforced(GameTestHelper helper) {
        Lane a = lane(helper, SOURCE_A, DEST_A, new UUID(0, 1), 1);

        TestUtilities.setChestItem(a.source(), Items.IRON_INGOT, 10);

        CourierRouteScheduler scheduler = new CourierRouteScheduler();
        scheduler.setInterval(1);
        scheduler.setTransferLimit(3);

        Map<UUID, CourierRoute> routes = routes(a);

        for (int i = 0; i < 4; i++) {
            tick(helper, scheduler, routes, START + i);

            int expected = Math.min(10, (i + 1) * 3);
            int source = iron(a.source());
            int destination = iron(a.destination());

            helper.assertTrue(source + destination == 10, "Transfer lost or duplicated items");

            helper.assertTrue(destination == expected && source == 10 - expected, "Transfer limit violated at execution " + (i + 1) + ": source=" + source + ", destination=" + destination);
        }

        helper.succeed();
    }

    /**
     * Removing the last-executed route continues at the
     * next higher UUID, wrapping when necessary.
     */
    public static void routeRemovalRoundRobin(GameTestHelper helper) {
        Lane a = lane(helper, SOURCE_A, DEST_A, new UUID(0, 1), 5);
        Lane b = lane(helper, SOURCE_B, DEST_B, new UUID(0, 2), 5);
        Lane c = lane(helper, SOURCE_C, DEST_C, new UUID(0, 3), 5);

        CourierRouteScheduler scheduler = new CourierRouteScheduler();
        scheduler.setInterval(1);
        scheduler.setTransferLimit(1);

        Map<UUID, CourierRoute> routes = routes(c, a, b);

        tick(helper, scheduler, routes, START);     // A
        tick(helper, scheduler, routes, START + 1); // B

        assertTransferred(helper, a, 1);
        assertTransferred(helper, b, 1);
        assertTransferred(helper, c, 0);

        routes.remove(b.route().id());

        tick(helper, scheduler, routes, START + 2); // C
        assertTransferred(helper, c, 1);

        tick(helper, scheduler, routes, START + 3); // A

        assertTransferred(helper, a, 2);
        assertTransferred(helper, b, 1);
        assertTransferred(helper, c, 1);

        helper.succeed();
    }

    /**
     * Priority changes apply at the next eligible tick,
     * not during the current cooldown.
     */
    public static void dynamicPriorityChanges(GameTestHelper helper) {
        Lane a = lane(helper, SOURCE_A, DEST_A, new UUID(0, 1), 10);
        Lane b = lane(helper, SOURCE_B, DEST_B, new UUID(0, 2), 1);

        CourierRouteScheduler scheduler = new CourierRouteScheduler();
        scheduler.setInterval(3);
        scheduler.setTransferLimit(1);

        Map<UUID, CourierRoute> routes = routes(a, b);

        tick(helper, scheduler, routes, START);

        assertTransferred(helper, a, 1);
        assertTransferred(helper, b, 0);

        routes.put(b.route().id(), b.route().withPriority(20));

        tick(helper, scheduler, routes, START + 1);
        tick(helper, scheduler, routes, START + 2);

        assertTransferred(helper, a, 1);
        assertTransferred(helper, b, 0);

        tick(helper, scheduler, routes, START + 3);

        assertTransferred(helper, a, 1);
        assertTransferred(helper, b, 1);

        routes.put(a.route().id(), a.route().withPriority(30));

        tick(helper, scheduler, routes, START + 6);

        assertTransferred(helper, a, 2);
        assertTransferred(helper, b, 1);

        helper.succeed();
    }

    /**
     * reset() clears both cooldown and round-robin cursor.
     */
    public static void schedulerReset(GameTestHelper helper) {
        Lane a = lane(helper, SOURCE_A, DEST_A, new UUID(0, 1), 5);
        Lane b = lane(helper, SOURCE_B, DEST_B, new UUID(0, 2), 5);

        CourierRouteScheduler scheduler = new CourierRouteScheduler();
        scheduler.setInterval(10);
        scheduler.setTransferLimit(1);

        Map<UUID, CourierRoute> routes = routes(b, a);

        tick(helper, scheduler, routes, START);
        assertTransferred(helper, a, 1);

        tick(helper, scheduler, routes, START + 1);
        assertTransferred(helper, b, 0);

        scheduler.reset();

        tick(helper, scheduler, routes, START + 1);
        assertTransferred(helper, a, 2);
        assertTransferred(helper, b, 0);

        tick(helper, scheduler, routes, START + 10);
        assertTransferred(helper, a, 2);

        tick(helper, scheduler, routes, START + 11);
        assertTransferred(helper, b, 1);

        helper.succeed();
    }
}
