
package com.teamresourceful.resourcefulbees_test.entities;

import com.teamresourceful.resourcefulbees.common.blockentities.ColonyControllerBlockEntity;
import com.teamresourceful.resourcefulbees.common.entities.entity.ResourcefulBee;
import com.teamresourceful.resourcefulbees.common.registries.minecraft.ModBlocks;
import com.teamresourceful.resourcefulbees_test.util.TestUtilities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.UUID;

public class CourierRecruitmentGameTests {

    private static final BlockPos CONTROLLER_POS = new BlockPos(2, 2, 2);

    private static ColonyControllerBlockEntity createController(GameTestHelper helper) {
        return TestUtilities.createController(helper, CONTROLLER_POS);
    }

    public static void controllerAutomaticallyRecruitsCourier(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);
        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        bee.setNoAi(true);

        helper.assertTrue(!bee.isColonyMember(), "Bee should initially be unregistered");

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(controller.isCourierRegistered(bee.getUUID()), "Expected controller=" + controller.getBlockPos() + ", actual controller=" + bee.getColonyControllerPos() + ", colony=" + bee.getColonyId() + ", beeAlive=" + bee.isAlive());
            helper.assertTrue(bee.belongsToColony(controller.getColonyId()), "Bee membership does not match controller");
            helper.assertTrue(helper.absolutePos(CONTROLLER_POS).equals(bee.getColonyControllerPos()), "Bee has incorrect colony controller position");

            helper.succeed();
        });
    }

    public static void controllerRecruitsMultipleCouriers(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);

        ResourcefulBee nearBee = TestUtilities.createSpawnedTestBee(helper);
        ResourcefulBee farBee = TestUtilities.createSpawnedTestBee(helper);

        BlockPos controllerPos = helper.absolutePos(CONTROLLER_POS);

        nearBee.setPos(controllerPos.getX() + 2.5, controllerPos.getY() + 1.5, controllerPos.getZ() + 0.5);

        farBee.setPos(controllerPos.getX() + 10.5, controllerPos.getY() + 1.5, controllerPos.getZ() + 0.5);

        nearBee.setNoAi(true);
        farBee.setNoAi(true);

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(controller.isCourierRegistered(nearBee.getUUID()), "Near courier was not recruited");
            helper.assertTrue(controller.isCourierRegistered(farBee.getUUID()), "Far courier was not recruited");
            helper.assertTrue(controller.getRegisteredCouriers().size() == 2, "Expected exactly two registered couriers");

            helper.succeed();
        });
    }

    public static void controllerDoesNotRecruitOutsideRadius(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        BlockPos controllerPos = helper.absolutePos(CONTROLLER_POS);
        int radius = controller.getOperatingRadius();

        // Position the bee one block beyond the operating radius.
        bee.setPos(controllerPos.getX() + radius + 1.5D, controllerPos.getY() + 0.5D, controllerPos.getZ() + 0.5D);

        bee.setNoAi(true);

        helper.assertTrue(!controller.isWithinRange(bee.blockPosition()), "Bee must start outside the operating radius");
        helper.assertTrue(!bee.isColonyMember(), "Bee must initially have no colony membership");
        helper.assertTrue(!controller.isCourierRegistered(bee.getUUID()), "Bee must initially be absent from controller registry");

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(bee.isAlive(), "Out-of-range courier died during recruitment test");
            helper.assertTrue(!controller.isWithinRange(bee.blockPosition()), "Bee unexpectedly entered recruitment radius");
            helper.assertTrue(!bee.isColonyMember(), "Controller recruited bee outside operating radius");
            helper.assertTrue(!controller.isCourierRegistered(bee.getUUID()), "Out-of-range bee appeared in courier registry");
            helper.assertTrue(controller.getRegisteredCouriers().isEmpty(), "Controller unexpectedly registered a courier");

            helper.succeed();
        });
    }

    public static void controllerAutomaticRecruitmentDoesNotAssignRoute(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);
        bee.setNoAi(true);

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(controller.isCourierRegistered(bee.getUUID()), "Automatic recruitment failed");
            helper.assertTrue(!bee.getCourierDelivery().isAssigned(), "Recruitment unexpectedly assigned a route");
            helper.assertTrue(bee.getAssignedCourierRoute() == null, "Unassigned bee resolved a route");

            helper.succeed();
        });
    }

    public static void controllerDoesNotStealCourier(GameTestHelper helper) {
        ColonyControllerBlockEntity controllerA = createController(helper);

        BlockPos secondPos = new BlockPos(6, 2, 6);
        helper.setBlock(secondPos, ModBlocks.COLONY_CONTROLLER.get());

        ColonyControllerBlockEntity controllerB = helper.getBlockEntity(secondPos, ColonyControllerBlockEntity.class);

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);
        bee.setNoAi(true);

        helper.assertTrue(controllerA.registerCourier(bee), "Initial registration failed");

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(controllerA.isCourierRegistered(bee.getUUID()), "Original controller lost courier");
            helper.assertTrue(!controllerB.isCourierRegistered(bee.getUUID()), "Second controller stole courier");
            helper.assertTrue(bee.belongsToColony(controllerA.getColonyId()), "Bee ownership changed");

            helper.succeed();
        });
    }

    public static void controllerRecruitmentPreservesExistingMembership(GameTestHelper helper) {
        ColonyControllerBlockEntity controller = createController(helper);

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);
        bee.setNoAi(true);

        helper.assertTrue(controller.registerCourier(bee), "Manual registration failed");

        UUID originalColonyId = bee.getColonyId();
        BlockPos originalControllerPos = bee.getColonyControllerPos();

        helper.runAfterDelay(220, () -> {
            helper.assertTrue(controller.isCourierRegistered(bee.getUUID()), "Registered courier disappeared");
            helper.assertTrue(controller.getRegisteredCouriers().size() == 1, "Recruitment duplicated registered courier");
            helper.assertTrue(originalColonyId.equals(bee.getColonyId()) && originalControllerPos.equals(bee.getColonyControllerPos()), "Recruitment modified existing membership");

            helper.succeed();
        });
    }

    public static void controllerRecruitmentFirstClaimWins(GameTestHelper helper) {
        ColonyControllerBlockEntity controllerA = createController(helper);

        BlockPos secondPos = new BlockPos(6, 2, 6);
        helper.setBlock(secondPos, ModBlocks.COLONY_CONTROLLER.get());

        ColonyControllerBlockEntity controllerB = helper.getBlockEntity(secondPos, ColonyControllerBlockEntity.class);

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        BlockPos beePos = helper.absolutePos(new BlockPos(4, 3, 4));

        bee.setPos(beePos.getX() + 0.5, beePos.getY() + 0.5, beePos.getZ() + 0.5);

        bee.setNoAi(true);

        helper.runAfterDelay(120, () -> {
            boolean ownedByA = controllerA.isCourierRegistered(bee.getUUID());

            boolean ownedByB = controllerB.isCourierRegistered(bee.getUUID());

            helper.assertTrue(ownedByA != ownedByB, "Exactly one controller must own the courier");

            UUID expectedColonyId = ownedByA ? controllerA.getColonyId() : controllerB.getColonyId();

            helper.assertTrue(bee.belongsToColony(expectedColonyId), "Bee membership does not match owning controller");
            helper.assertTrue(controllerA.getRegisteredCouriers().size() + controllerB.getRegisteredCouriers().size() == 1, "Courier was registered more than once");

            helper.succeed();
        });
    }

    // Move the four existing recruitment tests here.
}
