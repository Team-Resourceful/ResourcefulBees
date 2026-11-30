package com.teamresourceful.resourcefulbees_test.util;

import com.teamresourceful.resourcefulbees.common.blockentities.ColonyControllerBlockEntity;
import com.teamresourceful.resourcefulbees.common.entities.entity.ResourcefulBee;
import com.teamresourceful.resourcefulbees.common.logistics.*;
import com.teamresourceful.resourcefulbees.common.logistics.courier.CourierAssignment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.UUID;

public final class CourierTestFixtures {

    private CourierTestFixtures() {
    }

    public static CourierRoute createRoute(GameTestHelper helper, UUID id, BlockPos source, BlockPos destination, CourierResourceType resourceType, CourierRouteExecutionMode mode, int priority) {
        return createRoute(helper, id, source, Direction.UP, destination, Direction.UP, resourceType, mode, true, priority, CourierFilter.NONE);
    }

    public static CourierRoute createRoute(GameTestHelper helper, UUID id, BlockPos source, Direction sourceSide, BlockPos destination, Direction destinationSide, CourierResourceType resourceType, CourierRouteExecutionMode mode, boolean enabled, int priority, CourierFilter filter) {
        return new CourierRoute(id, resourceType, new CourierEndpoint(helper.absolutePos(source), sourceSide), new CourierEndpoint(helper.absolutePos(destination), destinationSide), enabled, priority, mode, filter);
    }

    public static ResourcefulBee spawnCourier(GameTestHelper helper, BlockPos relativePos) {
        ResourcefulBee bee = TestUtilities.createUnspawnedTestBee(helper);

        BlockPos absolutePos = helper.absolutePos(relativePos);

        bee.setPos(absolutePos.getX() + 0.5D, absolutePos.getY() + 0.5D, absolutePos.getZ() + 0.5D);

        if (!helper.getLevel().addFreshEntity(bee)) {
            throw new IllegalStateException("Failed to spawn courier for GameTest");
        }

        return bee;
    }

    public static void registerCourier(GameTestHelper helper, ColonyControllerBlockEntity controller, ResourcefulBee bee) {
        helper.assertTrue(controller.registerCourier(bee), "Failed to register courier");
    }

    public static void assignCourier(GameTestHelper helper, ColonyControllerBlockEntity controller, BlockPos controllerRelativePos, ResourcefulBee bee, CourierRoute route) {
        CourierAssignment assignment = new CourierAssignment(controller.getColonyId(), route.id());

        helper.assertTrue(bee.assignCourierRoute(assignment, helper.absolutePos(controllerRelativePos)), "Failed to assign courier route");
    }

    public static void addRoute(GameTestHelper helper, ColonyControllerBlockEntity controller, CourierRoute route) {
        helper.assertTrue(controller.addRoute(route), "Failed to register courier route");
    }
}
