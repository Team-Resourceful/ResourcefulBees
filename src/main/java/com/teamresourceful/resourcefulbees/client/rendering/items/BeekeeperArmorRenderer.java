
package com.teamresourceful.resourcefulbees.client.rendering.items;

import com.geckolib.renderer.GeoArmorRenderer;
import com.geckolib.renderer.base.BoneSnapshots;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.teamresourceful.resourcefulbees.client.model.armor.BeekeeperArmorModel;
import com.teamresourceful.resourcefulbees.common.items.BeekeeperArmorItem;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import org.jspecify.annotations.NonNull;

import java.util.Objects;

public class BeekeeperArmorRenderer<R extends HumanoidRenderState & GeoRenderState> extends GeoArmorRenderer<BeekeeperArmorItem, @NonNull R> {

    public BeekeeperArmorRenderer() {
        super(new BeekeeperArmorModel());
    }

    @Override
    public void adjustModelBonesForRender(RenderPassInfo<@NonNull R> renderPassInfo, @NonNull BoneSnapshots snapshots) {
        R state = renderPassInfo.renderState();

        if (!state.isBaby) {
            super.adjustModelBonesForRender(renderPassInfo, snapshots);
            return;
        }

        EquipmentSlot slot = Objects.requireNonNull(
                state.getGeckolibData(CURRENT_SLOT));

        HumanoidModel<?> baseModel = Objects.requireNonNull(
                state.getGeckolibData(BASE_MODEL));

        setupBaseModel(baseModel, state);

        for (ArmorSegment segment : getSegmentsForSlot(state, slot)) {
            snapshots.get(getBoneNameForSegment(state, segment))
                    .ifPresent(snapshot -> {
                        ModelPart part = segment.modelPartGetter.apply(baseModel);

                        float armOffset = switch (segment) {
                            case LEFT_ARM -> -0.5f;
                            case RIGHT_ARM -> 0.5f;
                            default -> 0f;
                        };

                        snapshot.setRotX(-part.xRot)
                                .setRotY(-part.yRot)
                                .setRotZ(part.zRot)
                                .setTranslateX(
                                        part.x - getBabyPivotX(segment) + armOffset)
                                .setTranslateY(getBabyPivotY(segment) - part.y)
                                .setTranslateZ(part.z - getBabyPivotZ(segment));
                    });
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void setupBaseModel(HumanoidModel model, HumanoidRenderState state) {
        model.setupAnim(state);
    }

    private static float getBabyPivotX(ArmorSegment segment) {
        return switch (segment) {
            case LEFT_ARM -> 3.5f;
            case RIGHT_ARM -> -3.5f;
            case LEFT_LEG, LEFT_FOOT -> 1.5f;
            case RIGHT_LEG, RIGHT_FOOT -> -1.5f;
            default -> 0f;
        };
    }

    private static float getBabyPivotY(ArmorSegment segment) {
        return switch (segment) {
            case HEAD -> 15f;
            case CHEST -> 18f;
            case LEFT_ARM, RIGHT_ARM -> 15.5f;
            case LEFT_LEG, RIGHT_LEG,
                 LEFT_FOOT, RIGHT_FOOT -> 20f;
        };
    }

    private static float getBabyPivotZ(ArmorSegment segment) {
        return switch (segment) {
            case LEFT_LEG, RIGHT_LEG,
                 LEFT_FOOT, RIGHT_FOOT -> 0.5f;
            default -> 0f;
        };
    }
}
