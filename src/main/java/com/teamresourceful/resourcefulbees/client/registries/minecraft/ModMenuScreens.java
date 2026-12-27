package com.teamresourceful.resourcefulbees.client.registries.minecraft;

import com.teamresourceful.resourcefulbees.client.screen.*;
import com.teamresourceful.resourcefulbees.client.screen.beecon.EnderBeeconScreen;
import com.teamresourceful.resourcefulbees.common.lib.constants.ModConstants;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.NonNull;

public class ModMenuScreens {

    private static final DeferredRegister<MenuScreens.ScreenConstructor<?, ?>> MENU_SCREENS = DeferredRegister.create(ClientRegistries.MENU_SCREEN, ModConstants.MOD_ID);

    static {
        register("apiary", ApiaryScreen::new);
        register("centrifuge", CentrifugeScreen::new);
        register("breeder", BreederScreen::new);
        register("solidification_chamber", SolidificationChamberScreen::new);
        register("ender_beecon", EnderBeeconScreen::new);
        register("honey_generator", HoneyGeneratorScreen::new);
        register("honey_pot", HoneyPotScreen::new);
        register("colony_controller", ColonyControllerScreen::new);
    }

    private static <M extends AbstractContainerMenu, S extends Screen & MenuAccess<M>> void register(String name, MenuScreens.ScreenConstructor<M, @NonNull S> constructor) {
        MENU_SCREENS.register(name, () -> constructor);
    }

    public static void init(IEventBus modEventBus) {
        MENU_SCREENS.register(modEventBus);
    }
}
