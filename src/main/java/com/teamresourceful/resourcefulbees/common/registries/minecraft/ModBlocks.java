package com.teamresourceful.resourcefulbees.common.registries.minecraft;

import com.teamresourceful.resourcefulbees.api.data.honey.fluid.HoneyFluidAttributesData;
import com.teamresourceful.resourcefulbees.api.data.honey.fluid.HoneyFluidData;
import com.teamresourceful.resourcefulbees.api.tiers.BeehiveTier;
import com.teamresourceful.resourcefulbees.common.blocks.*;
import com.teamresourceful.resourcefulbees.common.blocks.base.BeeHouseTopBlock;
import com.teamresourceful.resourcefulbees.common.lib.constants.ModConstants;
import com.teamresourceful.resourcefulbees.common.lib.constants.ModIdentifier;
import com.teamresourceful.resourcefulbees.common.lib.defaults.DefaultApiaryTiers;
import com.teamresourceful.resourcefulbees.common.lib.defaults.DefaultBeehiveTiers;
import com.teamresourceful.resourcefulbees.common.registries.compat.NamespacedBlockRegistry;
import com.teamresourceful.resourcefulbees.common.registries.compat.NamespacedBlockRegistryChild;
import com.teamresourceful.resourcefulbees.common.registries.compat.NamespacedRegistration;
import com.teamresourceful.resourcefullib.common.exceptions.UtilityClassException;
import com.teamresourceful.resourcefullib.common.fluid.data.FluidData;
import com.teamresourceful.resourcefullib.common.registry.HolderRegistryEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;

import java.util.function.Function;
import java.util.function.Supplier;

public final class ModBlocks {


    private ModBlocks() throws UtilityClassException {
        throw new UtilityClassException();
    }

    public static final NamespacedBlockRegistry BLOCKS = new NamespacedBlockRegistry(ModConstants.MOD_ID);
    public static final NamespacedBlockRegistryChild HIVES = new NamespacedBlockRegistryChild(BLOCKS);
    public static final NamespacedBlockRegistryChild APIARIES = new NamespacedBlockRegistryChild(BLOCKS);
    public static final NamespacedBlockRegistryChild CENTRIFUGE_BLOCKS = new NamespacedBlockRegistryChild(BLOCKS);

    public static final NamespacedBlockRegistryChild HONEYCOMB_BLOCKS = new NamespacedBlockRegistryChild(BLOCKS);
    public static final NamespacedBlockRegistryChild HONEY_BLOCKS = new NamespacedBlockRegistryChild(BLOCKS);
    public static final NamespacedBlockRegistryChild HONEY_FLUID_BLOCKS = new NamespacedBlockRegistryChild(BLOCKS);

    private static final BlockBehaviour.Properties WAXED_PLANKS_PROPERTIES = BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(BlockSoundSets.WOOD);
    private static final BlockBehaviour.Properties CENTRIFUGE_PROPERTIES = BlockBehaviour.Properties.of().strength(2).sound(BlockSoundSets.METAL);
    private static final BlockBehaviour.Properties APIARY_PROPERTIES = BlockBehaviour.Properties.of().sound(BlockSoundSets.WOOD).strength(5f, 6f).mapColor(MapColor.WOOD);
    public static BlockBehaviour.Properties customHoneyFluidBlockProperties(HoneyFluidAttributesData attributes) {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_ORANGE)
                .liquid()
                .noOcclusion()
                .noCollision()
                .strength(100.0F)
                .speedFactor(0.15F)
                .noLootTable()
                .replaceable()
                .lightLevel(_ -> attributes.lightLevel())
                .pushReaction(PushReaction.POPPED);
    }

    public static BlockBehaviour.Properties honeyFluidBlockProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.TERRACOTTA_ORANGE)
                .liquid()
                .noOcclusion()
                .noCollision()
                .strength(100.0F)
                .speedFactor(0.15F)
                .noLootTable()
                .replaceable()
                .pushReaction(PushReaction.POPPED);
    }

    public static final BlockBehaviour.Properties BEECON_PROPERTIES = BlockBehaviour.Properties.of()
            .instrument(NoteBlockInstrument.HAT)
            .mapColor(MapColor.COLOR_PURPLE)
            .requiresCorrectToolForDrops()
            .strength(5)
            .sound(BlockSoundSets.LODESTONE)
            .lightLevel(_ -> 15)
            .noOcclusion()
            .dynamicShape();

    public static final BlockSetType WAX_BLOCK_SET = BlockSetType.DEFAULT_WOOD;
    public static final WoodType WAXED_WOOD_TYPE = new WoodType("resourcefulbees:waxed", WAX_BLOCK_SET);

    private static TieredBeehiveBlock createNest(BeehiveTier tier, BlockBehaviour.Properties properties) {
        return new TieredBeehiveBlock(ModBlockEntityTypes.TIERED_BEEHIVE_ENTITY, tier, properties);
    }

    private static boolean never(BlockState state, BlockGetter blockGetter, BlockPos pos, AABB aabb) {
        return false;
    }
    
    private static boolean never(BlockState state, BlockGetter blockGetter, BlockPos blockPos) {
        return false;
    }

    private static HolderRegistryEntry<Block> registerBlock(NamespacedRegistration<Block> registry, String id, Function<BlockBehaviour.Properties, Block> factory, Supplier<BlockBehaviour.Properties> getter) {
        return registerBlock(registry, ModIdentifier.of(id), factory, getter);
    }

    private static HolderRegistryEntry<Block> registerBlock(NamespacedRegistration<Block> registry, Identifier id, Function<BlockBehaviour.Properties, Block> factory, Supplier<BlockBehaviour.Properties> getter) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id);
        return registry.registerHolder(id,() -> factory.apply(getter.get().setId(key)));
    }

    public static HolderRegistryEntry<Block> registerHive(String id, int tier, Supplier<BlockBehaviour.Properties> hiveProps) {
        return registerBlock(HIVES, id, properties -> createNest(DefaultBeehiveTiers.ordinalOf(tier), properties), hiveProps);
    }

    public static void registerHoneyFluidBlock(Identifier id, HoneyFluidData honeyFluidData, FluidData fluidType) {
        registerBlock(HONEY_FLUID_BLOCKS, id, properties -> new CustomHoneyFluidBlock(fluidType, properties, honeyFluidData), () -> customHoneyFluidBlockProperties(honeyFluidData.fluidAttributesData()));
    }

    public static final HolderRegistryEntry<Block> T1_APIARY_BLOCK = registerBlock(APIARIES, "apiary/1", properties -> new ApiaryBlock(DefaultApiaryTiers.T1_APIARY, properties), () -> APIARY_PROPERTIES);
    public static final HolderRegistryEntry<Block> T2_APIARY_BLOCK = registerBlock(APIARIES, "apiary/2", properties -> new ApiaryBlock(DefaultApiaryTiers.T2_APIARY, properties), () -> APIARY_PROPERTIES);
    public static final HolderRegistryEntry<Block> T3_APIARY_BLOCK = registerBlock(APIARIES, "apiary/3", properties -> new ApiaryBlock(DefaultApiaryTiers.T3_APIARY, properties), () -> APIARY_PROPERTIES);
    public static final HolderRegistryEntry<Block> T4_APIARY_BLOCK = registerBlock(APIARIES, "apiary/4", properties -> new ApiaryBlock(DefaultApiaryTiers.T4_APIARY, properties), () -> APIARY_PROPERTIES);
    public static final HolderRegistryEntry<Block> FLOW_HIVE = registerBlock(BLOCKS,"flow_hive", FlowHiveBlock::new, () -> APIARY_PROPERTIES);

    public static final HolderRegistryEntry<Block> WAX_BLOCK = registerBlock(BLOCKS, "wax_block", Block::new, () -> BlockBehaviour.Properties.of().sound(BlockSoundSets.SNOW).strength(0.3F));

    public static final HolderRegistryEntry<Block> BEE_BOX = registerBlock(BLOCKS, "bee_box", BeeBoxBlock::new, () -> BlockBehaviour.Properties.of().sound(BlockSoundSets.WOOD).strength(0.5f));
    public static final HolderRegistryEntry<Block> BEE_BOX_TEMP = registerBlock(BLOCKS, "bee_box_temp", BeeBoxBlock::new, () -> BlockBehaviour.Properties.of().sound(BlockSoundSets.WOOD).strength(0.5f));

    public static final HolderRegistryEntry<Block> HONEY_GLASS_PLAYER = registerBlock(BLOCKS, "honey_glass_player", properties -> new HoneyGlassBlock(properties, false), () -> BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).isSuffocating(ModBlocks::never).isViewBlocking(ModBlocks::never).noCollision());
    public static final HolderRegistryEntry<Block> HONEY_GLASS = registerBlock(BLOCKS, "honey_glass", properties -> new HoneyGlassBlock(properties, true), () -> BlockBehaviour.Properties.ofFullCopy(Blocks.GLASS).isSuffocating(ModBlocks::never).isViewBlocking(ModBlocks::never).noCollision());

    public static final HolderRegistryEntry<Block> WAXED_SHELF = registerBlock(BLOCKS, "waxed_shelf", ShelfBlock::new, () -> WAXED_PLANKS_PROPERTIES);
    public static final HolderRegistryEntry<Block> WAXED_LOG = registerBlock(BLOCKS, "waxed_log", RotatedPillarBlock::new, () -> WAXED_PLANKS_PROPERTIES);
    public static final HolderRegistryEntry<Block> STRIPPED_WAXED_LOG = registerBlock(BLOCKS, "stripped_waxed_log", RotatedPillarBlock::new, () -> WAXED_PLANKS_PROPERTIES);
    public static final HolderRegistryEntry<Block> WAXED_PLANKS = registerBlock(BLOCKS, "waxed_planks", Block::new, () -> WAXED_PLANKS_PROPERTIES);
    public static final HolderRegistryEntry<Block> WAXED_STAIRS = registerBlock(BLOCKS, "waxed_stairs", properties -> new StairBlock(WAXED_PLANKS.get().defaultBlockState(), properties), WAXED_PLANKS_PROPERTIES::dynamicShape);
    public static final HolderRegistryEntry<Block> WAXED_SLAB = registerBlock(BLOCKS, "waxed_slab", SlabBlock::new, WAXED_PLANKS_PROPERTIES::dynamicShape);
    public static final HolderRegistryEntry<Block> WAXED_FENCE = registerBlock(BLOCKS, "waxed_fence", FenceBlock::new, WAXED_PLANKS_PROPERTIES::noOcclusion);
    public static final HolderRegistryEntry<Block> WAXED_FENCE_GATE = registerBlock(BLOCKS, "waxed_fence_gate", properties -> new FenceGateBlock(WAXED_WOOD_TYPE, properties), WAXED_PLANKS_PROPERTIES::noOcclusion);
    public static final HolderRegistryEntry<Block> WAXED_BUTTON = registerBlock(BLOCKS, "waxed_button", properties -> new ButtonBlock(WAX_BLOCK_SET, 30, properties), () -> WAXED_PLANKS_PROPERTIES.noOcclusion().noCollision());
    public static final HolderRegistryEntry<Block> WAXED_PRESSURE_PLATE = registerBlock(BLOCKS, "waxed_pressure_plate", properties -> new PressurePlateBlock( WAX_BLOCK_SET, properties), () -> WAXED_PLANKS_PROPERTIES.noOcclusion().noCollision());
    public static final HolderRegistryEntry<Block> WAXED_DOOR = registerBlock(BLOCKS, "waxed_door", properties -> new DoorBlock(WAX_BLOCK_SET, properties), WAXED_PLANKS_PROPERTIES::noOcclusion);
    public static final HolderRegistryEntry<Block> WAXED_TRAPDOOR = registerBlock(BLOCKS, "waxed_trapdoor", properties -> new TrapDoorBlock(WAX_BLOCK_SET, properties), WAXED_PLANKS_PROPERTIES::noOcclusion);
    public static final HolderRegistryEntry<Block> TRIMMED_WAXED_PLANKS = registerBlock(BLOCKS, "trimmed_waxed_planks", Block::new, () -> WAXED_PLANKS_PROPERTIES);
    // todo consider changing machine block to basic machine block and using vanilla waxing mechanics to convert to waxed variant
    public static final HolderRegistryEntry<Block> WAXED_MACHINE_BLOCK = registerBlock(BLOCKS, "waxed_machine_block", Block::new, () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(BlockSoundSets.WOOD));

    public static final HolderRegistryEntry<Block> WAXED_SIGN = registerBlock(BLOCKS, "waxed_sign", properties -> new StandingSignBlock(WAXED_WOOD_TYPE, properties), () -> BlockBehaviour.Properties.ofFullCopy(WAXED_PLANKS.get()).noOcclusion().noCollision());
    public static final HolderRegistryEntry<Block> WAXED_WALL_SIGN = registerBlock(BLOCKS, "waxed_wall_sign", properties -> new WallSignBlock(WAXED_WOOD_TYPE, properties) , () -> BlockBehaviour.Properties.ofFullCopy(WAXED_PLANKS.get()).noOcclusion().noCollision());

    public static final HolderRegistryEntry<Block> WAXED_HANGING_SIGN = registerBlock(BLOCKS, "waxed_hanging_sign", properties -> new CeilingHangingSignBlock(WAXED_WOOD_TYPE, properties), () -> BlockBehaviour.Properties.ofFullCopy(WAXED_PLANKS.get()).noOcclusion().noCollision());
    public static final HolderRegistryEntry<Block> WAXED_WALL_HANGING_SIGN = registerBlock(BLOCKS, "waxed_wall_hanging_sign", properties -> new WallHangingSignBlock(WAXED_WOOD_TYPE, properties), () -> BlockBehaviour.Properties.ofFullCopy(WAXED_PLANKS.get()).noOcclusion().noCollision());

    public static final HolderRegistryEntry<Block> ACCELERATOR = registerBlock(BLOCKS, "accelerator", AcceleratorBlock::new, () -> BlockBehaviour.Properties.of().strength(2).sound(BlockSoundSets.METAL));

    public static final HolderRegistryEntry<Block> GOLD_ROSE_BUSH = registerBlock(BLOCKS, "gold_rose_bush", TallFlowerBlock::new, () -> BlockBehaviour.Properties.ofFullCopy(Blocks.ROSE_BUSH));

    public static final HolderRegistryEntry<Block> BEEHOUSE_TOP = registerBlock(BLOCKS, "beehouse_top", BeeHouseTopBlock::new, () -> BlockBehaviour.Properties.of().sound(BlockSoundSets.WOOD).strength(5f, 6f).pushReaction(PushReaction.IMMOVEABLE));
    public static final HolderRegistryEntry<Block> BREEDER_BLOCK = registerBlock(BLOCKS, "breeder", BreederBlock::new, () -> BlockBehaviour.Properties.of().strength(1F).sound(BlockSoundSets.WOOD));
    public static final HolderRegistryEntry<Block> CREATIVE_GEN = registerBlock(BLOCKS, "creative_gen", CreativeGeneratorBlock::new, () -> BlockBehaviour.Properties.of().strength(2).sound(BlockSoundSets.METAL));
    public static final HolderRegistryEntry<Block> ENDER_BEECON = registerBlock(BLOCKS,"ender_beecon", EnderBeeconBlock::new, () -> BEECON_PROPERTIES);
    public static final HolderRegistryEntry<Block> HONEY_POT = registerBlock(BLOCKS, "honey_pot", HoneyPotBlock::new, () -> BlockBehaviour.Properties.of().sound(BlockSoundSets.STONE).strength(1.5f).requiresCorrectToolForDrops());
    public static final HolderRegistryEntry<Block> SOLIDIFICATION_CHAMBER = registerBlock(BLOCKS, "solidification_chamber", SolidificationChamberBlock::new, () -> BlockBehaviour.Properties.of().sound(BlockSoundSets.GLASS).strength(1.5f).requiresCorrectToolForDrops());
    public static final HolderRegistryEntry<Block> BASIC_CENTRIFUGE = registerBlock(CENTRIFUGE_BLOCKS, "centrifuge", CentrifugeBlock::new, () -> BlockBehaviour.Properties.of().strength(2).sound(BlockSoundSets.METAL).noOcclusion());
    public static final HolderRegistryEntry<Block> CENTRIFUGE_CRANK = registerBlock(CENTRIFUGE_BLOCKS, "centrifuge_crank", CentrifugeCrankBlock::new, () -> BlockBehaviour.Properties.of().strength(2).sound(BlockSoundSets.WOOD).noOcclusion());
    public static final HolderRegistryEntry<Block> HONEY_GENERATOR = registerBlock(BLOCKS, "honey_generator", HoneyGeneratorBlock::new, () -> CENTRIFUGE_PROPERTIES);

    public static final HolderRegistryEntry<Block> HONEY_FLUID_BLOCK = registerBlock(HONEY_FLUID_BLOCKS, "honey_fluid_block", properties -> new HoneyFluidBlock(ModFluids.HONEY_FLUID_TYPE.get(), properties), ModBlocks::honeyFluidBlockProperties);

    public static final HolderRegistryEntry<Block> COLONY_CONTROLLER = registerBlock(BLOCKS, "colony_controller", ColonyControllerBlock::new, () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(3.0F, 6.0F).sound(BlockSoundSets.WOOD).requiresCorrectToolForDrops());
}
