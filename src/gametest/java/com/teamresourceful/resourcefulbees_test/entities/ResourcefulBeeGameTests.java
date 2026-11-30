package com.teamresourceful.resourcefulbees_test.entities;

import com.teamresourceful.resourcefulbees.common.blockentities.ColonyControllerBlockEntity;
import com.teamresourceful.resourcefulbees.common.entities.entity.ResourcefulBee;
import com.teamresourceful.resourcefulbees.common.lib.constants.ModConstants;
import com.teamresourceful.resourcefulbees.common.logistics.*;
import com.teamresourceful.resourcefulbees.common.logistics.courier.CourierState;
import com.teamresourceful.resourcefulbees_test.util.CourierTestFixtures;
import com.teamresourceful.resourcefulbees_test.util.TestUtilities;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public class ResourcefulBeeGameTests {

    private static final BlockPos CONTROLLER_POS = new BlockPos(2, 2, 2);
    private static final BlockPos SOURCE_POS = new BlockPos(4, 2, 2);
    private static final BlockPos DESTINATION_POS = new BlockPos(12, 2, 2);
    private static final BlockPos BEE_START_POS = new BlockPos(8, 3, 6);

    private record CourierFixture(ColonyControllerBlockEntity controller, ChestBlockEntity source,
                                  ChestBlockEntity destination) {
    }


    private static CourierFixture createFixture(GameTestHelper helper) {
        return new CourierFixture(TestUtilities.createController(helper, CONTROLLER_POS), TestUtilities.createChest(helper, SOURCE_POS), TestUtilities.createChest(helper, DESTINATION_POS));
    }


    private static CourierRoute createRoute(GameTestHelper helper, BlockPos sourcePos, BlockPos destinationPos) {
        return createRoute(helper, sourcePos, destinationPos, CourierRouteExecutionMode.COURIER);
    }

    private static CourierRoute createRoute(GameTestHelper helper, BlockPos sourcePos, BlockPos destinationPos, CourierRouteExecutionMode executionMode) {
        return CourierTestFixtures.createRoute(helper, UUID.randomUUID(), sourcePos, destinationPos, CourierResourceType.ITEM, executionMode, 0);
    }


    private static void positionCourier(ResourcefulBee bee, BlockPos start, double x, double z) {
        bee.setPos(start.getX() + x, start.getY() + 0.5, start.getZ() + z);
        bee.setNoAi(false);
    }

    public static void courierPhysicalDelivery(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);
        ColonyControllerBlockEntity controller = fixture.controller();
        ChestBlockEntity source = fixture.source();
        ChestBlockEntity destination = fixture.destination();

        source.clearContent();
        destination.clearContent();

        source.setItem(0, new ItemStack(Items.IRON_INGOT, 16));

        CourierRoute route = createRoute(helper, SOURCE_POS, DESTINATION_POS, CourierRouteExecutionMode.COURIER);

        if (!controller.addRoute(route)) {
            helper.fail("Could not register courier route");
            return;
        }

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);
        BlockPos start = helper.absolutePos(BEE_START_POS);

        positionCourier(bee, start, 0.5D, 0.5D);

        CourierTestFixtures.registerCourier(helper, controller, bee);

        helper.assertTrue(controller.isCourierRegistered(bee.getUUID()), "Courier is not registered");
        helper.assertTrue(bee.belongsToColony(controller.getColonyId()), "Courier colony ID mismatch");
        helper.assertTrue(helper.absolutePos(CONTROLLER_POS).equals(bee.getColonyControllerPos()), "Courier controller position mismatch");
        helper.assertTrue(controller.getRoutes().containsKey(route.id()), "Courier route is missing");
        helper.assertTrue(route.executionMode() == CourierRouteExecutionMode.COURIER, "Courier route has incorrect execution mode");
        helper.assertTrue(!bee.getCourierDelivery().isAssigned(), "Courier already has an assignment");

        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER_POS, bee, route);


        final Vec3 initialPosition = bee.position();

        final boolean[] observedPickup = {false};
        final boolean[] observedMovement = {false};
        final boolean[] observedDestinationTravel = {false};

        final int[] ticks = {0};

        helper.onEachTick(() -> {
            if (ticks[0] % 100 == 0) {
                ModConstants.LOGGER.debug("Courier tick={} state={} " + "noAI={} alive={} " + "navigationDone={} " + "beePos={} sourcePos={} " + "distanceToSource={}", ticks[0], bee.getCourierState(), bee.isNoAi(), bee.isAlive(), bee.getNavigation().isDone(), bee.blockPosition(), route.source().pos(), Math.sqrt(bee.distanceToSqr(Vec3.atCenterOf(route.source().pos()))));
            }

            ticks[0]++;

            if (!bee.isAlive()) {
                helper.fail("Courier bee died during delivery");
                return;
            }

            int sourceCount = countIron(source);
            int destinationCount = countIron(destination);
            int cargoCount = bee.getCourierCargo().getAmountAsInt(0);

            int total = sourceCount + destinationCount + cargoCount;

            if (total != 16) {
                helper.fail("Item conservation failed at tick " + ticks[0] + ": source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount);
                return;
            }

            if (bee.position().distanceToSqr(initialPosition) > 4.0D) {
                observedMovement[0] = true;
            }

            if (cargoCount > 0) {
                observedPickup[0] = true;
            }

            if (bee.getCourierState() == CourierState.TRAVELING_TO_DESTINATION) {
                observedDestinationTravel[0] = true;
            }

            if (destinationCount == 16 && sourceCount == 0 && cargoCount == 0 && bee.getCourierState() == CourierState.RETURNING) {

                if (!observedPickup[0]) {
                    helper.fail("Delivery completed without observed pickup");
                    return;
                }

                if (!observedMovement[0]) {
                    helper.fail("Delivery completed without observed bee movement");
                    return;
                }

                if (!observedDestinationTravel[0]) {
                    helper.fail("Delivery completed without destination travel state");
                    return;
                }

                helper.succeed();
                return;
            }

            if (ticks[0] >= 600) {
                helper.fail("Courier delivery timed out: state=" + bee.getCourierState() + ", source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount + ", beePos=" + bee.blockPosition() + ", moved=" + observedMovement[0] + ", pickup=" + observedPickup[0] + ", destinationTravel=" + observedDestinationTravel[0]);
            }
        });

    }


    private static int countIron(ChestBlockEntity chest) {
        return TestUtilities.countItems(chest, Items.IRON_INGOT);
    }


    public static void courierMultipleTrips(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);
        ColonyControllerBlockEntity controller = fixture.controller();
        ChestBlockEntity source = fixture.source();
        ChestBlockEntity destination = fixture.destination();
        source.clearContent();
        destination.clearContent();

        source.setItem(0, new ItemStack(Items.IRON_INGOT, 32));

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
        final int[] pickups = {0};
        final int[] deliveries = {0};

        final boolean[] previousCargoEmpty = {true};
        final boolean[] observedReturn = {false};
        final boolean[] observedSecondSourceArrival = {false};

        final Vec3 destinationCenter = Vec3.atCenterOf(route.destination().pos());

        final Vec3 sourceCenter = Vec3.atCenterOf(route.source().pos());

        helper.onEachTick(() -> {
            ticks[0]++;

            if (!bee.isAlive()) {
                helper.fail("Courier bee died");
                return;
            }

            int sourceCount = countIron(source);
            int destinationCount = countIron(destination);
            int cargoCount = bee.getCourierCargo().getAmountAsInt(0);

            CourierState state = bee.getCourierState();

            // All 32 items must remain accounted for.
            if (sourceCount + cargoCount + destinationCount != 32) {
                helper.fail("Item conservation failed at tick " + ticks[0] + ": source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount);
                return;
            }

            if (cargoCount < 0 || cargoCount > 16) {
                helper.fail("Invalid cargo amount: " + cargoCount);
                return;
            }

            // Detect each transition from empty to loaded cargo.
            if (previousCargoEmpty[0] && cargoCount > 0) {
                pickups[0]++;
            }

            previousCargoEmpty[0] = cargoCount == 0;

            // Detect completed deliveries by destination count.
            if (destinationCount >= 16 && deliveries[0] == 0) {
                deliveries[0] = 1;
            }

            if (destinationCount == 32 && deliveries[0] == 1) {
                deliveries[0] = 2;
            }

            // Verify the return phase after the first delivery.
            if (deliveries[0] == 1 && state == CourierState.RETURNING) {
                observedReturn[0] = true;
            }

            // Require the bee to physically approach the source
            // again after the first delivery.
            if (observedReturn[0] && pickups[0] == 1 && bee.position().distanceToSqr(sourceCenter) <= 4.0D) {
                observedSecondSourceArrival[0] = true;
            }

            // Success requires two observed cargo loads,
            // two deliveries, and a genuine return to source.
            if (sourceCount == 0 && destinationCount == 32 && cargoCount == 0 && pickups[0] == 2 && deliveries[0] == 2 && observedReturn[0] && observedSecondSourceArrival[0]) {

                helper.succeed();
                return;
            }

            if (ticks[0] >= 1200) {
                helper.fail("Multiple trips timed out: state=" + state + ", source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount + ", pickups=" + pickups[0] + ", deliveries=" + deliveries[0] + ", returned=" + observedReturn[0] + ", secondSourceArrival=" + observedSecondSourceArrival[0] + ", beePos=" + bee.blockPosition() + ", destinationDistance=" + Math.sqrt(bee.position().distanceToSqr(destinationCenter)));
            }
        });
    }

    public static void courierDestinationFull(GameTestHelper helper) {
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

        final boolean[] destinationBlocked = {false};
        final boolean[] observedBlockedState = {false};
        final boolean[] destinationRestored = {false};
        final boolean[] observedRecovery = {false};

        final int[] blockedTicks = {0};

        helper.onEachTick(() -> {
            ticks[0]++;

            if (!bee.isAlive()) {
                helper.fail("Courier bee died");
                return;
            }

            int sourceCount = countIron(source);
            int cargoCount = bee.getCourierCargo().getAmountAsInt(0);
            int destinationIron = countIron(destination);

            CourierState state = bee.getCourierState();

            if (destinationBlocked[0] && ticks[0] % 20 == 0) {

                double distance = Math.sqrt(bee.position().distanceToSqr(Vec3.atCenterOf(route.destination().pos())));

                ModConstants.LOGGER.info("Courier destination-full: tick={} " + "state={} distance={} " + "navigationDone={} cargo={}", ticks[0], state, distance, bee.getNavigation().isDone(), cargoCount);
            }

            // Count iron separately from the temporary
            // cobblestone used to block the destination.
            if (sourceCount + cargoCount + destinationIron != 16) {
                helper.fail("Iron conservation failed at tick " + ticks[0] + ": source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationIron);
                return;
            }

            if (cargoCount < 0 || cargoCount > 16) {
                helper.fail("Invalid courier cargo: " + cargoCount);
                return;
            }

            // Phase 1: Wait until the bee has picked up
            // all 16 iron ingots, then fill the destination.
            if (!destinationBlocked[0] && cargoCount == 16) {
                if (sourceCount != 0 || destinationIron != 0) {
                    helper.fail("Unexpected inventory after pickup");
                    return;
                }

                for (int slot = 0; slot < destination.getContainerSize(); slot++) {
                    destination.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
                }

                destination.setChanged();
                destinationBlocked[0] = true;

                return;
            }

            // Phase 2: The full destination must not accept iron.
            if (destinationBlocked[0] && !destinationRestored[0]) {
                blockedTicks[0]++;

                if (cargoCount != 16 || sourceCount != 0 || destinationIron != 0) {
                    helper.fail("Cargo changed while destination was full: " + "source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationIron);
                    return;
                }

                if (state == CourierState.BLOCKED) {
                    observedBlockedState[0] = true;
                }

                // Give the courier time to reach the
                // destination and attempt delivery.
                if (state == CourierState.DELIVERING || state == CourierState.BLOCKED) {
                    blockedTicks[0]++;
                }

                if (blockedTicks[0] >= 100) {
                    if (!observedBlockedState[0]) {
                        helper.fail("Courier did not enter BLOCKED state: " + "state=" + state + ", beePos=" + bee.blockPosition());
                        return;
                    }

                    destination.clearContent();
                    destination.setChanged();

                    destinationRestored[0] = true;
                }

                return;
            }

            // Phase 3: Observe recovery after space returns.
            if (destinationRestored[0]) {
                if (state != CourierState.BLOCKED) {
                    observedRecovery[0] = true;
                }

                if (sourceCount == 0 && cargoCount == 0 && destinationIron == 16) {

                    if (!observedBlockedState[0]) {
                        helper.fail("BLOCKED state was never observed");
                        return;
                    }

                    if (!observedRecovery[0]) {
                        helper.fail("Recovery state was never observed");
                        return;
                    }

                    helper.succeed();
                    return;
                }
            }

            if (ticks[0] >= 1200) {
                helper.fail("Destination-full test timed out: " + "state=" + state + ", source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationIron + ", blocked=" + destinationBlocked[0] + ", sawBlocked=" + observedBlockedState[0] + ", restored=" + destinationRestored[0] + ", recovered=" + observedRecovery[0] + ", beePos=" + bee.blockPosition());
            }
        });
    }


    public static void courierRouteRemovedWithCargo(GameTestHelper helper) {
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
        final boolean[] attemptedRemoval = {false};
        final boolean[] finished = {false};

        helper.onEachTick(() -> {
            if (finished[0]) return;

            ticks[0]++;

            if (!bee.isAlive()) {
                finished[0] = true;
                helper.fail("Courier died during delivery");
                return;
            }

            int sourceCount = countIron(source);
            int cargoCount = bee.getCourierCargo().getAmountAsInt(0);
            int destinationCount = countIron(destination);

            if (sourceCount + cargoCount + destinationCount != 16) {
                finished[0] = true;
                helper.fail("Item conservation failure: source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount);
                return;
            }

            if (!attemptedRemoval[0] && cargoCount == 16) {
                attemptedRemoval[0] = true;

                helper.assertTrue(!controller.removeRoute(route.id()), "Controller allowed removal during active delivery");

                helper.assertTrue(controller.getRoutes().containsKey(route.id()), "Rejected removal deleted the route");

                helper.assertTrue(!bee.hasInvalidCourierAssignment(), "Rejected removal invalidated assignment");

                helper.assertTrue(bee.getCourierCargo().getAmountAsInt(0) == 16, "Rejected removal modified cargo");

                return;
            }

            if (attemptedRemoval[0] && sourceCount == 0 && cargoCount == 0 && destinationCount == 16) {

                helper.assertTrue(controller.getRoutes().containsKey(route.id()), "Route disappeared after delivery");

                helper.assertTrue(bee.belongsToColony(controller.getColonyId()) && controller.isCourierRegistered(bee.getUUID()), "Courier lost colony membership");

                finished[0] = true;
                helper.succeed();
                return;
            }

            if (ticks[0] >= 1200) {
                finished[0] = true;
                helper.fail("Route removal protection timed out: state=" + bee.getCourierState() + ", removalAttempted=" + attemptedRemoval[0] + ", source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount);
            }
        });
    }


    public static void courierDeathDropsCargo(GameTestHelper helper) {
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
        final int[] deathTicks = {0};

        final boolean[] killed = {false};
        final boolean[] completed = {false};

        helper.onEachTick(() -> {
            if (completed[0]) {
                return;
            }

            ticks[0]++;

            int sourceCount = countIron(source);
            int destinationCount = countIron(destination);
            int cargoCount = TestUtilities.countIronCargo(bee);

            int droppedCount = countDroppedIron(helper, bee.position());

            // Phase 1: Wait until all items are onboard.
            if (!killed[0]) {
                if (sourceCount + cargoCount + destinationCount + droppedCount != 16) {
                    helper.fail("Item conservation failed before death: " + "source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount + ", dropped=" + droppedCount);
                    completed[0] = true;
                    return;
                }

                if (sourceCount == 0 && cargoCount == 16 && destinationCount == 0) {

                    // Kill through the normal damage/death path.
                    // Do NOT call discard(), because it bypasses
                    // death loot handling.
                    bee.hurtServer(helper.getLevel(), bee.damageSources().genericKill(), Float.MAX_VALUE);

                    killed[0] = true;
                    return;
                }

                if (ticks[0] >= 600) {
                    helper.fail("Courier did not pick up cargo before timeout: " + "source=" + sourceCount + ", cargo=" + cargoCount + ", state=" + bee.getCourierState());
                    completed[0] = true;
                }

                return;
            }

            // Phase 2: Observe the dropped items.
            deathTicks[0]++;

            sourceCount = countIron(source);
            destinationCount = countIron(destination);
            cargoCount = TestUtilities.countIronCargo(bee);

            droppedCount = countDroppedIron(helper, bee.position());

            if (sourceCount + cargoCount + destinationCount + droppedCount != 16) {
                helper.fail("Item conservation failed after death: " + "source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount + ", dropped=" + droppedCount);
                completed[0] = true;
                return;
            }

            if (bee.isAlive()) {
                if (deathTicks[0] >= 40) {
                    helper.fail("Courier survived lethal damage");
                    completed[0] = true;
                }
                return;
            }

            if (sourceCount == 0 && destinationCount == 0 && cargoCount == 0 && droppedCount == 16) {

                completed[0] = true;
                helper.succeed();
                return;
            }

            if (deathTicks[0] >= 40) {
                helper.fail("Courier death cargo recovery failed: " + "source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount + ", dropped=" + droppedCount);
                completed[0] = true;
            }
        });
    }

    private static int countDroppedIron(GameTestHelper helper, Vec3 center) {
        AABB bounds = new AABB(center.x - 8.0, center.y - 8.0, center.z - 8.0, center.x + 8.0, center.y + 8.0, center.z + 8.0);

        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, bounds, entity -> entity.isAlive() && entity.getItem().is(Items.IRON_INGOT)).stream().mapToInt(entity -> entity.getItem().getCount()).sum();
    }


    public static void courierMultipleBeesSameRoute(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);
        ColonyControllerBlockEntity controller = fixture.controller();
        ChestBlockEntity source = fixture.source();
        ChestBlockEntity destination = fixture.destination();

        source.clearContent();
        destination.clearContent();

        source.setItem(0, new ItemStack(Items.IRON_INGOT, 32));

        CourierRoute route = createRoute(helper, SOURCE_POS, DESTINATION_POS);

        if (!controller.addRoute(route)) {
            helper.fail("Could not register courier route");
            return;
        }


        ResourcefulBee beeA = TestUtilities.createSpawnedTestBee(helper);
        ResourcefulBee beeB = TestUtilities.createSpawnedTestBee(helper);

        BlockPos start = helper.absolutePos(BEE_START_POS);

        positionCourier(beeA, start, 0.5D, 0.5D);
        positionCourier(beeB, start, -0.5D, -0.5D);

        CourierTestFixtures.registerCourier(helper, controller, beeA);
        CourierTestFixtures.registerCourier(helper, controller, beeB);

        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER_POS, beeA, route);
        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER_POS, beeB, route);


        final int[] ticks = {0};
        final boolean[] completed = {false};
        final boolean[] beeACarriedCargo = {false};
        final boolean[] beeBCarriedCargo = {false};

        helper.onEachTick(() -> {
            if (completed[0]) {
                return;
            }

            ticks[0]++;

            if (!beeA.isAlive() || !beeB.isAlive()) {
                completed[0] = true;
                helper.fail("A courier died during shared-route delivery");
                return;
            }

            int sourceCount = countIron(source);
            int destinationCount = countIron(destination);

            int cargoA = TestUtilities.countIronCargo(beeA);
            int cargoB = TestUtilities.countIronCargo(beeB);

            if (cargoA > 0) {
                beeACarriedCargo[0] = true;
            }

            if (cargoB > 0) {
                beeBCarriedCargo[0] = true;
            }

            // Each courier has a maximum capacity of 16.
            if (cargoA < 0 || cargoA > 16 || cargoB < 0 || cargoB > 16) {
                completed[0] = true;
                helper.fail("Courier cargo capacity violated: " + "A=" + cargoA + ", B=" + cargoB);
                return;
            }

            // Item conservation must hold on every tick.
            int total = sourceCount + destinationCount + cargoA + cargoB;

            if (total != 32) {
                completed[0] = true;
                helper.fail("Item conservation failed: " + "source=" + sourceCount + ", destination=" + destinationCount + ", cargoA=" + cargoA + ", cargoB=" + cargoB + ", total=" + total);
                return;
            }

            // Both bees must have participated.
            if (sourceCount == 0 && destinationCount == 32 && cargoA == 0 && cargoB == 0) {

                if (!beeACarriedCargo[0]) {
                    completed[0] = true;
                    helper.fail("Courier A never collected cargo");
                    return;
                }

                if (!beeBCarriedCargo[0]) {
                    completed[0] = true;
                    helper.fail("Courier B never collected cargo");
                    return;
                }

                completed[0] = true;
                helper.succeed();
                return;
            }

            if (ticks[0] >= 1200) {
                completed[0] = true;
                helper.fail("Shared-route delivery timed out: " + "source=" + sourceCount + ", destination=" + destinationCount + ", cargoA=" + cargoA + ", cargoB=" + cargoB + ", beeACollected=" + beeACarriedCargo[0] + ", beeBCollected=" + beeBCarriedCargo[0] + ", stateA=" + beeA.getCourierState() + ", stateB=" + beeB.getCourierState());
            }
        });
    }

    public static void courierMultipleBeesLimitedSource(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);
        ColonyControllerBlockEntity controller = fixture.controller();
        ChestBlockEntity source = fixture.source();
        ChestBlockEntity destination = fixture.destination();

        source.clearContent();
        destination.clearContent();

        source.setItem(0, new ItemStack(Items.IRON_INGOT, 20));

        CourierRoute route = createRoute(helper, SOURCE_POS, DESTINATION_POS);

        if (!controller.addRoute(route)) {
            helper.fail("Could not register courier route");
            return;
        }


        ResourcefulBee beeA = TestUtilities.createSpawnedTestBee(helper);
        ResourcefulBee beeB = TestUtilities.createSpawnedTestBee(helper);

        BlockPos start = helper.absolutePos(BEE_START_POS);

        positionCourier(beeA, start, 0.5D, 0.5D);
        positionCourier(beeB, start, -0.5D, -0.5D);

        CourierTestFixtures.registerCourier(helper, controller, beeA);
        CourierTestFixtures.registerCourier(helper, controller, beeB);

        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER_POS, beeA, route);
        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER_POS, beeB, route);


        final int expectedTotal = 20;
        final int timeoutTicks = 1200;

        final int[] ticks = {0};
        final boolean[] completed = {false};

        final boolean[] beeACarriedCargo = {false};
        final boolean[] beeBCarriedCargo = {false};

        helper.onEachTick(() -> {
            if (completed[0]) {
                return;
            }

            ticks[0]++;

            if (!beeA.isAlive() || !beeB.isAlive()) {
                completed[0] = true;
                helper.fail("A courier died during limited-source delivery");
                return;
            }

            int sourceCount = countIron(source);
            int destinationCount = countIron(destination);

            int cargoA = TestUtilities.countIronCargo(beeA);
            int cargoB = TestUtilities.countIronCargo(beeB);

            if (cargoA > 0) {
                beeACarriedCargo[0] = true;
            }

            if (cargoB > 0) {
                beeBCarriedCargo[0] = true;
            }

            if (cargoA > 0 && cargoB > 0 && sourceCount == 0 && destinationCount == 0) {

                if (cargoA + cargoB != 20) {
                    completed[0] = true;
                    helper.fail("Split pickup did not conserve items: " + "cargoA=" + cargoA + ", cargoB=" + cargoB);
                    return;
                }

                if (cargoA == 16 && cargoB == 16) {
                    completed[0] = true;
                    helper.fail("Both couriers collected 16 from a 20-item source");
                    return;
                }
            }

            // Verify each courier's cargo capacity.
            if (cargoA < 0 || cargoA > 16 || cargoB < 0 || cargoB > 16) {
                completed[0] = true;
                helper.fail("Courier capacity violated: " + "cargoA=" + cargoA + ", cargoB=" + cargoB);
                return;
            }

            // Verify item conservation every tick.
            int total = sourceCount + destinationCount + cargoA + cargoB;

            if (total != expectedTotal) {
                completed[0] = true;
                helper.fail("Item conservation failed: " + "source=" + sourceCount + ", destination=" + destinationCount + ", cargoA=" + cargoA + ", cargoB=" + cargoB + ", total=" + total + ", expected=" + expectedTotal);
                return;
            }

            // Success: all 20 ingots have been delivered.
            if (sourceCount == 0 && destinationCount == expectedTotal && cargoA == 0 && cargoB == 0) {

                // Both couriers should have participated.
                if (!beeACarriedCargo[0] || !beeBCarriedCargo[0]) {
                    completed[0] = true;
                    helper.fail("Not all couriers participated: " + "beeACollected=" + beeACarriedCargo[0] + ", beeBCollected=" + beeBCarriedCargo[0]);
                    return;
                }

                completed[0] = true;
                helper.succeed();
                return;
            }

            if (ticks[0] >= timeoutTicks) {
                completed[0] = true;
                helper.fail("Limited-source delivery timed out: " + "source=" + sourceCount + ", destination=" + destinationCount + ", cargoA=" + cargoA + ", cargoB=" + cargoB + ", beeACollected=" + beeACarriedCargo[0] + ", beeBCollected=" + beeBCarriedCargo[0] + ", stateA=" + beeA.getCourierState() + ", stateB=" + beeB.getCourierState());
            }
        });
    }

    public static void courierDestinationRemovedWithCargo(GameTestHelper helper) {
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


        final int expectedTotal = 16;
        final int timeoutTicks = 1200;
        final int missingDurationTicks = 100;

        // 0 = waiting for pickup
        // 1 = destination removed
        // 2 = destination restored
        final int[] phase = {0};
        final int[] ticks = {0};
        final int[] removedAtTick = {-1};
        final boolean[] completed = {false};

        helper.onEachTick(() -> {
            if (completed[0]) {
                return;
            }

            ticks[0]++;

            if (!bee.isAlive()) {
                completed[0] = true;
                helper.fail("Courier died during destination recovery test");
                return;
            }

            int sourceCount = countIron(source);
            int cargoCount = TestUtilities.countIronCargo(bee);

            // Read the destination dynamically because its
            // block entity will be replaced during the test.
            BlockEntity blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(DESTINATION_POS));

            int destinationCount = 0;

            if (blockEntity instanceof ChestBlockEntity chest) {
                destinationCount = countIron(chest);
            }

            int total = sourceCount + cargoCount + destinationCount;

            if (total != expectedTotal) {
                completed[0] = true;
                helper.fail("Item conservation failed: " + "phase=" + phase[0] + ", source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount + ", total=" + total);
                return;
            }

            // Phase 0: Wait until the courier has collected
            // all 16 ingots, but has not delivered them.
            if (phase[0] == 0) {
                if (sourceCount == 0 && cargoCount == expectedTotal && destinationCount == 0) {

                    // Replace the destination without invoking
                    // ordinary player-breaking loot behavior.
                    helper.setBlock(DESTINATION_POS, Blocks.AIR.defaultBlockState());

                    removedAtTick[0] = ticks[0];
                    phase[0] = 1;
                }
            }

            // Phase 1: Destination is missing.
            else if (phase[0] == 1) {

                if (blockEntity instanceof ChestBlockEntity) {
                    completed[0] = true;
                    helper.fail("Destination chest unexpectedly exists");
                    return;
                }

                if (cargoCount != expectedTotal) {
                    completed[0] = true;
                    helper.fail("Courier lost cargo while destination missing: " + cargoCount);
                    return;
                }

                if (ticks[0] - removedAtTick[0] >= missingDurationTicks) {

                    helper.setBlock(DESTINATION_POS, Blocks.CHEST.defaultBlockState());

                    phase[0] = 2;
                }
            }

            // Phase 2: Destination restored.
            else if (phase[0] == 2 && sourceCount == 0 && cargoCount == 0 && destinationCount == expectedTotal) {
                completed[0] = true;
                helper.succeed();
                return;
            }


            if (ticks[0] >= timeoutTicks) {
                completed[0] = true;
                helper.fail("Destination recovery timed out: " + "phase=" + phase[0] + ", source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount + ", courierState=" + bee.getCourierState());
            }
        });
    }

    public static void courierSourceRemovedWithCargo(GameTestHelper helper) {
        CourierFixture fixture = createFixture(helper);
        BlockPos sourcePos = SOURCE_POS;
        BlockPos destinationPos = DESTINATION_POS;
        ColonyControllerBlockEntity controller = fixture.controller();
        ChestBlockEntity source = fixture.source();
        ChestBlockEntity destination = fixture.destination();

        source.clearContent();
        destination.clearContent();

        source.setItem(0, new ItemStack(Items.IRON_INGOT, 16));

        CourierRoute route = createRoute(helper, sourcePos, destinationPos);

        if (!controller.addRoute(route)) {
            helper.fail("Could not register courier route");
            return;
        }

        ResourcefulBee bee = TestUtilities.createSpawnedTestBee(helper);

        BlockPos start = helper.absolutePos(BEE_START_POS);

        positionCourier(bee, start, 0.5D, 0.5D);


        CourierTestFixtures.registerCourier(helper, controller, bee);
        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER_POS, bee, route);


        final int timeoutTicks = 1200;
        final int missingDuration = 100;

        // 0: waiting for first pickup
        // 1: source missing
        // 2: source restored, waiting for second delivery
        final int[] phase = {0};
        final int[] ticks = {0};
        final int[] removedAt = {-1};
        final boolean[] finished = {false};

        BlockState originalSourceState = helper.getBlockState(sourcePos);

        helper.onEachTick(() -> {
            if (finished[0]) return;

            ticks[0]++;

            if (!bee.isAlive()) {
                finished[0] = true;
                helper.fail("Courier died during source recovery");
                return;
            }

            // The source must be looked up dynamically.
            BlockEntity sourceEntity = helper.getLevel().getBlockEntity(helper.absolutePos(sourcePos));

            int sourceCount = 0;
            if (sourceEntity instanceof ChestBlockEntity chest) {
                sourceCount = countIron(chest);
            }

            BlockEntity destinationEntity = helper.getLevel().getBlockEntity(helper.absolutePos(destinationPos));

            if (!(destinationEntity instanceof ChestBlockEntity dest)) {
                finished[0] = true;
                helper.fail("Destination chest missing");
                return;
            }

            int destinationCount = countIron(dest);
            int cargoCount = TestUtilities.countIronCargo(bee);

            // A second batch is introduced during phase 1.
            int expectedTotal = phase[0] == 2 ? 32 : 16;

            int total = sourceCount + cargoCount + destinationCount;

            if (total != expectedTotal) {
                finished[0] = true;
                helper.fail("Source recovery conservation failure: " + "phase=" + phase[0] + ", source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount + ", expected=" + expectedTotal + ", actual=" + total);
                return;
            }

            if (cargoCount > 16) {
                finished[0] = true;
                helper.fail("Courier exceeded 16-item capacity");
                return;
            }

            // Phase 0: First pickup completed.
            if (phase[0] == 0) {
                if (sourceCount == 0 && cargoCount == 16 && destinationCount == 0) {

                    helper.setBlock(sourcePos, Blocks.AIR.defaultBlockState());

                    removedAt[0] = ticks[0];
                    phase[0] = 1;
                }
            }

            // Phase 1: Source unavailable.
            else if (phase[0] == 1) {

                if (sourceEntity != null) {
                    finished[0] = true;
                    helper.fail("Source block entity still exists");
                    return;
                }

                if (ticks[0] - removedAt[0] >= missingDuration) {
                    // First batch must have reached destination.
                    if (destinationCount != 16 || cargoCount != 0) {
                        finished[0] = true;
                        helper.fail("First batch not delivered while source missing: " + "destination=" + destinationCount + ", cargo=" + cargoCount);
                        return;
                    }

                    helper.setBlock(sourcePos, originalSourceState);

                    BlockEntity restored = helper.getLevel().getBlockEntity(helper.absolutePos(sourcePos));

                    if (!(restored instanceof ChestBlockEntity chest)) {
                        finished[0] = true;
                        helper.fail("Source restoration failed");
                        return;
                    }

                    // Introduce a second batch.
                    chest.setItem(0, new ItemStack(Items.IRON_INGOT, 16));
                    chest.setChanged();

                    phase[0] = 2;
                }
            }

            // Phase 2: Courier must collect and deliver again.
            else if (phase[0] == 2 && sourceCount == 0 && cargoCount == 0 && destinationCount == 32) {
                finished[0] = true;
                helper.succeed();
                return;
            }


            if (ticks[0] >= timeoutTicks) {
                finished[0] = true;
                helper.fail("Source recovery timed out: " + "phase=" + phase[0] + ", source=" + sourceCount + ", cargo=" + cargoCount + ", destination=" + destinationCount + ", state=" + bee.getCourierState());
            }
        });
    }

    public static void courierMultipleBeesLimitedDestination(GameTestHelper helper) {

        CourierFixture fixture = createFixture(helper);
        ColonyControllerBlockEntity controller = fixture.controller();
        ChestBlockEntity source = fixture.source();
        ChestBlockEntity destination = fixture.destination();

        source.clearContent();
        source.setItem(0, new ItemStack(Items.IRON_INGOT, 32));
        source.setChanged();

        destination.clearContent();

        for (int slot = 0; slot < destination.getContainerSize(); slot++) {
            destination.setItem(slot, new ItemStack(Items.COBBLESTONE, 64));
        }

        destination.setItem(destination.getContainerSize() - 1, new ItemStack(Items.IRON_INGOT, 56));

        destination.setChanged();

        if (countIron(source) != 32) {
            helper.fail("Invalid source setup: expected 32 iron, found " + countIron(source));
            return;
        }

        if (countIron(destination) != 56) {
            helper.fail("Invalid destination setup: expected 56 iron, found " + countIron(destination));
            return;
        }

        CourierRoute route = createRoute(helper, SOURCE_POS, DESTINATION_POS);

        if (!controller.addRoute(route)) {
            helper.fail("Could not register courier route");
            return;
        }


        ResourcefulBee beeA = TestUtilities.createSpawnedTestBee(helper);
        ResourcefulBee beeB = TestUtilities.createSpawnedTestBee(helper);

        BlockPos start = helper.absolutePos(BEE_START_POS);

        positionCourier(beeA, start, 0.5D, 0.5D);
        positionCourier(beeB, start, -0.5D, -0.5D);

        CourierTestFixtures.registerCourier(helper, controller, beeA);
        CourierTestFixtures.registerCourier(helper, controller, beeB);

        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER_POS, beeA, route);
        CourierTestFixtures.assignCourier(helper, controller, CONTROLLER_POS, beeB, route);



        final int expectedIron = 88;
        final int timeoutTicks = 1500;
        final int blockedDuration = 100;

        // 0: waiting for destination to fill
        // 1: destination full, observing retention
        // 2: space restored, waiting for delivery
        final int[] phase = {0};
        final int[] ticks = {0};
        final int[] blockedAt = {-1};
        final boolean[] finished = {false};

        final boolean[] beeACarried = {false};
        final boolean[] beeBCarried = {false};

        helper.onEachTick(() -> {
            if (finished[0]) return;

            ticks[0]++;

            if (!beeA.isAlive() || !beeB.isAlive()) {
                finished[0] = true;
                helper.fail("Courier died during limited-destination test");
                return;
            }

            int sourceCount = countIron(source);
            int destinationCount = countIron(destination);

            int cargoA = TestUtilities.countIronCargo(beeA);
            int cargoB = TestUtilities.countIronCargo(beeB);

            if (cargoA > 0) beeACarried[0] = true;
            if (cargoB > 0) beeBCarried[0] = true;

            if (cargoA > 16 || cargoB > 16) {
                finished[0] = true;
                helper.fail("Courier cargo capacity exceeded: " + "A=" + cargoA + ", B=" + cargoB);
                return;
            }

            int total = sourceCount + destinationCount + cargoA + cargoB;

            if (total != expectedIron) {
                finished[0] = true;
                helper.fail("Limited-destination conservation failure: " + "phase=" + phase[0] + ", source=" + sourceCount + ", destination=" + destinationCount + ", cargoA=" + cargoA + ", cargoB=" + cargoB + ", total=" + total);
                return;
            }

            // Phase 0: Wait for the initial 8 free slots
            // of iron capacity to become occupied.
            if (phase[0] == 0) {

                if (destinationCount == 64) {
                    blockedAt[0] = ticks[0];
                    phase[0] = 1;
                }
            }

            // Phase 1: The destination is completely full.
            else if (phase[0] == 1) {

                if (destinationCount != 64) {
                    finished[0] = true;
                    helper.fail("Destination iron count changed while full: " + destinationCount);
                    return;
                }

                if (ticks[0] - blockedAt[0] >= blockedDuration) {

                    // Open two slots: 128 items of capacity.
                    // No iron is removed, so conservation
                    // remains at 88.
                    destination.setItem(0, ItemStack.EMPTY);
                    destination.setItem(1, ItemStack.EMPTY);
                    destination.setChanged();

                    phase[0] = 2;
                }
            }

            // Phase 2: All remaining iron must arrive.
            else if (phase[0] == 2 && sourceCount == 0 && cargoA == 0 && cargoB == 0 && destinationCount == expectedIron) {
                if (!beeACarried[0] || !beeBCarried[0]) {
                    finished[0] = true;
                    helper.fail("Both couriers did not participate: " + "beeA=" + beeACarried[0] + ", beeB=" + beeBCarried[0]);
                    return;
                }

                finished[0] = true;
                helper.succeed();
                return;
            }


            if (ticks[0] >= timeoutTicks) {
                finished[0] = true;
                helper.fail("Limited-destination test timed out: " + "phase=" + phase[0] + ", source=" + sourceCount + ", destination=" + destinationCount + ", cargoA=" + cargoA + ", cargoB=" + cargoB + ", stateA=" + beeA.getCourierState() + ", stateB=" + beeB.getCourierState());
            }
        });
    }


    public static void courierTransferPartialInsertionRollback(GameTestHelper helper) {
        ItemResource iron = ItemResource.of(new ItemStack(Items.IRON_INGOT));

        ItemStacksResourceHandler source = new ItemStacksResourceHandler(1);

        ItemStacksResourceHandler destination = new ItemStacksResourceHandler(1) {
            @Override
            protected int getCapacity(int index, @NonNull ItemResource resource) {
                return Math.min(5, super.getCapacity(index, resource));
            }
        };

        source.set(0, iron, 16);

        // Verify the initial state.
        if (source.getAmountAsInt(0) != 16 || destination.getAmountAsInt(0) != 0) {
            helper.fail("Invalid initial inventory state");
            return;
        }

        // The destination can accept only 5 of the 16 items.
        TransferResult first = CourierTransferEngine.transferItems(source, destination, 16);

        int sourceAfterFirst = source.getAmountAsInt(0);
        int destinationAfterFirst = destination.getAmountAsInt(0);

        if (first.status() != TransferStatus.PARTIAL || first.amountMoved() != 5) {
            helper.fail("Unexpected partial transfer result: " + "status=" + first.status() + ", moved=" + first.amountMoved());
            return;
        }

        if (sourceAfterFirst != 11 || destinationAfterFirst != 5) {
            helper.fail("Partial transfer conservation failed: " + "source=" + sourceAfterFirst + ", destination=" + destinationAfterFirst);
            return;
        }

        // Destination is now full. A second transfer must
        // fail without modifying either inventory.
        TransferResult second = CourierTransferEngine.transferItems(source, destination, 16);

        int sourceAfterSecond = source.getAmountAsInt(0);
        int destinationAfterSecond = destination.getAmountAsInt(0);

        if (second.status() != TransferStatus.DESTINATION_FULL || second.amountMoved() != 0) {
            helper.fail("Unexpected full-destination result: " + "status=" + second.status() + ", moved=" + second.amountMoved());
            return;
        }

        if (sourceAfterSecond != 11 || destinationAfterSecond != 5 || sourceAfterSecond + destinationAfterSecond != 16) {
            helper.fail("Failed transfer modified inventories: " + "source=" + sourceAfterSecond + ", destination=" + destinationAfterSecond);
            return;
        }

        helper.succeed();
    }
}
