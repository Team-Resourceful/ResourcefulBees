package com.teamresourceful.resourcefulbees.client.registries.minecraft;

import com.teamresourceful.resourcefulbees.api.registry.BeeRegistry;
import com.teamresourceful.resourcefulbees.client.rendering.entities.CustomBeeRenderer;
import com.teamresourceful.resourcefulbees.common.entities.entity.ThrownPollenItem;
import com.teamresourceful.resourcefulbees.common.lib.constants.ModConstants;
import com.teamresourceful.resourcefulbees.common.lib.constants.ModIdentifier;
import com.teamresourceful.resourcefulbees.common.registries.compat.NamespacedRegistry;
import com.teamresourceful.resourcefulbees.common.registries.minecraft.ModEntities;
import com.teamresourceful.resourcefullib.common.registry.ResourcefulRegistries;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

public class ModEntityRenderers {

    private static final NamespacedRegistry<EntityRendererProvider<?>> ENTITY_RENDERERS =
            new NamespacedRegistry<>(
                    ResourcefulRegistries.create(
                            BuiltInClientRegistries.ENTITY_RENDERER,
                            ModConstants.MOD_ID
                    ),
                    namespace -> ResourcefulRegistries.create(
                            BuiltInClientRegistries.ENTITY_RENDERER,
                            namespace
                    )
            );

    static {
        ModEntityRenderers.<ThrownPollenItem>register("thrown_pollen", ThrownItemRenderer::new);

        ModEntities.getModBees().forEach((id, entityType) ->
                register(
                        entityType.getId(),
                        context -> new CustomBeeRenderer<>(
                                context,
                                BeeRegistry.get()
                                        .getBeeData(id)
                                        .getRenderData()
                        )
                )
        );
    }

    private static <T extends Entity> void register(Identifier id, EntityRendererProvider<T> provider) {
        ENTITY_RENDERERS.register(id, () -> provider);
    }

    private static <T extends Entity> void register(String name, EntityRendererProvider<T> provider) {
        register(ModIdentifier.of(name), provider);
    }

    public static void init() {
        ENTITY_RENDERERS.init();
    }
}
