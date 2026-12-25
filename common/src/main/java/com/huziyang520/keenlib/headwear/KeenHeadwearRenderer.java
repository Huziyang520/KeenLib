package com.huziyang520.keenlib.headwear;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.wither.WitherBossModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.AgeableMobRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Client-only headwear layer. Fits the item to the main cubes of the model's head part, following the
 * full part hierarchy and pose, and falls back to the entity box for headless models.
 */
public final class KeenHeadwearRenderer {

    private static final float HAT_WIDTH = 1.28F;
    /** How far the item anchor sits below the top of the anchor box, relative to its scale. */
    private static final float ANCHOR_DROP = 0.42F;
    private static final float MODEL_UNIT = 1.0F / 16.0F;
    private static final float MIN_CUBE_SHARE = 0.5F;
    private static final float CROWN_SHARE = 0.10F;
    private static final float WRAPPED_MARGIN = 0.2F;
    private static final float HEADLESS_WIDTH_FACTOR = 0.6F;
    private static final List<String> WITHER_HEAD_PARTS = List.of("center_head", "right_head", "left_head");

    private static final ClassValue<Boolean> CUSTOM_HEAD_TRANSFORM = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("translateToHead", PoseStack.class).getDeclaringClass() != HeadedModel.class;
            } catch (NoSuchMethodException e) {
                return false;
            }
        }
    };

    private KeenHeadwearRenderer() {
    }

    public static void submit(LivingEntityRenderer<?, ?, ?> renderer, LivingEntityRenderState state,
                              PoseStack poseStack, SubmitNodeCollector collector) {
        if (state.headItem.isEmpty() || state.entityType == null) {
            return;
        }
        EntityModel<?> model = resolveModel(renderer, state);
        if (model == null) {
            return;
        }
        poseStack.pushPose();
        try {
            submitModel(model, state, KeenHeadwear.tuning(state.entityType), state.headItem, poseStack, collector);
        } finally {
            poseStack.popPose();
        }
    }

    /** Draws headwear for a custom renderer after it has applied its own model transforms. */
    public static void submitDetached(EntityModel<?> model, EntityRenderState state, ItemStackRenderState headItem,
                                      PoseStack poseStack, SubmitNodeCollector collector) {
        if (model == null || state == null || state.entityType == null || headItem == null || headItem.isEmpty()) {
            return;
        }
        poseStack.pushPose();
        try {
            submitModel(model, state, KeenHeadwear.tuning(state.entityType), headItem, poseStack, collector);
        } finally {
            poseStack.popPose();
        }
    }

    /** Baby renderers keep the adult in {@code getModel()}; read the baby model they actually draw. */
    private static EntityModel<?> resolveModel(LivingEntityRenderer<?, ?, ?> renderer, LivingEntityRenderState state) {
        EntityModel<?> model = renderer.getModel();
        if (!state.isBaby || !(renderer instanceof AgeableMobRenderer<?, ?, ?>)) {
            return model;
        }
        try {
            Field field = AgeableMobRenderer.class.getDeclaredField("babyModel");
            field.setAccessible(true);
            EntityModel<?> baby = (EntityModel<?>) field.get(renderer);
            return baby != null ? baby : model;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return model;
        }
    }

    /** Fallback for renderers outside the vanilla living renderer pipeline, placed from the entity box. */
    public static void submitGeneric(LivingEntityRenderState state, PoseStack poseStack, SubmitNodeCollector collector) {
        if (state.headItem.isEmpty() || state.entityType == null) {
            return;
        }
        HeadwearTuning tuning = KeenHeadwear.tuning(state.entityType);
        float width = Math.min(state.boundingBoxWidth, state.boundingBoxHeight) * HEADLESS_WIDTH_FACTOR;
        float scale = width * HAT_WIDTH * tuning.scale();
        if (!(scale > 1.0E-4F)) {
            return;
        }
        poseStack.pushPose();
        try {
            poseStack.rotateDegrees(Axis.YP, 180.0F - state.bodyRot + tuning.yaw());
            poseStack.translate(tuning.offsetX(), state.boundingBoxHeight - 0.25F * scale + tuning.offsetY(), tuning.offsetZ());
            poseStack.scale(scale, scale, scale);
            state.headItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        } finally {
            poseStack.popPose();
        }
    }

    @SuppressWarnings("unchecked")
    private static void submitModel(EntityModel<?> model, EntityRenderState state, HeadwearTuning tuning,
                                    ItemStackRenderState headItem, PoseStack poseStack, SubmitNodeCollector collector) {
        ((EntityModel<EntityRenderState>) model).setupAnim(state);
        if (model instanceof HeadedModel headed && CUSTOM_HEAD_TRANSFORM.get(model.getClass())) {
            if (submitVanillaHeaded(model, headed, tuning, state, headItem, poseStack, collector)) {
                return;
            }
        }
        ModelPart root = model.root();
        Map<String, ModelPart> parts = collectParts(root);
        List<Anchor> anchors = resolveAnchors(model, root, parts, tuning);
        if (anchors.isEmpty()) {
            submitBoxFallback(model, state, tuning, headItem, poseStack, collector);
            return;
        }
        for (Anchor anchor : anchors) {
            submitAnchor(anchor, root, tuning, state, headItem, poseStack, collector);
        }
    }

    private static void submitAnchor(Anchor anchor, ModelPart root, HeadwearTuning tuning, EntityRenderState state,
                                     ItemStackRenderState headItem, PoseStack poseStack,
                                     SubmitNodeCollector collector) {
        if (anchor.width <= 1.0E-4F) {
            return;
        }
        float scale = anchor.width * HAT_WIDTH * tuning.scale();
        if (!(scale > 1.0E-4F)) {
            return;
        }
        float centerX = (float) ((anchor.box.minX + anchor.box.maxX) * 0.5);
        float centerZ = (float) ((anchor.box.minZ + anchor.box.maxZ) * 0.5);
        float anchorY = (float) anchor.box.minY + ANCHOR_DROP * scale + tuning.offsetY();
        poseStack.pushPose();
        try {
            root.translateAndRotate(poseStack);
            for (ModelPart part : anchor.chain) {
                part.translateAndRotate(poseStack);
            }
            poseStack.translate(centerX + tuning.offsetX(), anchorY, centerZ + tuning.offsetZ());
            poseStack.rotateDegrees(Axis.YP, 180.0F + tuning.yaw());
            poseStack.scale(scale, -scale, -scale);
            headItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        } finally {
            poseStack.popPose();
        }
    }

    /** Uses the model's own {@code translateToHead} chain when it overrides the vanilla transform. */
    private static boolean submitVanillaHeaded(EntityModel<?> model, HeadedModel headed, HeadwearTuning tuning,
                                               EntityRenderState state, ItemStackRenderState headItem, PoseStack poseStack,
                                               SubmitNodeCollector collector) {
        if (headed.getHead() == null) {
            return false;
        }
        float scale = headed.getCustomHeadLayerScale() * tuning.scale();
        if (!(scale > 1.0E-4F)) {
            return true;
        }
        poseStack.pushPose();
        try {
            model.root().translateAndRotate(poseStack);
            headed.translateToHead(poseStack);
            poseStack.translate(tuning.offsetX(), tuning.offsetY(), tuning.offsetZ());
            poseStack.scale(scale, scale, scale);
            poseStack.translate(0.0F, -0.25F, 0.0F);
            poseStack.rotateDegrees(Axis.YP, 180.0F + tuning.yaw());
            poseStack.scale(0.625F, -0.625F, -0.625F);
            headItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        } finally {
            poseStack.popPose();
        }
        return true;
    }

    /** Places the item on the entity box when the model exposes no usable head part. */
    private static void submitBoxFallback(EntityModel<?> model, EntityRenderState state, HeadwearTuning tuning,
                                          ItemStackRenderState headItem, PoseStack poseStack,
                                          SubmitNodeCollector collector) {
        float width = Math.min(state.boundingBoxWidth, state.boundingBoxHeight) * HEADLESS_WIDTH_FACTOR;
        float scale = width * HAT_WIDTH * tuning.scale();
        if (!(scale > 1.0E-4F)) {
            return;
        }
        float topY = 1.5F - state.boundingBoxHeight;
        float anchorY = topY + ANCHOR_DROP * scale + tuning.offsetY();
        model.root().translateAndRotate(poseStack);
        poseStack.translate(tuning.offsetX(), anchorY, tuning.offsetZ());
        poseStack.rotateDegrees(Axis.YP, 180.0F + tuning.yaw());
        poseStack.scale(scale, -scale, -scale);
        headItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
    }

    private record Anchor(List<ModelPart> chain, AABB box, float width) {
    }

    private record ModelCube(String path, AABB box, float volume) {
    }

    private static List<Anchor> resolveAnchors(EntityModel<?> model, ModelPart root, Map<String, ModelPart> parts,
                                               HeadwearTuning tuning) {
        if (tuning.anchorPart() == null && model instanceof WitherBossModel) {
            List<Anchor> heads = new ArrayList<>();
            for (String name : WITHER_HEAD_PARTS) {
                Anchor head = anchorForPath("/" + name, parts);
                if (head != null) {
                    heads.add(head);
                }
            }
            if (!heads.isEmpty()) {
                return List.copyOf(heads);
            }
        }
        Anchor anchor = resolveAnchor(model, root, parts, tuning);
        return anchor == null ? List.of() : List.of(anchor);
    }

    private static Anchor anchorForPath(String path, Map<String, ModelPart> parts) {
        AABB box = measure(parts.get(path));
        return box == null ? null : makeAnchor(path, parts, box);
    }

    private static Anchor resolveAnchor(EntityModel<?> model, ModelPart root, Map<String, ModelPart> parts,
                                        HeadwearTuning tuning) {
        if (tuning.anchorPart() != null) {
            ModelPart explicit = root.createPartLookup().apply(tuning.anchorPart());
            if (explicit != null) {
                String path = pathOf(parts, explicit);
                AABB box = measure(explicit);
                if (path != null && box != null) {
                    return makeAnchor(path, parts, box);
                }
            }
        }
        String headPath = findHead(parts);
        if (headPath != null) {
            ModelPart head = parts.get(headPath);
            AABB box = head == null ? null : measure(head);
            if (box != null) {
                List<ModelCube> cubes = modelCubes(root, parts);
                float headTop = transformPoint(chainPose(root, headPath), box).y;
                ModelCube top = highestSubject(cubes);
                if (top != null && headTop > top.box.minY + WRAPPED_MARGIN
                        && boxCenterInside(chainPose(root, headPath), box, top.box)) {
                    AABB topBox = measure(parts.get(top.path));
                    if (topBox != null) {
                        return makeAnchor(top.path, parts, topBox);
                    }
                }
                return makeAnchor(headPath, parts, box);
            }
        }
        if (model instanceof HeadedModel headed) {
            ModelPart head = headed.getHead();
            if (head != null) {
                String path = pathOf(parts, head);
                AABB box = measure(head);
                if (path != null && box != null) {
                    return makeAnchor(path, parts, box);
                }
            }
        }
        ModelCube largest = largestCube(modelCubes(root, parts));
        if (largest != null) {
            AABB box = measure(parts.get(largest.path));
            if (box != null) {
                // Headless bodies are long and flat; the narrow horizontal side gives a sane hat width.
                float width = (float) Math.min(box.getXsize(), box.getZsize());
                Anchor anchor = makeAnchor(largest.path, parts, box);
                if (anchor != null) {
                    return new Anchor(anchor.chain, box, width < 0.02F ? anchor.width : width);
                }
            }
        }
        return null;
    }

    private static Anchor makeAnchor(String path, Map<String, ModelPart> parts, AABB box) {
        List<ModelPart> chain = new ArrayList<>();
        if (!path.isEmpty()) {
            ModelPart part = parts.get("");
            for (String name : path.substring(1).split("/")) {
                if (part == null) {
                    return null;
                }
                part = part.getChild(name);
                if (part == null) {
                    return null;
                }
                chain.add(part);
            }
        }
        float width = (float) box.getXsize();
        if (width < 0.02F) {
            width = (float) box.getZsize();
        }
        return new Anchor(List.copyOf(chain), box, width);
    }

    private static Map<String, ModelPart> collectParts(ModelPart root) {
        Set<String> paths = new LinkedHashSet<>();
        root.visit(new PoseStack(), (pose, path, cubeIndex, cube) -> paths.add(path));
        Map<String, ModelPart> map = new LinkedHashMap<>();
        map.put("", root);
        for (String path : paths) {
            if (path.isEmpty()) {
                continue;
            }
            ModelPart part = root;
            StringBuilder sb = new StringBuilder();
            for (String name : path.substring(1).split("/")) {
                part = part == null ? null : part.getChild(name);
                if (part == null) {
                    break;
                }
                sb.append('/').append(name);
                map.putIfAbsent(sb.toString(), part);
            }
        }
        return map;
    }

    private static String pathOf(Map<String, ModelPart> parts, ModelPart target) {
        for (Map.Entry<String, ModelPart> entry : parts.entrySet()) {
            if (entry.getValue() == target) {
                return entry.getKey();
            }
        }
        return null;
    }

    private static String findHead(Map<String, ModelPart> parts) {
        String best = null;
        for (String path : parts.keySet()) {
            if (path.isEmpty()) {
                continue;
            }
            String name = path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
            if (name.contains("head") && name.contains("center") && (best == null || path.length() < best.length())) {
                best = path;
            }
        }
        if (best != null) {
            return best;
        }
        for (String path : parts.keySet()) {
            if (path.isEmpty()) {
                continue;
            }
            String name = path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
            if (name.contains("head") && (best == null || path.length() < best.length())) {
                best = path;
            }
        }
        return best;
    }

    private static boolean isHatPath(String path) {
        if (path.isEmpty()) {
            return false;
        }
        for (String name : path.substring(1).split("/")) {
            if (name.toLowerCase(Locale.ROOT).startsWith("hat")) {
                return true;
            }
        }
        return false;
    }

    private static boolean pathVisible(Map<String, ModelPart> parts, String path) {
        ModelPart root = parts.get("");
        if (root != null && !root.visible) {
            return false;
        }
        if (path.isEmpty()) {
            return true;
        }
        StringBuilder sb = new StringBuilder();
        for (String name : path.substring(1).split("/")) {
            sb.append('/').append(name);
            ModelPart part = parts.get(sb.toString());
            if (part != null && !part.visible) {
                return false;
            }
        }
        return true;
    }

    private static Matrix4f selfPose(ModelPart part) {
        PoseStack stack = new PoseStack();
        part.translateAndRotate(stack);
        return new Matrix4f(stack.last().pose());
    }

    private static Matrix4f chainPose(ModelPart root, String path) {
        PoseStack stack = new PoseStack();
        root.translateAndRotate(stack);
        if (!path.isEmpty()) {
            ModelPart part = root;
            for (String name : path.substring(1).split("/")) {
                part = part == null ? null : part.getChild(name);
                if (part == null) {
                    break;
                }
                part.translateAndRotate(stack);
            }
        }
        return new Matrix4f(stack.last().pose());
    }

    private static Vector3f transformPoint(Matrix4f matrix, AABB box) {
        return matrix.transformPosition(
                (float) ((box.minX + box.maxX) * 0.5),
                (float) box.minY,
                (float) ((box.minZ + box.maxZ) * 0.5),
                new Vector3f());
    }

    /** True when the head's centre lies within the horizontal footprint of a covering part. */
    private static boolean boxCenterInside(Matrix4f matrix, AABB box, AABB cover) {
        Vector3f center = matrix.transformPosition(
                (float) ((box.minX + box.maxX) * 0.5),
                (float) ((box.minY + box.maxY) * 0.5),
                (float) ((box.minZ + box.maxZ) * 0.5),
                new Vector3f());
        return center.x >= cover.minX && center.x <= cover.maxX
                && center.z >= cover.minZ && center.z <= cover.maxZ;
    }

    private static AABB transformCube(Matrix4f matrix, ModelPart.Cube cube) {
        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        Vector3f v = new Vector3f();
        for (int i = 0; i < 8; i++) {
            float x = ((i & 1) == 0 ? cube.minX : cube.maxX) * MODEL_UNIT;
            float y = ((i & 2) == 0 ? cube.minY : cube.maxY) * MODEL_UNIT;
            float z = ((i & 4) == 0 ? cube.minZ : cube.maxZ) * MODEL_UNIT;
            matrix.transformPosition(x, y, z, v);
            minX = Math.min(minX, v.x());
            maxX = Math.max(maxX, v.x());
            minY = Math.min(minY, v.y());
            maxY = Math.max(maxY, v.y());
            minZ = Math.min(minZ, v.z());
            maxZ = Math.max(maxZ, v.z());
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static List<ModelCube> modelCubes(ModelPart root, Map<String, ModelPart> parts) {
        List<ModelCube> cubes = new ArrayList<>();
        root.visit(new PoseStack(), (pose, path, cubeIndex, cube) -> {
            if (!pathVisible(parts, path) || isHatPath(path)) {
                return;
            }
            float dx = cube.maxX - cube.minX;
            float dy = cube.maxY - cube.minY;
            float dz = cube.maxZ - cube.minZ;
            if (dx <= 0.0F || dy <= 0.0F || dz <= 0.0F) {
                return;
            }
            cubes.add(new ModelCube(path, transformCube(pose.pose(), cube), dx * dy * dz));
        });
        return cubes;
    }

    private static ModelCube largestCube(List<ModelCube> cubes) {
        ModelCube best = null;
        for (ModelCube cube : cubes) {
            if (best == null || cube.volume > best.volume) {
                best = cube;
            }
        }
        return best;
    }

    private static ModelCube highestSubject(List<ModelCube> cubes) {
        float max = 0.0F;
        for (ModelCube cube : cubes) {
            max = Math.max(max, cube.volume);
        }
        if (max <= 0.0F) {
            return null;
        }
        ModelCube best = null;
        for (ModelCube cube : cubes) {
            if (cube.volume < max * MIN_CUBE_SHARE) {
                continue;
            }
            if (best == null || cube.box.minY < best.box.minY) {
                best = cube;
            }
        }
        return best;
    }

    private static AABB measure(ModelPart part) {
        if (part == null) {
            return null;
        }
        Map<String, ModelPart> local = collectParts(part);
        Matrix4f inverse = new Matrix4f(selfPose(part)).invert();
        List<ModelCube> cubes = new ArrayList<>();
        part.visit(new PoseStack(), (pose, path, cubeIndex, cube) -> {
            if (!pathVisible(local, path) || isHatPath(path)) {
                return;
            }
            float dx = cube.maxX - cube.minX;
            float dy = cube.maxY - cube.minY;
            float dz = cube.maxZ - cube.minZ;
            if (dx <= 0.0F || dy <= 0.0F || dz <= 0.0F) {
                return;
            }
            Matrix4f matrix = new Matrix4f(inverse).mul(pose.pose());
            cubes.add(new ModelCube(path, transformCube(matrix, cube), dx * dy * dz));
        });
        if (cubes.isEmpty()) {
            return null;
        }
        ModelCube main = largestCube(cubes);
        if (main == null) {
            return null;
        }
        // A substantial cube stacked above the main one is the real crown (camel ridge, stacked caps).
        ModelCube crown = null;
        float crownFloor = main.volume * CROWN_SHARE;
        for (ModelCube cube : cubes) {
            if (cube == main || cube.volume < crownFloor || cube.box.minY >= main.box.minY) {
                continue;
            }
            if (crown == null || cube.box.minY < crown.box.minY) {
                crown = cube;
            }
        }
        if (crown != null) {
            return crown.box;
        }
        float max = main.volume;
        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        for (ModelCube cube : cubes) {
            if (cube != main) {
                if (cube.volume < max * MIN_CUBE_SHARE) {
                    continue;
                }
                double cx = (cube.box.minX + cube.box.maxX) * 0.5;
                double cz = (cube.box.minZ + cube.box.maxZ) * 0.5;
                if (cx < main.box.minX || cx > main.box.maxX || cz < main.box.minZ || cz > main.box.maxZ) {
                    continue;
                }
            }
            minX = Math.min(minX, cube.box.minX);
            minY = Math.min(minY, cube.box.minY);
            minZ = Math.min(minZ, cube.box.minZ);
            maxX = Math.max(maxX, cube.box.maxX);
            maxY = Math.max(maxY, cube.box.maxY);
            maxZ = Math.max(maxZ, cube.box.maxZ);
        }
        return new AABB(minX, minY, minZ, maxX, maxY, maxZ);
    }
}
