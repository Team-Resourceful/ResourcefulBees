
package com.teamresourceful.resourcefulbees_test.entities;

import com.teamresourceful.resourcefulbees.common.blockentities.ColonyControllerBlockEntity;
import com.teamresourceful.resourcefulbees.common.entities.entity.ResourcefulBee;
import com.teamresourceful.resourcefulbees.common.registries.minecraft.ModBlocks;
import com.teamresourceful.resourcefulbees_test.util.TestUtilities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.UUID;

public class CourierMembershipGameTests {

    private static final BlockPos CONTROLLER_POS = new BlockPos(2, 2, 2);

    private static ColonyControllerBlockEntity createController(GameTestHelper helper) {
        return TestUtilities.createController(helper, CONTROLLER_POS);
    }

    public static void courierCanJoinColony(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        helper.assertTrue(!bee.isColonyMember(), "New courier should not automatically belong to a colony");
        helper.assertTrue(bee.joinColony(controller.getColonyId(), helper.absolutePos(CONTROLLER_POS)), "Eligible courier should join colony");
        helper.assertTrue(bee.isColonyMember() && bee.belongsToColony(controller.getColonyId()) && helper.absolutePos(CONTROLLER_POS).equals(bee.getColonyControllerPos()), "Courier membership was not established correctly");

        helper.succeed();
    }

    public static void courierCannotJoinAnotherColony(GameTestHelper helper) {
        ColonyControllerBlockEntity controllerA = createController(helper);

        BlockPos secondPos = new BlockPos(6, 2, 6);
        helper.setBlock(secondPos, ModBlocks.COLONY_CONTROLLER.get());

        ColonyControllerBlockEntity controllerB = helper.getBlockEntity(secondPos, ColonyControllerBlockEntity.class);

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        helper.assertTrue(!controllerA.getColonyId().equals(controllerB.getColonyId()), "Test controllers must have different colony IDs");
        helper.assertTrue(bee.joinColony(controllerA.getColonyId(), helper.absolutePos(CONTROLLER_POS)), "Initial registration failed");
        helper.assertTrue(!bee.joinColony(controllerB.getColonyId(), helper.absolutePos(secondPos)), "Courier joined a second colony");
        helper.assertTrue(bee.belongsToColony(controllerA.getColonyId()) && helper.absolutePos(CONTROLLER_POS).equals(bee.getColonyControllerPos()), "Rejected registration changed colony membership");

        helper.succeed();
    }

    public static void courierCanRejoinSameColony(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        BlockPos controllerPos = helper.absolutePos(CONTROLLER_POS);

        helper.assertTrue(bee.joinColony(controller.getColonyId(), controllerPos), "Initial registration failed");
        helper.assertTrue(bee.joinColony(controller.getColonyId(), controllerPos), "Repeated registration should succeed");
        helper.assertTrue(bee.belongsToColony(controller.getColonyId()) && controllerPos.equals(bee.getColonyControllerPos()), "Repeated registration changed membership");

        helper.succeed();
    }

    public static void courierCanLeaveColony(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        helper.assertTrue(bee.joinColony(controller.getColonyId(), helper.absolutePos(CONTROLLER_POS)), "Initial registration failed");
        helper.assertTrue(bee.leaveColony(controller.getColonyId()), "Courier could not leave colony");
        helper.assertTrue(!bee.isColonyMember() && bee.getColonyId() == null && bee.getColonyControllerPos() == null, "Colony membership was not cleared");

        helper.succeed();
    }

    public static void courierCannotLeaveWrongColony(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        UUID wrongColonyId = UUID.randomUUID();

        helper.assertTrue(bee.joinColony(controller.getColonyId(), helper.absolutePos(CONTROLLER_POS)), "Initial registration failed");
        helper.assertTrue(!bee.leaveColony(wrongColonyId), "Courier left using an incorrect colony ID");
        helper.assertTrue(bee.belongsToColony(controller.getColonyId()), "Rejected removal changed membership");

        helper.succeed();
    }

    public static void controllerRegistersCourier(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        helper.assertTrue(controller.registerCourier(bee), "Controller failed to register eligible courier");
        helper.assertTrue(controller.isCourierRegistered(bee.getUUID()), "Controller registry does not contain courier");
        helper.assertTrue(controller.getRegisteredCouriers().size() == 1, "Controller registry should contain exactly one courier");
        helper.assertTrue(bee.belongsToColony(controller.getColonyId()) && helper.absolutePos(CONTROLLER_POS).equals(bee.getColonyControllerPos()), "Bee-side membership does not match controller");

        helper.succeed();
    }

    public static void controllerRejectsDuplicateRegistration(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        helper.assertTrue(controller.registerCourier(bee), "Initial registration failed");
        helper.assertTrue(controller.registerCourier(bee), "Repeated registration should be idempotent");
        helper.assertTrue(controller.getRegisteredCouriers().size() == 1 && controller.isCourierRegistered(bee.getUUID()), "Repeated registration duplicated courier");
        helper.assertTrue(bee.belongsToColony(controller.getColonyId()), "Repeated registration changed bee membership");

        helper.succeed();
    }

    public static void controllerRejectsForeignCourier(GameTestHelper helper) {
        ColonyControllerBlockEntity controllerA = createController(helper);

        BlockPos secondPos = new BlockPos(6, 2, 6);
        helper.setBlock(secondPos, ModBlocks.COLONY_CONTROLLER.get());

        ColonyControllerBlockEntity controllerB = helper.getBlockEntity(secondPos, ColonyControllerBlockEntity.class);

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        helper.assertTrue(!controllerA.getColonyId().equals(controllerB.getColonyId()), "Controllers must have different colony IDs");
        helper.assertTrue(controllerA.registerCourier(bee), "Initial registration failed");
        helper.assertTrue(!controllerB.registerCourier(bee), "Second controller stole registered courier");
        helper.assertTrue(controllerA.isCourierRegistered(bee.getUUID()) && !controllerB.isCourierRegistered(bee.getUUID()) && bee.belongsToColony(controllerA.getColonyId()), "Foreign registration modified ownership");

        helper.succeed();
    }

    public static void controllerUnregistersCourier(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        helper.assertTrue(controller.registerCourier(bee), "Registration failed");
        helper.assertTrue(controller.unregisterCourier(bee), "Controller failed to unregister courier");
        helper.assertTrue(!controller.isCourierRegistered(bee.getUUID()) && controller.getRegisteredCouriers().isEmpty(), "Controller retained removed courier");
        helper.assertTrue(!bee.isColonyMember() && bee.getColonyId() == null && bee.getColonyControllerPos() == null, "Bee membership was not cleared");

        helper.succeed();
    }

    public static void controllerRejectsWrongUnregistration(GameTestHelper helper) {
        ColonyControllerBlockEntity controllerA = createController(helper);

        BlockPos secondPos = new BlockPos(6, 2, 6);
        helper.setBlock(secondPos, ModBlocks.COLONY_CONTROLLER.get());

        ColonyControllerBlockEntity controllerB = helper.getBlockEntity(secondPos, ColonyControllerBlockEntity.class);

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        helper.assertTrue(controllerA.registerCourier(bee), "Initial registration failed");
        helper.assertTrue(!controllerB.unregisterCourier(bee), "Unrelated controller removed courier");
        helper.assertTrue(controllerA.isCourierRegistered(bee.getUUID()) && controllerB.getRegisteredCouriers().isEmpty() && bee.belongsToColony(controllerA.getColonyId()), "Rejected removal changed membership");

        helper.succeed();
    }

    public static void controllerRegistryIsReadOnly(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        helper.assertTrue(controller.registerCourier(bee), "Registration failed");

        boolean rejected = false;

        try {
            controller.getRegisteredCouriers().clear();
        } catch (UnsupportedOperationException expected) {
            rejected = true;
        }

        helper.assertTrue(rejected, "Controller registry allowed external mutation");
        helper.assertTrue(controller.getRegisteredCouriers().size() == 1 && controller.isCourierRegistered(bee.getUUID()), "Read-only access changed registry");

        helper.succeed();
    }

    public static void controllerRegistrySurvivesReload(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        UUID colonyId = controller.getColonyId();
        UUID beeId = bee.getUUID();

        helper.assertTrue(controller.registerCourier(bee), "Registration failed");

        ServerLevel level = helper.getLevel();

        CompoundTag savedData = controller.saveWithFullMetadata(level.registryAccess());

        BlockEntity restoredEntity = BlockEntity.loadStatic(controller.getBlockPos(), controller.getBlockState(), savedData, level.registryAccess());

        if (!(restoredEntity instanceof ColonyControllerBlockEntity restored)) {
            helper.fail("Restored block entity is not a colony controller");
            return;
        }

        helper.assertTrue(restored != controller, "Controller was not reconstructed");
        helper.assertTrue(restored.getColonyId().equals(colonyId), "Colony identity was not restored");
        helper.assertTrue(restored.isCourierRegistered(beeId) && restored.getRegisteredCouriers().size() == 1, "Registered courier UUID was not restored");
        helper.assertTrue(bee.belongsToColony(restored.getColonyId()), "Restored controller and bee membership disagree");

        helper.succeed();
    }
}
