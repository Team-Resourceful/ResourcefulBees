package com.teamresourceful.resourcefulbees.common.commands;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.serialization.JsonOps;
import com.teamresourceful.resourcefulbees.api.ResourcefulBeesAPI;
import com.teamresourceful.resourcefulbees.api.data.BeekeeperTradeData;
import com.teamresourceful.resourcefulbees.api.data.honey.HoneyBlockData;
import com.teamresourceful.resourcefulbees.api.data.honey.bottle.HoneyBottleData;
import com.teamresourceful.resourcefulbees.api.data.honey.fluid.HoneyFluidData;
import com.teamresourceful.resourcefulbees.common.items.BeeJarItem;
import com.teamresourceful.resourcefulbees.common.items.base.Tradeable;
import com.teamresourceful.resourcefulbees.common.registries.custom.HoneyRegistry;
import com.teamresourceful.resourcefulbees.common.registries.minecraft.ModItems;
import com.teamresourceful.resourcefullib.common.exceptions.UtilityClassException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.TradeCost;
import net.minecraft.world.item.trading.VillagerTrade;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProvider;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import org.jspecify.annotations.NonNull;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

public class TradeCommand {
    private TradeCommand() throws UtilityClassException {
        throw new UtilityClassException();
    }

    // -------------------------------------------------------------------------
    // Beekeeper trades
    // -------------------------------------------------------------------------
    static int generateBeekeeperTrades(CommandContext<CommandSourceStack> context) {
        //todo determine if .holderLookups or .holderGetters should be used here
        RegistryOps<JsonElement> registryOps = context.getSource().holderLookups().createSerializationContext(JsonOps.INSTANCE);

        generateLevelThreeBeekeeperTrades(registryOps);
        generateLevelFiveBeekeeperTrades(registryOps);

        context.getSource().sendSuccess(() -> Component.literal("Generated Resourceful Bees beekeeper trades."), false);

        return 1;
    }

    private static void generateLevelThreeBeekeeperTrades(
            RegistryOps<JsonElement> registryOps
    ) {
        Path tradePath = CommandUtil.GENERATED_DATA_PATH
                .resolve("villager_trade")
                .resolve("beekeeper")
                .resolve("3");

        Path tagPath = CommandUtil.GENERATED_DATA_PATH
                .resolve("tags")
                .resolve("villager_trade")
                .resolve("beekeeper")
                .resolve("level_3.json");

        JsonArray values = baseValues();


        HoneyRegistry.getRegistry()
                .getStreamOfHoney()
                .forEach(honey -> {
                    Identifier honeyName = honey.name();

                    // Honey bottle
                    HoneyBottleData bottleData = honey.getBottleData();

                    generateLevelThreeTrade(
                            registryOps,
                            tradePath,
                            values,
                            bottleData.bottle().get(),
                            bottleData.tradeData(),
                            honeyName + "_honey_bottle"
                    );

                    // Honey bucket
                    HoneyFluidData fluidData = honey.getFluidData();

                    generateLevelThreeTrade(
                            registryOps,
                            tradePath,
                            values,
                            fluidData.fluidBucket().get(),
                            fluidData.tradeData(),
                            honeyName + "_honey_bucket"
                    );

                    // Honey block
                    HoneyBlockData blockData = honey.getBlockData();

                    generateLevelThreeTrade(
                            registryOps,
                            tradePath,
                            values,
                            blockData.blockItem().get(),
                            blockData.tradeData(),
                            honeyName + "_honey_block"
                    );
                });

        ModItems.HONEYCOMB_ITEMS.getEntries()
                .forEach(entry -> {
                    Item item = entry.get();

                    if (item instanceof Tradeable tradeable && tradeable.isTradable()) {
                        generateLevelThreeTrade(
                                registryOps,
                                tradePath,
                                values,
                                item,
                                tradeable.getTradeData(),
                                BuiltInRegistries.ITEM.getKey(item).getPath()
                        );
                    }
                });

        CommandUtil.writeTradeTag(
                values,
                tagPath
        );
    }

    private static @NonNull JsonArray baseValues() {
        JsonArray values = new JsonArray();

        /*
         * These four are static trades shipped with the mod.
         *
         * They preserve the vanilla-product trades from the old Beekeeper:
         *
         * 8-16 Gold Flowers -> Honeycomb
         * 8-16 Gold Flowers -> Honey Bottle
         * 8-16 Gold Flowers + Bucket -> Honey Bucket
         * 8-16 Gold Flowers -> Honey Block
         */
        values.add("resourcefulbees:beekeeper/3/honeycomb");
        values.add("resourcefulbees:beekeeper/3/honey_bottle");
        values.add("resourcefulbees:beekeeper/3/honey_bucket");
        values.add("resourcefulbees:beekeeper/3/honey_block");
        return values;
    }

    private static void generateLevelThreeTrade(RegistryOps<JsonElement> registryOps, Path tradePath, JsonArray values, Item result, BeekeeperTradeData tradeData, String name) {
        if (result == Items.AIR || !tradeData.isTradable()) {
            return;
        }

        VillagerTrade trade = createBeekeeperTrade(tradeData, result.getDefaultInstance(), ContextIntProviders.between(8, 16));
        CommandUtil.writeVillagerTrade(registryOps, trade, tradePath.resolve(name + ".json"));
        values.add("resourcefulbees:beekeeper/3/" + name);
    }

    private static void generateLevelFiveBeekeeperTrades(RegistryOps<JsonElement> registryOps) {
        Path tradePath = CommandUtil.GENERATED_DATA_PATH
                .resolve("villager_trade")
                .resolve("beekeeper")
                .resolve("5");

        Path tagPath = CommandUtil.GENERATED_DATA_PATH
                .resolve("tags")
                .resolve("villager_trade")
                .resolve("beekeeper")
                .resolve("level_5.json");

        JsonArray values = new JsonArray();

        // Static trade shipped with Resourceful Bees.
        values.add("resourcefulbees:beekeeper/5/queen_bee_banner");

        ResourcefulBeesAPI.getRegistry()
                .getBeeRegistry()
                .getStreamOfBees()
                .filter(bee -> bee.getTradeData().isTradable())
                .forEach(bee -> {
                    BeekeeperTradeData tradeData = bee.getTradeData();
                    ItemStack result = BeeJarItem.createDisplayJar(bee.entityType(), bee.getRenderData().colorData().jarColor());
                    VillagerTrade trade = createBeekeeperTrade(tradeData, result, ContextIntProviders.between(32, 64));
                    String name = bee.id().getPath();
                    CommandUtil.writeVillagerTrade(registryOps, trade, tradePath.resolve(name + ".json"));
                    values.add("resourcefulbees:beekeeper/5/" + name);
                });

        CommandUtil.writeTradeTag(values, tagPath);
    }

    private static VillagerTrade createBeekeeperTrade(BeekeeperTradeData tradeData, ItemStack result, Holder<ContextIntProvider> flowerCost) {
        TradeCost wants = new TradeCost(ModItems.GOLD_ROSE_BUSH.get(), flowerCost);

        Optional<TradeCost> additionalWants = tradeData.secondaryItem() == Items.AIR
                ? Optional.empty()
                : Optional.of(new TradeCost(tradeData.secondaryItem(), tradeData.secondaryItemCost()));

        result.setCount(1);
        ItemStackTemplate gives = ItemStackTemplate.fromNonEmptyStack(result);
        List<Holder<LootItemFunction>> givenItemModifiers = List.of(Holder.direct(SetItemCountFunction.setCount(tradeData.amount()).build()));

        var builder = new VillagerTrade.Builder(wants, gives, tradeData.maxTrades(), tradeData.xp(), tradeData.reputationDiscount());
        additionalWants.ifPresent(builder::additionalWants);
        builder.addModifiers(givenItemModifiers);

        return builder.build();
    }
}
