package com.teamresourceful.resourcefulbees_test.entities;

import com.teamresourceful.resourcefulbees.common.blockentities.ColonyControllerBlockEntity;
import com.teamresourceful.resourcefulbees.common.entities.entity.ResourcefulBee;
import com.teamresourceful.resourcefulbees.common.logistics.CourierResourceType;
import com.teamresourceful.resourcefulbees.common.logistics.CourierRoute;
import com.teamresourceful.resourcefulbees.common.logistics.CourierRouteExecutionMode;
import com.teamresourceful.resourcefulbees.common.logistics.courier.CourierAssignment;
import com.teamresourceful.resourcefulbees.common.logistics.courier.CourierState;
import com.teamresourceful.resourcefulbees_test.util.CourierTestFixtures;
import com.teamresourceful.resourcefulbees_test.util.TestUtilities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

import java.util.UUID;

public class CourierAssignmentLifecycleGameTests {

    private static final BlockPos CONTROLLER_POS = new BlockPos(2, 2, 2);
    private static final BlockPos SOURCE_POS = new BlockPos(4, 2, 2);
    private static final BlockPos DESTINATION_POS = new BlockPos(12, 2, 2);
    private static final BlockPos BEE_START_POS = new BlockPos(8, 3, 6);


    private record AssignmentLifecycleFixture(ColonyControllerBlockEntity controller, ResourcefulBee bee,
                                              CourierRoute route) {
    }

    private static AssignmentLifecycleFixture createAssignmentLifecycleFixture(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = TestUtilities.createController(helper, CONTROLLER_POS);

        TestUtilities.createChest(helper, SOURCE_POS);
        TestUtilities.createChest(helper, DESTINATION_POS);

        CourierRoute route = CourierTestFixtures.createRoute(helper, UUID.randomUUID(), SOURCE_POS, DESTINATION_POS, CourierResourceType.ITEM, CourierRouteExecutionMode.COURIER, 0);

        helper.assertTrue(controller.addRoute(route), "Could not register lifecycle test route");

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        BlockPos start = helper.absolutePos(BEE_START_POS);

        bee.setPos(start.getX() + 0.5D, start.getY() + 0.5D, start.getZ() + 0.5D);
        bee.setNoAi(false);

        CourierTestFixtures.registerCourier(helper, controller, bee);
        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER_POS, bee, route);

        return new AssignmentLifecycleFixture(controller, bee, route);
    }


    public static void courierDeletedRouteClearsEmptyAssignment(GameTestHelper helper) {
        AssignmentLifecycleFixture fixture = createAssignmentLifecycleFixture(helper);

        var controller = fixture.controller();
        var bee = fixture.bee();
        var route = fixture.route();
        CourierAssignment original = bee.getCourierDelivery().getAssignment();
        CourierState originalState = bee.getCourierState();

        helper.assertTrue(bee.getCourierCargo().getAmountAsInt(0) == 0, "Courier cargo should initially be empty");
        helper.assertTrue(!controller.removeRoute(route.id()), "Controller allowed deletion of an assigned route");
        helper.assertTrue(controller.getRoutes().containsKey(route.id()), "Rejected deletion removed the route");
        bee.reconcileCourierAssignment();
        helper.assertTrue(!bee.hasInvalidCourierAssignment(), "Rejected deletion invalidated courier assignment");
        helper.assertTrue(original.equals(bee.getCourierDelivery().getAssignment()), "Rejected deletion changed courier assignment");
        helper.assertTrue(bee.getCourierState() == originalState, "Rejected deletion changed courier state");
        helper.assertTrue(bee.belongsToColony(controller.getColonyId()) && controller.isCourierRegistered(bee.getUUID()), "Rejected deletion damaged colony membership");

        helper.succeed();
    }

    public static void courierDisabledRouteClearsEmptyAssignment(GameTestHelper helper) {
        AssignmentLifecycleFixture fixture = createAssignmentLifecycleFixture(helper);

        var controller = fixture.controller();
        var bee = fixture.bee();
        var route = fixture.route();

        CourierAssignment original = bee.getCourierDelivery().getAssignment();
        CourierState originalState = bee.getCourierState();

        helper.assertTrue(bee.getCourierCargo().getAmountAsInt(0) == 0, "Courier cargo should initially be empty");
        helper.assertTrue(!controller.setRouteEnabled(route.id(), false), "Controller allowed disabling an assigned route");
        CourierRoute stored = controller.getRoutes().get(route.id());
        helper.assertTrue(stored != null && stored.enabled(), "Rejected disable changed stored route");
        bee.reconcileCourierAssignment();
        helper.assertTrue(!bee.hasInvalidCourierAssignment(), "Rejected disable invalidated courier assignment");
        helper.assertTrue(original.equals(bee.getCourierDelivery().getAssignment()), "Rejected disable changed courier assignment");
        helper.assertTrue(bee.getCourierState() == originalState, "Rejected disable changed courier state");
        helper.assertTrue(controller.isCourierRegistered(bee.getUUID()) && bee.belongsToColony(controller.getColonyId()), "Rejected disable damaged colony membership");

        helper.succeed();
    }

    public static void courierDeletedRoutePreservesCargo(GameTestHelper helper) {
        AssignmentLifecycleFixture fixture = createAssignmentLifecycleFixture(helper);

        var controller = fixture.controller();
        var bee = fixture.bee();
        var route = fixture.route();

        ItemResource iron = ItemResource.of(new ItemStack(Items.IRON_INGOT));

        ((ItemStacksResourceHandler) bee.getCourierCargo()).set(0, iron, 8);

        helper.assertTrue(bee.getCourierCargo().getAmountAsInt(0) == 8, "Could not initialize courier cargo");

        CourierAssignment original = bee.getCourierDelivery().getAssignment();
        CourierState originalState = bee.getCourierState();

        helper.assertTrue(!controller.removeRoute(route.id()), "Controller allowed deleting an assigned route carrying cargo");
        helper.assertTrue(controller.getRoutes().containsKey(route.id()), "Rejected deletion removed the route");
        bee.reconcileCourierAssignment();
        helper.assertTrue(!bee.hasInvalidCourierAssignment(), "Rejected deletion invalidated courier assignment");
        helper.assertTrue(original.equals(bee.getCourierDelivery().getAssignment()), "Rejected deletion changed courier assignment");
        helper.assertTrue(bee.getCourierState() == originalState, "Rejected deletion changed courier state");
        helper.assertTrue(bee.getCourierCargo().getAmountAsInt(0) == 8 && iron.equals(bee.getCourierCargo().getResource(0)), "Rejected deletion modified courier cargo");
        helper.assertTrue(bee.belongsToColony(controller.getColonyId()) && controller.isCourierRegistered(bee.getUUID()), "Rejected deletion damaged colony membership");

        helper.succeed();
    }

    public static void courierValidAssignmentSurvivesReconciliation(GameTestHelper helper) {
        AssignmentLifecycleFixture fixture = createAssignmentLifecycleFixture(helper);

        var controller = fixture.controller();
        var bee = fixture.bee();
        var route = fixture.route();
        
        CourierAssignment originalAssignment = bee.getCourierDelivery().getAssignment();

        CourierState originalState = bee.getCourierState();

        helper.assertTrue(!bee.hasInvalidCourierAssignment(), "Valid assignment was incorrectly classified as invalid");

        bee.reconcileCourierAssignment();

        helper.assertTrue(bee.getCourierDelivery().isAssigned(), "Valid assignment was cleared");
        helper.assertTrue(originalAssignment.equals(bee.getCourierDelivery().getAssignment()), "Valid assignment changed during reconciliation");
        helper.assertTrue(bee.getCourierState() == originalState, "Delivery state changed during reconciliation");
        helper.assertTrue(bee.getAssignedCourierRoute() != null && bee.getAssignedCourierRoute().id().equals(route.id()), "Valid route could no longer be resolved");
        helper.assertTrue(controller.isCourierRegistered(bee.getUUID()), "Courier registration was lost");

        helper.succeed();
    }
}
