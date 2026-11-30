package com.teamresourceful.resourcefulbees_test.entities;

import com.teamresourceful.resourcefulbees.common.blockentities.ColonyControllerBlockEntity;
import com.teamresourceful.resourcefulbees.common.entities.entity.ResourcefulBee;
import com.teamresourceful.resourcefulbees.common.logistics.*;
import com.teamresourceful.resourcefulbees_test.util.CourierTestFixtures;
import com.teamresourceful.resourcefulbees_test.util.TestUtilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

import java.util.List;
import java.util.UUID;


public final class CourierRouteModificationGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(2, 2, 2);
    private static final BlockPos SOURCE_A = new BlockPos(4, 2, 2);
    private static final BlockPos SOURCE_B = new BlockPos(4, 2, 5);
    private static final BlockPos DEST_A = new BlockPos(12, 2, 2);
    private static final BlockPos DEST_B = new BlockPos(12, 2, 5);
    private static final BlockPos START = new BlockPos(8, 3, 6);
    private static final ItemResource IRON = ItemResource.of(new ItemStack(Items.IRON_INGOT));

    private CourierRouteModificationGameTests() {
    }

    private record Fixture(ColonyControllerBlockEntity controller, ResourcefulBee bee, CourierRoute route,
                           ChestBlockEntity sourceA, ChestBlockEntity sourceB, ChestBlockEntity destA,
                           ChestBlockEntity destB) {
    }

    private static int countIron(ChestBlockEntity chest) {
        return TestUtilities.countItems(chest, Items.IRON_INGOT);
    }

    private static CourierRoute route(GameTestHelper helper, UUID id, BlockPos source, BlockPos dest, boolean enabled, CourierRouteExecutionMode mode, CourierFilter filter) {
        return CourierTestFixtures.createRoute(helper, id, source, Direction.UP, dest, Direction.UP, CourierResourceType.ITEM, mode, enabled, 10, filter);
    }

    private static Fixture setup(GameTestHelper helper, boolean cargo) {
        ColonyControllerBlockEntity controller = TestUtilities.createController(helper, CONTROLLER);

        ChestBlockEntity sourceA = TestUtilities.createChest(helper, SOURCE_A);
        ChestBlockEntity sourceB = TestUtilities.createChest(helper, SOURCE_B);
        ChestBlockEntity destA = TestUtilities.createChest(helper, DEST_A);
        ChestBlockEntity destB = TestUtilities.createChest(helper, DEST_B);

        CourierRoute original = route(helper, UUID.randomUUID(), SOURCE_A, DEST_A, true, CourierRouteExecutionMode.COURIER, CourierFilter.NONE);

        CourierTestFixtures.addRoute(helper, controller, original);

        ResourcefulBee bee = CourierTestFixtures.spawnCourier(helper, START);

        bee.setNoAi(true);

        CourierTestFixtures.registerCourier(helper, controller, bee);

        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER, bee, original);

        if (cargo) {
            ((ItemStacksResourceHandler) bee.getCourierCargo()).set(0, IRON, 8);

            helper.assertTrue(bee.getCourierDelivery().resumeDeliveryWithCargo(), "Courier did not enter destination travel with cargo");
        }

        return new Fixture(controller, bee, original, sourceA, sourceB, destA, destB);
    }

    private static void assertCargo(GameTestHelper helper, ResourcefulBee bee, int count) {
        helper.assertTrue(bee.getCourierCargo().getAmountAsInt(0) == count, "Courier cargo count changed");
        if (count > 0)
            helper.assertTrue(IRON.equals(bee.getCourierCargo().getResource(0)), "Courier cargo item changed");
    }

    public static void routeDisabledDuringDelivery(GameTestHelper helper) {
        Fixture f = setup(helper, true);
        helper.assertTrue(f.bee().getCourierDelivery().isAssigned(), "Courier was not assigned before disable attempt");
        assertCargo(helper, f.bee(), 8);
        helper.assertTrue(!f.controller().setRouteEnabled(f.route().id(), false), "Controller disabled a route with an active courier");
        CourierRoute stored = f.controller().getRoutes().get(f.route().id());
        helper.assertTrue(stored != null && stored.enabled(), "Rejected disable changed the stored route");
        helper.assertTrue(f.bee().getCourierDelivery().isAssigned(), "Rejected disable cleared the courier assignment");
        helper.assertTrue(!f.bee().hasInvalidCourierAssignment(), "Rejected disable invalidated the courier assignment");
        helper.assertTrue(f.bee().getAssignedCourierRoute() != null, "Courier could not resolve its assigned route");
        assertCargo(helper, f.bee(), 8);
        helper.succeed();
    }


    public static void routeDestinationChangedDuringDelivery(GameTestHelper helper) {
        Fixture f = setup(helper, true);

        CourierEndpoint newDestination = new CourierEndpoint(helper.absolutePos(DEST_B), Direction.UP);

        helper.assertTrue(f.controller().queueRouteEndpointUpdate(f.route().id(), newDestination, CourierRouteEndpointEdit.EndpointType.DESTINATION), "Could not queue destination update");

        helper.assertTrue(f.controller().hasPendingRouteUpdate(f.route().id()), "Destination update was not queued");

        helper.assertTrue(f.controller().getRoutes().get(f.route().id()).destination().equals(f.route().destination()), "Destination changed before courier acknowledgment");

        assertCargo(helper, f.bee(), 8);

        f.bee().setNoAi(false);

        final int[] ticks = {0};

        helper.onEachTick(() -> {
            ticks[0]++;

            int cargo = f.bee().getCourierCargo().getAmountAsInt(0);
            int atA = countIron(f.destA());
            int atB = countIron(f.destB());

            if (!f.bee().isAlive() || cargo + atA + atB != 8 || atB != 0) {
                helper.fail("Destination update lost or misrouted cargo: " + "cargo=" + cargo + ", old=" + atA + ", new=" + atB);
                return;
            }

            CourierRoute stored = f.controller().getRoutes().get(f.route().id());

            if (!f.controller().hasPendingRouteUpdate(f.route().id())) {
                helper.assertTrue(stored != null && stored.destination().equals(newDestination), "Committed destination does not match queued update");

                helper.assertTrue(atA == 8 && cargo == 0, "Destination update committed before cargo delivery");

                helper.assertTrue(stored.id().equals(f.route().id()), "Destination update changed route UUID");

                helper.succeed();
                return;
            }

            if (ticks[0] >= 900) {
                helper.fail("Destination update did not complete: state=" + f.bee().getCourierState() + ", cargo=" + cargo + ", oldDestination=" + atA);
            }
        });
    }



    public static void routeSourceChanged(GameTestHelper helper) {
        Fixture f = setup(helper, false);

        TestUtilities.setChestItem(f.sourceB(), Items.IRON_INGOT, 8);

        CourierEndpoint newSource = new CourierEndpoint(helper.absolutePos(SOURCE_B), Direction.UP);

        helper.assertTrue(f.controller().queueRouteEndpointUpdate(f.route().id(), newSource, CourierRouteEndpointEdit.EndpointType.SOURCE), "Could not queue source update");

        helper.assertTrue(f.controller().hasPendingRouteUpdate(f.route().id()), "Source update was not queued");

        helper.assertTrue(f.controller().getRoutes().get(f.route().id()).source().equals(f.route().source()), "Source changed before acknowledgment");

        f.bee().setNoAi(false);

        final int[] ticks = {0};
        final boolean[] updateApplied = {false};

        helper.onEachTick(() -> {
            ticks[0]++;

            int sourceB = countIron(f.sourceB());
            int cargo = f.bee().getCourierCargo().getAmountAsInt(0);
            int delivered = countIron(f.destA());

            if (!f.bee().isAlive() || !f.sourceA().isEmpty() || sourceB + cargo + delivered != 8) {
                helper.fail("Source update violated item conservation: " + "sourceB=" + sourceB + ", cargo=" + cargo + ", delivered=" + delivered);
                return;
            }

            if (!f.controller().hasPendingRouteUpdate(f.route().id())) {
                CourierRoute stored = f.controller().getRoutes().get(f.route().id());

                helper.assertTrue(stored != null && stored.source().equals(newSource), "Queued source update was not committed");

                helper.assertTrue(stored.id().equals(f.route().id()), "Source update changed route UUID");

                updateApplied[0] = true;
            }

            if (sourceB == 0 && cargo == 0 && delivered == 8) {
                helper.assertTrue(updateApplied[0], "Courier delivered before source update completed");

                helper.succeed();
                return;
            }

            if (ticks[0] >= 1200) {
                helper.fail("Courier failed to use updated source: state=" + f.bee().getCourierState() + ", updateApplied=" + updateApplied[0] + ", sourceB=" + sourceB + ", cargo=" + cargo + ", delivered=" + delivered);
            }
        });
    }



    public static void routeFilterChangedWithCargo(GameTestHelper helper) {
        Fixture f = setup(helper, true);

        CourierFilter rejectIron = new CourierFilter(CourierFilterMode.BLACKLIST, List.of(new CourierFilterEntry(Identifier.parse("minecraft:iron_ingot"))));

        helper.assertTrue(f.controller().updateRoute(f.route().withItemFilter(rejectIron)), "Could not update route filter");

        CourierRoute stored = f.controller().getRoutes().get(f.route().id());

        helper.assertTrue(stored != null && stored.courierFilter().equals(rejectIron), "Updated filter was not stored");

        helper.assertTrue(f.bee().getCourierDelivery().isAssigned() && !f.bee().hasInvalidCourierAssignment(), "Filter update invalidated courier assignment");

        assertCargo(helper, f.bee(), 8);

        f.bee().setNoAi(false);

        final int[] ticks = {0};

        helper.onEachTick(() -> {
            ticks[0]++;

            int cargo = f.bee().getCourierCargo().getAmountAsInt(0);
            int delivered = countIron(f.destA());

            if (!f.bee().isAlive() || cargo + delivered != 8) {
                helper.fail("Filter update lost or duplicated cargo: cargo=" + cargo + ", delivered=" + delivered);
                return;
            }

            if (delivered == 8 && cargo == 0) {
                helper.succeed();
                return;
            }

            if (ticks[0] >= 900) {
                helper.fail("Courier did not deliver existing cargo after filter update: " + f.bee().getCourierState());
            }
        });
    }



    public static void routeExecutionModeChanged(GameTestHelper helper) {
        Fixture f = setup(helper, true);
        helper.assertTrue(f.bee().getCourierDelivery().isAssigned(), "Courier was not assigned before mode change attempt");
        assertCargo(helper, f.bee(), 8);
        helper.assertTrue(!f.controller().setRouteExecutionMode(f.route().id(), CourierRouteExecutionMode.INSTANT), "Controller switched an assigned route to INSTANT");
        CourierRoute stored = f.controller().getRoutes().get(f.route().id());
        helper.assertTrue(stored != null && stored.executionMode() == CourierRouteExecutionMode.COURIER, "Rejected mode change modified the stored route");
        helper.assertTrue(f.bee().getCourierDelivery().isAssigned(), "Rejected mode change cleared the assignment");
        helper.assertTrue(!f.bee().hasInvalidCourierAssignment(), "Rejected mode change invalidated the assignment");
        helper.assertTrue(f.bee().getAssignedCourierRoute() != null, "Courier lost access to its route");
        assertCargo(helper, f.bee(), 8);
        helper.succeed();
    }

}
