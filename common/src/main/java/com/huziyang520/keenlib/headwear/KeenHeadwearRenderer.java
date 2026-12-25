package com.huziyang520.keenlib.headwear;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;

import java.util.function.Function;

/**
 * Client-only fallback head layer for renderers that do not add vanilla's {@code CustomHeadLayer}.
 *
 * <p>Models implementing {@link HeadedModel} reuse the vanilla transform chain. Other models get the
 * item fitted to the bounding box of their {@code head} part, or to the entity's bounding box when
 * the model has no such part (slimes, squids, ghasts and similar).
 */
public final class KeenHeadwearRenderer {

    /** A hat at vanilla's head scale is 1.25 blocks wide; this keeps it 1.25x the head width. */
    private static final float HAT_WIDTH = 1.25F;
    /** How far the brim sinks below the top of the head, relative to the fitted scale. */
    private static final float BRIM_SINK = 0.2F;
    /** Vertical lift baked into an item's own {@code head} display transform, relative to the scale. */
    private static final float HEAD_DISPLAY_LIFT = 0.2F;
    private static final float MODEL_UNIT = 1.0F / 16.0F;

    private KeenHeadwearRenderer() {
    }

    public static void submit(LivingEntityRenderer<?, ?, ?> renderer, LivingEntityRenderState state,
                              PoseStack poseStack, SubmitNodeCollector collector) {
        if (state.headItem.isEmpty() || state.entityType == null) {
            return;
        }
        EntityModel<?> model = renderer.getModel();
        if (model == null) {
            return;
        }
        HeadwearTuning tuning = KeenHeadwear.tuning(state.entityType);
        poseStack.pushPose();
        model.root().translateAndRotate(poseStack);
        if (model instanceof HeadedModel headed) {
            submitHeaded(headed, tuning, state, poseStack, collector);
        } else {
            submitFitted(model, tuning, state, poseStack, collector);
        }
        poseStack.popPose();
    }

    private static void submitHeaded(HeadedModel headed, HeadwearTuning tuning, LivingEntityRenderState state,
                                     PoseStack poseStack, SubmitNodeCollector collector) {
        headed.translateToHead(poseStack);
        poseStack.translate(tuning.offsetX(), tuning.offsetY(), tuning.offsetZ());
        float scale = headed.getCustomHeadLayerScale() * tuning.scale();
        poseStack.scale(scale, scale, scale);
        poseStack.translate(0.0F, -0.25F, 0.0F);
        poseStack.rotateDegrees(Axis.YP, 180.0F + tuning.yaw());
        poseStack.scale(0.625F, -0.625F, -0.625F);
        state.headItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
    }

    private static void submitFitted(EntityModel<?> model, HeadwearTuning tuning, LivingEntityRenderState state,
                                     PoseStack poseStack, SubmitNodeCollector collector) {
        ModelPart head = findHead(model);
        if (head != null) {
            float[] box = localBox(head);
            if (box != null) {
                float width = Math.max(box[3] - box[0], box[5] - box[2]);
                float scale = width * HAT_WIDTH * tuning.scale();
                if (scale > 1.0E-4F) {
                    poseStack.pushPose();
                    head.translateAndRotate(poseStack);
                    // Model space has +y pointing down, so the top of the head is the box minimum.
                    place(box[0] + (box[3] - box[0]) * 0.5F, box[1],
                            box[2] + (box[5] - box[2]) * 0.5F, scale, tuning, state, poseStack, collector);
                    poseStack.popPose();
                    return;
                }
            }
        }
        // Models without a head part (slimes, squids, ghasts) are fitted to the entity box. The
        // renderer maps model y = 0 to 1.5 blocks above the feet before the model-space flip.
        float width = Math.min(state.boundingBoxWidth, state.boundingBoxHeight) * 0.6F;
        float scale = width * HAT_WIDTH * tuning.scale();
        if (scale > 1.0E-4F) {
            place(0.0F, 1.5F - state.boundingBoxHeight, 0.0F, scale, tuning, state, poseStack, collector);
        }
    }

    private static void place(float centerX, float topY, float centerZ, float scale, HeadwearTuning tuning,
                              LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        float anchorY = topY + (BRIM_SINK + HEAD_DISPLAY_LIFT) * scale + tuning.offsetY();
        poseStack.translate(centerX + tuning.offsetX(), anchorY, centerZ + tuning.offsetZ());
        poseStack.rotateDegrees(Axis.YP, 180.0F + tuning.yaw());
        poseStack.scale(scale, -scale, -scale);
        state.headItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
    }

    /** Looks up the model's head part by common vanilla names; returns null when there is none. */
    private static ModelPart findHead(EntityModel<?> model) {
        Function<String, ModelPart> lookup = model.root().createPartLookup();
        ModelPart part = lookup.apply("head");
        if (part == null) {
            part = lookup.apply("center_head");
        }
        return part;
    }

    /** Bounding box of a part and its children in its own pivot frame, in blocks. */
    private static float[] localBox(ModelPart part) {
        float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE,
                -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        boolean[] found = {false};
        part.visit(new PoseStack(), (pose, path, index, cube) -> {
            found[0] = true;
            box[0] = Math.min(box[0], cube.minX * MODEL_UNIT);
            box[1] = Math.min(box[1], cube.minY * MODEL_UNIT);
            box[2] = Math.min(box[2], cube.minZ * MODEL_UNIT);
            box[3] = Math.max(box[3], cube.maxX * MODEL_UNIT);
            box[4] = Math.max(box[4], cube.maxY * MODEL_UNIT);
            box[5] = Math.max(box[5], cube.maxZ * MODEL_UNIT);
        });
        return found[0] ? box : null;
    }
}
