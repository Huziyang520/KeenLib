package com.huziyang520.keenlib.accessory;

import com.huziyang520.keenlib.Constants;
import com.huziyang520.keenlib.platform.Services;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.lang.reflect.InvocationHandler;
import java.util.List;
import java.util.function.Supplier;

/**
 * Client-only bridge that renders a head wearable with the same transform chain as vanilla's
 * {@code CustomHeadLayer}, so accessory slots and the helmet slot put the model in one place.
 */
final class AccessoryRenderers {

    private static final String CURIOS = "top.theillusivec4.curios.api.";
    private static final String TRINKETS = "eu.pb4.trinkets.api.";

    private AccessoryRenderers() {
    }

    static void register(Item item) {
        if (isLoaded("trinkets_updated")) {
            try {
                registerTrinkets(item);
            } catch (Throwable t) {
                Constants.LOG.warn("Trinkets Updated head renderer unavailable", t);
            }
        }
        if (isLoaded("curios")) {
            try {
                registerCurios(item);
            } catch (Throwable t) {
                Constants.LOG.warn("Curios head renderer unavailable", t);
            }
        }
    }

    private static boolean isLoaded(String modId) {
        return Services.PLATFORM.isModLoaded(modId);
    }

    private static void registerTrinkets(Item item) throws ReflectiveOperationException {
        Class<?> rendererType = Class.forName(TRINKETS + "client.TrinketRenderer");
        Object renderer = Proxy.newProxyInstance(rendererType.getClassLoader(), new Class<?>[]{rendererType},
                (proxy, method, args) -> {
                    if ("submit".equals(method.getName()) && args != null && args.length == 9) {
                        Object slot = args[1];
                        if (trinketsSlotMatches(slot, AccessorySlot.HEAD.trinketsId())) {
                            renderHeadItem((ItemStack) args[0], args[2], (PoseStack) args[3],
                                    (SubmitNodeCollector) args[4], (Integer) args[5],
                                    (LivingEntityRenderState) args[6]);
                        }
                        return null;
                    }
                    return fallback(proxy, method, args);
                });
        Class<?> registry = Class.forName(TRINKETS + "client.TrinketRendererRegistry");
        registry.getMethod("registerRenderer", Item.class, rendererType).invoke(null, item, renderer);
    }

    private static void registerCurios(Item item) throws ReflectiveOperationException {
        Class<?> rendererType = Class.forName(CURIOS + "client.ICurioRenderer");
        Object renderer = Proxy.newProxyInstance(rendererType.getClassLoader(), new Class<?>[]{rendererType},
                (proxy, method, args) -> {
                    if ("render".equals(method.getName()) && args != null && args.length == 10) {
                        Object context = args[1];
                        if (curiosSlotMatches(context, AccessorySlot.HEAD.curiosId())) {
                            Object parent = args[6];
                            Object model = parent instanceof RenderLayerParent<?, ?> layerParent
                                    ? layerParent.getModel() : null;
                            renderHeadItem((ItemStack) args[0], model, (PoseStack) args[2],
                                    (SubmitNodeCollector) args[3], (Integer) args[4],
                                    (LivingEntityRenderState) args[5]);
                        }
                        return null;
                    }
                    return fallback(proxy, method, args);
                });
        Object supplier = Proxy.newProxyInstance(Supplier.class.getClassLoader(), new Class<?>[]{Supplier.class},
                (proxy, method, args) -> "get".equals(method.getName())
                        ? renderer : fallback(proxy, method, args));
        rendererType.getMethod("register", Item.class, Supplier.class).invoke(null, item, supplier);

        // Curios adds a "Slot: <name>" line to every item that fits a slot. Registering a curio item
        // whose getSlotsTooltip returns nothing replaces that default line with no line.
        Class<?> curioItemType = Class.forName(CURIOS + "type.capability.ICurioItem");
        Object curioItem = Proxy.newProxyInstance(curioItemType.getClassLoader(), new Class<?>[]{curioItemType},
                (proxy, method, args) -> {
                    if ("getSlotsTooltip".equals(method.getName()) && args != null && args.length == 3) {
                        return List.of();
                    }
                    if (method.isDefault()) {
                        return InvocationHandler.invokeDefault(proxy, method, args);
                    }
                    return fallback(proxy, method, args);
                });
        Class<?> api = Class.forName(CURIOS + "CuriosApi");
        api.getMethod("registerCurio", Item.class, curioItemType).invoke(null, item, curioItem);
    }

    /** Reads the slot id through the public interface, so non-public implementation classes are fine. */
    private static boolean trinketsSlotMatches(Object slotAccess, String expectedId) {
        try {
            Class<?> accessType = Class.forName(TRINKETS + "TrinketSlotAccess");
            Object slotType = accessType.getMethod("slotType").invoke(slotAccess);
            Class<?> slotTypeType = Class.forName(TRINKETS + "SlotType");
            Object slotId = slotTypeType.getMethod("getId").invoke(slotType);
            return expectedId.equals(slotId);
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean curiosSlotMatches(Object slotContext, String expectedId) {
        try {
            Class<?> contextType = Class.forName(CURIOS + "SlotContext");
            return expectedId.equals(contextType.getMethod("identifier").invoke(slotContext));
        } catch (Throwable t) {
            return false;
        }
    }

    private static void renderHeadItem(ItemStack stack, Object modelObject, PoseStack poseStack,
                                       SubmitNodeCollector collector, int light,
                                       LivingEntityRenderState renderState) {
        if (stack == null || stack.isEmpty() || modelObject == null || renderState == null
                || !(modelObject instanceof EntityModel<?> model) || !(modelObject instanceof HeadedModel headed)) {
            return;
        }
        poseStack.pushPose();
        try {
            model.root().translateAndRotate(poseStack);
            headed.translateToHead(poseStack);
            float scale = headed.getCustomHeadLayerScale();
            poseStack.scale(scale, scale, scale);
            poseStack.translate(0.0F, -0.25F, 0.0F);
            poseStack.rotateDegrees(Axis.YP, 180.0F);
            poseStack.scale(0.625F, -0.625F, -0.625F);

            ItemStackRenderState renderStateItems = new ItemStackRenderState();
            Minecraft minecraft = Minecraft.getInstance();
            minecraft.getItemModelResolver().updateForTopItem(renderStateItems, stack, ItemDisplayContext.HEAD,
                    minecraft.level, null, 0);
            if (!renderStateItems.isEmpty()) {
                renderStateItems.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY,
                        renderState.outlineColor);
            }
        } finally {
            poseStack.popPose();
        }
    }

    private static Object fallback(Object proxy, Method method, Object[] args) {
        switch (method.getName()) {
            case "equals":
                return proxy == (args == null ? null : args[0]);
            case "hashCode":
                return System.identityHashCode(proxy);
            case "toString":
                return "KeenLib accessory renderer";
            default:
                break;
        }
        Class<?> type = method.getReturnType();
        if (type == boolean.class) {
            return false;
        }
        if (type == int.class) {
            return 0;
        }
        if (type == float.class) {
            return 0.0F;
        }
        if (type == double.class) {
            return 0.0D;
        }
        if (type == long.class) {
            return 0L;
        }
        return null;
    }
}
