package com.teamresourceful.resourcefulbees.client;

import com.teamresourceful.resourcefulbees.client.fluids.ModClientFluidProperties;
import com.teamresourceful.resourcefulbees.client.overlay.BeeLocatorOverlay;
import com.teamresourceful.resourcefulbees.client.pets.PetInfo;
import com.teamresourceful.resourcefulbees.client.pets.PetLoader;
import com.teamresourceful.resourcefulbees.client.recipe.RBeesClientRecipes;
import com.teamresourceful.resourcefulbees.client.registries.ClientRegistryHandler;
import com.teamresourceful.resourcefulbees.client.rendering.pet.BeeRewardRender;
import com.teamresourceful.resourcefulbees.client.screen.MissingRegistryScreen;
import com.teamresourceful.resourcefulbees.client.tints.HoneyBlockTintSource;
import com.teamresourceful.resourcefulbees.client.tints.HoneycombBlockTintSource;
import com.teamresourceful.resourcefulbees.common.blocks.CustomHoneyBlock;
import com.teamresourceful.resourcefulbees.common.blocks.HoneycombBlock;
import com.teamresourceful.resourcefulbees.common.lib.constants.ModConstants;
import com.teamresourceful.resourcefulbees.common.lib.constants.ModIdentifier;
import com.teamresourceful.resourcefulbees.common.registries.custom.BeeRegistry;
import com.teamresourceful.resourcefulbees.common.registries.minecraft.ModBlocks;
import com.teamresourceful.resourcefullib.common.registry.RegistryEntry;
import net.minecraft.client.entity.ClientAvatarEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesReceivedEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.client.renderstate.AvatarRenderStateModifier;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = ModConstants.MOD_ID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = ModConstants.MOD_ID, value = Dist.CLIENT)
public class ResourcefulBeesClient {

    private static final Identifier BEE_LOCATOR_OVERLAY = ModIdentifier.of("bee_locator");

    public ResourcefulBeesClient(IEventBus modEventBus) {
        ModClientFluidProperties.registerHoneyFluids();
        NeoForge.EVENT_BUS.addListener(MissingRegistryScreen::onScreenOpening);
        ClientRegistryHandler.init(modEventBus);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        PetLoader.loadAPI();
    }

    @SubscribeEvent
    public static void registerRenderStateModifiers(RegisterRenderStateModifiersEvent event) {
        event.registerAvatarEntityModifier(new AvatarRenderStateModifier() {
            @Override
            public <T extends Avatar & ClientAvatarEntity> void accept(@NonNull T avatar, @NonNull AvatarRenderState state) {
                state.setRenderData(BeeRewardRender.PET_DATA, PetInfo.getPet(avatar.getUUID()));
            }
        });
    }

    @SubscribeEvent
    public static void blockColor(RegisterColorHandlersEvent.BlockTintSources event) {
        List<HoneycombBlock> blocks = new ArrayList<>();
        ModBlocks.HONEYCOMB_BLOCKS.stream()
                .map(RegistryEntry::get)
                .filter(HoneycombBlock.class::isInstance)
                .map(HoneycombBlock.class::cast)
                .forEach(blocks::add);
        event.register(List.of(new HoneycombBlockTintSource()), blocks.toArray(new HoneycombBlock[0]));

        List<CustomHoneyBlock> honeyBlocks = new ArrayList<>();
        ModBlocks.HONEY_BLOCKS.stream()
                .map(RegistryEntry::get)
                .filter(CustomHoneyBlock.class::isInstance)
                .map(CustomHoneyBlock.class::cast)
                .forEach(honeyBlocks::add);
        event.register(List.of(new HoneyBlockTintSource()), honeyBlocks.toArray(new CustomHoneyBlock[0]));
    }

    @SubscribeEvent
    public static void registerHudLayers(RegisterHudLayersEvent event) {
        event.registerAbove(VanillaHudLayers.HOTBAR, BEE_LOCATOR_OVERLAY, BeeLocatorOverlay.INSTANCE);
    }

    @SubscribeEvent
    public static void recipesReceived(RecipesReceivedEvent event) {
        RBeesClientRecipes.update(event.getRecipeMap());
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        RBeesClientRecipes.clear();
    }

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ClientLevel level) {
            BeeRegistry.getRegistry().regenerateCustomBeeData(level.registryAccess());
        }
    }
}
