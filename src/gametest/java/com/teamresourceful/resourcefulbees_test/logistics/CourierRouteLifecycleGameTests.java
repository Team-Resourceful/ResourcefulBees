package com.teamresourceful.resourcefulbees_test.logistics;

import com.teamresourceful.resourcefulbees.common.blockentities.ColonyControllerBlockEntity;
import com.teamresourceful.resourcefulbees.common.entities.entity.ResourcefulBee;
import com.teamresourceful.resourcefulbees.common.logistics.CourierEndpoint;
import com.teamresourceful.resourcefulbees.common.logistics.CourierResourceType;
import com.teamresourceful.resourcefulbees.common.logistics.CourierRoute;
import com.teamresourceful.resourcefulbees.common.logistics.CourierRouteExecutionMode;
import com.teamresourceful.resourcefulbees_test.util.CourierTestFixtures;
import com.teamresourceful.resourcefulbees_test.util.TestUtilities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.UUID;

public final class CourierRouteLifecycleGameTests {

    private static final BlockPos CONTROLLER = new BlockPos(2, 2, 2);
    private static final BlockPos BEE = new BlockPos(3, 3, 3);
    private static final BlockPos ROUTE_SOURCE = new BlockPos(4, 2, 4);
    private static final BlockPos ROUTE_DESTINATION = new BlockPos(6, 2, 6);

    private CourierRouteLifecycleGameTests() {
    }

    private record Fixture(ColonyControllerBlockEntity controller, ResourcefulBee bee) {

    }

    private static Fixture fixture(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = TestUtilities.createController(helper, CONTROLLER);

        ResourcefulBee bee = CourierTestFixtures.spawnCourier(helper, BEE);

        bee.setNoAi(true);

        helper.assertTrue(bee.getCourierAbility() != null, "Test bee requires CourierAbility");

        CourierTestFixtures.registerCourier(helper, controller, bee);

        return new Fixture(controller, bee);
    }

    private static CourierRoute route(GameTestHelper helper, CourierResourceType type) {
        return CourierTestFixtures.createRoute(helper, UUID.randomUUID(), ROUTE_SOURCE, ROUTE_DESTINATION, type, CourierRouteExecutionMode.COURIER, 10);
    }

    private static CourierRoute addRoute(GameTestHelper helper, Fixture fixture, CourierResourceType type) {
        CourierRoute route = route(helper, type);

        CourierTestFixtures.addRoute(helper, fixture.controller(), route);

        return route;
    }

    private static void assign(GameTestHelper helper, Fixture fixture, CourierRoute route) {
        CourierTestFixtures.assignCourier(helper, fixture.controller(), CONTROLLER, fixture.bee(), route);
    }


    private static int fillEnergy(GameTestHelper h, ResourcefulBee bee) {
        int amount = Math.min(400, bee.getCourierAbility().energyTransferLimit());

        h.assertTrue(amount > 0, "Invalid energy capacity");

        try (Transaction tx = Transaction.openRoot()) {
            int inserted = bee.getCourierEnergyCargo().insert(amount, tx);

            h.assertTrue(inserted == amount, "Could not insert test energy");

            tx.commit();
        }

        return amount;
    }

    public static void updatePreservesId(GameTestHelper h) {
        Fixture f = fixture(h);
        CourierRoute original = addRoute(h, f, CourierResourceType.ITEM);

        CourierRoute updated = original.withPriority(35);

        h.assertTrue(f.controller().updateRoute(updated), "Route update failed");

        h.assertTrue(f.controller().getRoutes().containsKey(original.id()), "Route UUID changed");

        h.assertTrue(f.controller().getRoutes().size() == 1, "Update created a duplicate route");

        h.assertTrue(f.controller().getRoutes().get(original.id()).priority() == 35, "Updated route priority was not stored");

        h.succeed();
    }

    public static void updateMissing(GameTestHelper h) {
        Fixture f = fixture(h);
        CourierRoute missing = route(h, CourierResourceType.ITEM);

        h.assertTrue(!f.controller().updateRoute(missing), "Unknown route was accepted");

        h.assertTrue(f.controller().getRoutes().isEmpty(), "Unknown route was inserted");

        h.succeed();
    }

    public static void updateOutOfRange(GameTestHelper h) {
        Fixture f = fixture(h);
        CourierRoute original = addRoute(h, f, CourierResourceType.ITEM);

        CourierRoute invalid = original.withEndpoints(original.source(), new CourierEndpoint(h.absolutePos(new BlockPos(100, 2, 100)), Direction.UP));

        h.assertTrue(!f.controller().updateRoute(invalid), "Out-of-range route update was accepted");

        h.assertTrue(f.controller().getRoutes().get(original.id()).equals(original), "Rejected update modified the stored route");

        h.succeed();
    }


    public static void disableClearsAssignment(GameTestHelper h) {
        Fixture f = fixture(h);
        CourierRoute route = addRoute(h, f, CourierResourceType.ITEM);

        assign(h, f, route);

        h.assertTrue(!f.controller().setRouteEnabled(route.id(), false), "Controller allowed disabling a route with an active courier");

        h.assertTrue(f.controller().getRoutes().get(route.id()).enabled(), "Rejected disable changed the stored route");

        h.assertTrue(f.bee().getCourierDelivery().isAssigned(), "Rejected disable cleared the courier assignment");

        h.assertTrue(!f.bee().hasInvalidCourierAssignment(), "Rejected disable invalidated the courier assignment");

        h.assertTrue(route.id().equals(f.bee().getAssignedCourierRoute().id()), "Courier could no longer resolve its assigned route");

        h.succeed();
    }


    public static void deleteClearsAssignment(GameTestHelper h) {
        Fixture f = fixture(h);
        CourierRoute route = addRoute(h, f, CourierResourceType.ITEM);

        assign(h, f, route);

        h.assertTrue(!f.controller().removeRoute(route.id()), "Controller allowed deleting a route with an active courier");

        h.assertTrue(f.controller().getRoutes().containsKey(route.id()), "Rejected deletion removed the route");

        h.assertTrue(f.bee().getCourierDelivery().isAssigned(), "Rejected deletion cleared the courier assignment");

        h.assertTrue(!f.bee().hasInvalidCourierAssignment(), "Rejected deletion invalidated the courier assignment");

        h.assertTrue(f.bee().getAssignedCourierRoute() != null, "Courier lost access to its assigned route");

        h.succeed();
    }


    public static void updatePreservesCargo(GameTestHelper h) {
        Fixture f = fixture(h);
        CourierRoute route = addRoute(h, f, CourierResourceType.ENERGY);

        int amount = fillEnergy(h, f.bee());
        assign(h, f, route);

        h.assertTrue(!f.controller().updateRoute(route.withEnabled(false)), "Controller allowed disabling an active energy route");

        h.assertTrue(f.controller().getRoutes().get(route.id()).enabled(), "Rejected update disabled the route");

        h.assertTrue(f.bee().getCourierDelivery().isAssigned(), "Rejected update cleared the courier assignment");

        h.assertTrue(f.bee().getCourierEnergyCargo().getAmountAsInt() == amount, "Rejected update modified energy cargo");

        h.assertTrue(!f.bee().hasInvalidCourierAssignment(), "Rejected update invalidated the assignment");

        h.succeed();
    }


    public static void priorityUpdate(GameTestHelper h) {
        Fixture f = fixture(h);
        CourierRoute route = addRoute(h, f, CourierResourceType.ITEM);

        h.assertTrue(f.controller().setRoutePriority(route.id(), 75), "Priority update failed");

        h.assertTrue(f.controller().getRoutes().get(route.id()).priority() == 75, "Incorrect stored priority");

        h.assertTrue(f.controller().getRoutes().get(route.id()).id().equals(route.id()), "Priority update changed route UUID");

        h.succeed();
    }

    public static void executionModeUpdate(GameTestHelper h) {
        Fixture f = fixture(h);
        CourierRoute route = addRoute(h, f, CourierResourceType.ITEM);

        h.assertTrue(f.controller().setRouteExecutionMode(route.id(), CourierRouteExecutionMode.INSTANT), "Could not switch route to INSTANT");

        h.assertTrue(f.controller().getRoutes().get(route.id()).executionMode() == CourierRouteExecutionMode.INSTANT, "Incorrect execution mode");

        h.assertTrue(f.controller().setRouteExecutionMode(route.id(), CourierRouteExecutionMode.COURIER), "Could not switch route back to COURIER");

        h.assertTrue(f.controller().getRoutes().get(route.id()).executionMode() == CourierRouteExecutionMode.COURIER, "COURIER mode was not restored");

        h.succeed();
    }

    public static void reenable(GameTestHelper h) {
        Fixture f = fixture(h);
        CourierRoute route = addRoute(h, f, CourierResourceType.ITEM);

        h.assertTrue(f.controller().setRouteEnabled(route.id(), false), "Could not disable route");

        h.assertTrue(f.controller().setRouteEnabled(route.id(), true), "Could not reenable route");

        h.assertTrue(f.controller().getRoutes().get(route.id()).enabled(), "Route remains disabled");

        CourierTestFixtures.assignCourier(h, f.controller(), CONTROLLER, f.bee(), route);

        h.succeed();
    }
}
