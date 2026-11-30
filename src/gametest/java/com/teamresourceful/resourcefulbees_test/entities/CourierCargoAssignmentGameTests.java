package com.teamresourceful.resourcefulbees_test.entities;

import com.teamresourceful.resourcefulbees.common.blockentities.ColonyControllerBlockEntity;
import com.teamresourceful.resourcefulbees.common.entities.entity.ResourcefulBee;
import com.teamresourceful.resourcefulbees.common.lib.constants.ColonyConstants;
import com.teamresourceful.resourcefulbees.common.logistics.*;
import com.teamresourceful.resourcefulbees.common.logistics.courier.CourierState;
import com.teamresourceful.resourcefulbees.common.registries.minecraft.ModItems;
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

public final class CourierCargoAssignmentGameTests {
    private static final BlockPos CONTROLLER = new BlockPos(2, 2, 2);
    private static final BlockPos SOURCE = new BlockPos(4, 2, 2);
    private static final BlockPos DESTINATION = new BlockPos(12, 2, 2);
    private static final BlockPos BEE_START = new BlockPos(8, 3, 6);
    private static final ItemResource IRON = ItemResource.of(new ItemStack(Items.IRON_INGOT));

    private CourierCargoAssignmentGameTests() {
    }

    private record Fixture(ColonyControllerBlockEntity controller, ResourcefulBee bee, ChestBlockEntity destination) {
    }

    private static CourierFilter whitelist(String itemId) {
        return new CourierFilter(CourierFilterMode.WHITELIST, List.of(new CourierFilterEntry(Identifier.parse(itemId))));
    }

    private static CourierFilter blacklist(String itemId) {
        return new CourierFilter(CourierFilterMode.BLACKLIST, List.of(new CourierFilterEntry(Identifier.parse(itemId))));
    }


    private static CourierRoute route(GameTestHelper helper, CourierFilter filter, int priority) {
        return CourierTestFixtures.createRoute(helper, UUID.randomUUID(), SOURCE, Direction.UP, DESTINATION, Direction.UP, CourierResourceType.ITEM, CourierRouteExecutionMode.COURIER, true, priority, filter);
    }


    private static Fixture strandedFixture(GameTestHelper helper, boolean allowAi) {
        ColonyControllerBlockEntity controller = TestUtilities.createController(helper, CONTROLLER);

        TestUtilities.createChest(helper, SOURCE);

        ChestBlockEntity destination = TestUtilities.createChest(helper, DESTINATION);

        ResourcefulBee bee = CourierTestFixtures.spawnCourier(helper, BEE_START);

        bee.setNoAi(!allowAi);

        CourierTestFixtures.registerCourier(helper, controller, bee);

        ((ItemStacksResourceHandler) bee.getCourierCargo()).set(0, IRON, 8);

        helper.assertTrue(!bee.getCourierDelivery().isAssigned(), "Courier unexpectedly assigned during setup");

        assertStranded(helper, controller, bee);

        return new Fixture(controller, bee, destination);
    }


    private static void assertCargo(GameTestHelper helper, ResourcefulBee bee, int amount) {
        helper.assertTrue(bee.getCourierCargo().getAmountAsInt(0) == amount, "Unexpected courier cargo amount");
        if (amount > 0) {
            helper.assertTrue(IRON.equals(bee.getCourierCargo().getResource(0)), "Courier cargo item changed");
        }
    }

    private static void assertStranded(GameTestHelper helper, ColonyControllerBlockEntity controller, ResourcefulBee bee) {
        helper.assertTrue(!bee.getCourierDelivery().isAssigned(), "Stranded courier unexpectedly assigned");
        helper.assertTrue(bee.getCourierState() == CourierState.IDLE, "Stranded courier not IDLE");
        assertCargo(helper, bee, 8);
        helper.assertTrue(bee.belongsToColony(controller.getColonyId()) && controller.isCourierRegistered(bee.getUUID()), "Courier lost colony membership or registration");
    }

    private static void assertAssigned(GameTestHelper helper, Fixture fixture, CourierRoute expected) {
        var assignment = fixture.bee().getCourierDelivery().getAssignment();
        helper.assertTrue(assignment != null && assignment.routeId().equals(expected.id()), "Controller did not select expected compatible route");
        helper.assertTrue(fixture.bee().getCourierState() == CourierState.TRAVELING_TO_DESTINATION, "Cargo-bearing courier did not resume destination travel");
        assertCargo(helper, fixture.bee(), 8);
    }


    private static void checkAfterAssignmentCycles(GameTestHelper helper, Fixture fixture, CourierRoute expected) {
        helper.runAfterDelay(65, () -> {
            if (expected == null) {
                assertStranded(helper, fixture.controller(), fixture.bee());
            } else {
                assertAssigned(helper, fixture, expected);
            }

            helper.succeed();
        });
    }


    public static void strandedCargoNoCompatibleRoute(GameTestHelper helper) {
        Fixture fixture = strandedFixture(helper, false);
        helper.assertTrue(fixture.controller().addRoute(route(helper, whitelist("minecraft:gold_ingot"), 0)), "Could not add incompatible gold route");
        checkAfterAssignmentCycles(helper, fixture, null);
    }

    public static void strandedCargoIgnoresUnrestricted(GameTestHelper helper) {
        Fixture fixture = strandedFixture(helper, false);
        helper.assertTrue(fixture.controller().addRoute(route(helper, CourierFilter.NONE, 0)), "Could not add unrestricted route");
        checkAfterAssignmentCycles(helper, fixture, null);
    }

    public static void strandedCargoIgnoresBlacklist(GameTestHelper helper) {
        Fixture fixture = strandedFixture(helper, false);
        helper.assertTrue(fixture.controller().addRoute(route(helper, blacklist("minecraft:gold_ingot"), 0)), "Could not add blacklist route");
        checkAfterAssignmentCycles(helper, fixture, null);
    }

    public static void strandedCargoMatchesWhitelist(GameTestHelper helper) {
        Fixture fixture = strandedFixture(helper, false);
        CourierRoute replacement = route(helper, whitelist("minecraft:iron_ingot"), 0);
        helper.assertTrue(fixture.controller().addRoute(replacement), "Could not add compatible route");
        checkAfterAssignmentCycles(helper, fixture, replacement);
    }

    public static void strandedCargoPrioritySelection(GameTestHelper helper) {
        Fixture fixture = strandedFixture(helper, false);
        fixture.controller().getUpgradeInventory().set(ColonyConstants.ROUTES_SLOT, ItemResource.of(ModItems.COLONY_ROUTE_UPGRADE.get()), 1);

        helper.assertTrue(fixture.controller().getMaxRoutes() >= 3, "Priority test requires at least 3 route slots; available=" + fixture.controller().getMaxRoutes());
        CourierRoute incompatible = route(helper, whitelist("minecraft:gold_ingot"), 100);
        CourierRoute preferred = route(helper, whitelist("minecraft:iron_ingot"), 50);
        CourierRoute lower = route(helper, whitelist("minecraft:iron_ingot"), 10);
        helper.assertTrue(fixture.controller().addRoute(incompatible), "Could not add gold route");
        helper.assertTrue(fixture.controller().addRoute(preferred), "Could not add preferred route");
        helper.assertTrue(fixture.controller().addRoute(lower), "Could not add lower-priority route");
        checkAfterAssignmentCycles(helper, fixture, preferred);
    }


    public static void strandedCargoResumesDelivery(GameTestHelper helper) {
        Fixture fixture = strandedFixture(helper, true);

        CourierRoute replacement = route(helper, whitelist("minecraft:iron_ingot"), 0);

        helper.assertTrue(fixture.controller().addRoute(replacement), "Could not add delivery recovery route");

        final int[] ticks = {0};
        final boolean[] finished = {false};
        final boolean[] assigned = {false};

        helper.onEachTick(() -> {
            if (finished[0]) return;

            ticks[0]++;

            if (!fixture.bee().isAlive()) {
                finished[0] = true;
                helper.fail("Courier died before completing recovered delivery");
                return;
            }

            var assignment = fixture.bee().getCourierDelivery().getAssignment();

            if (assignment != null && assignment.routeId().equals(replacement.id())) {
                assigned[0] = true;
            }

            int delivered = TestUtilities.countItems(fixture.destination(), Items.IRON_INGOT);

            int cargo = fixture.bee().getCourierCargo().getAmountAsInt(0);

            if (delivered + cargo != 8) {
                finished[0] = true;
                helper.fail("Recovered cargo conservation failure: delivered=" + delivered + ", cargo=" + cargo);
                return;
            }

            if (assigned[0] && delivered == 8 && cargo == 0) {
                finished[0] = true;
                helper.succeed();
                return;
            }

            if (ticks[0] >= 1200) {
                finished[0] = true;
                helper.fail("Recovered courier delivery timed out: state=" + fixture.bee().getCourierState() + ", delivered=" + delivered + ", cargo=" + cargo + ", assigned=" + assigned[0]);
            }
        });
    }



    public static void strandedCargoWaitsForNewRoute(GameTestHelper helper) {
        Fixture fixture = strandedFixture(helper, false);

        final int[] ticks = {0};
        final boolean[] finished = {false};
        final CourierRoute[] replacement = {null};

        helper.onEachTick(() -> {
            if (finished[0]) return;

            ticks[0]++;

            if (!fixture.bee().isAlive()) {
                finished[0] = true;
                helper.fail("Stranded courier died while waiting for a route");
                return;
            }

            if (ticks[0] == 65) {
                assertStranded(helper, fixture.controller(), fixture.bee());

                replacement[0] = route(helper, whitelist("minecraft:iron_ingot"), 0);

                helper.assertTrue(fixture.controller().addRoute(replacement[0]), "Could not add delayed replacement route");
            }

            if (ticks[0] == 130) {
                finished[0] = true;

                assertAssigned(helper, fixture, replacement[0]);

                helper.succeed();
            }
        });
    }

}
