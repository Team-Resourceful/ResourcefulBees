package com.teamresourceful.resourcefulbees.client.registries.minecraft;

import com.geckolib.renderer.GeoBlockRenderer;
import com.teamresourceful.resourcefulbees.client.rendering.blocks.EnderBeeconRenderer;
import com.teamresourceful.resourcefulbees.client.rendering.blocks.HoneyGenRenderer;
import com.teamresourceful.resourcefulbees.client.rendering.blocks.SolidificationChamberRenderer;
import com.teamresourceful.resourcefulbees.client.rendering.blocks.centrifuge.CentrifugeCrankRenderer;
import com.teamresourceful.resourcefulbees.common.lib.constants.ModConstants;
import com.teamresourceful.resourcefulbees.common.registries.minecraft.ModBlockEntityTypes;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlockEntityRenderers {

    private static final DeferredRegister<BlockEntityRendererProvider<?, ?>> BLOCK_ENTITY_RENDERERS = DeferredRegister.create(ClientRegistries.BLOCK_ENTITY_RENDERER, ModConstants.MOD_ID);

    static {
        register("ender_beecon", EnderBeeconRenderer::new);
        register("solidification_chamber", SolidificationChamberRenderer::new);
        register("honey_generator", HoneyGenRenderer::new);
        register("centrifuge_crank", context -> new CentrifugeCrankRenderer<>(context, ModBlockEntityTypes.CENTRIFUGE_CRANK_ENTITY.get()));
        register("centrifuge", context -> new GeoBlockRenderer<>(context, ModBlockEntityTypes.BASIC_CENTRIFUGE_ENTITY.get()));
    }

    private static <T extends BlockEntity, S extends BlockEntityRenderState> void register(String name, BlockEntityRendererProvider<T, S> provider) {
        BLOCK_ENTITY_RENDERERS.register(name, () -> provider);
    }

    public static void init(IEventBus modEventBus) {
        BLOCK_ENTITY_RENDERERS.register(modEventBus);
    }
}
