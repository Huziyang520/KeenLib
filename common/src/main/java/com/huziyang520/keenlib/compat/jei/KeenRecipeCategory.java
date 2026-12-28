package com.huziyang520.keenlib.compat.jei;

import com.huziyang520.keenlib.Constants;
import com.huziyang520.keenlib.recipe.KeenConversionRecipe;
import com.huziyang520.keenlib.recipe.KeenFluidIngredient;
import com.huziyang520.keenlib.recipe.KeenItemInput;
import com.huziyang520.keenlib.recipe.KeenOutputProtection;
import com.huziyang520.keenlib.recipe.KeenRecipeKind;
import com.huziyang520.keenlib.recipe.KeenRecipeOutput;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * JEI category shared by the five KeenLib in-world conversion recipe types. Every kind uses
 * JEI's vanilla recipe arrow, with the lightning bolt glyph prepended for lightning recipes;
 * fluid inputs and outputs use JEI's fluid renderer so the actual fluid is previewed in the slot.
 */
public final class KeenRecipeCategory implements IRecipeCategory<RecipeHolder<KeenConversionRecipe>> {

    private static final int COLUMNS = 3;
    private static final int SLOT = 18;
    private static final int GRID_WIDTH = COLUMNS * SLOT;
    private static final int MARGIN_X = 8;
    private static final int GAP = 6;
    private static final int CONTENT_TOP = 4;
    private static final int TOP = CONTENT_TOP + 1;
    private static final int INPUT_X = MARGIN_X + 1;
    private static final int ARROW_WIDTH = 22;
    private static final int ARROW_HEIGHT = 16;
    private static final int FLUID_SIZE = 16;
    // Vertically centered on the first slot row (16 px ingredient area).
    private static final int ARROW_Y = TOP + (FLUID_SIZE - ARROW_HEIGHT) / 2;
    // Lightning recipes keep the bolt glyph from the left of the 28x16 lightning texture.
    private static final int BOLT_WIDTH = 17;
    private static final int BOLT_GAP = 1;
    private static final int LIGHTNING_TEXTURE_WIDTH = 28;
    private static final int INFO_X = MARGIN_X;
    private static final int INFO_GAP = 6;
    private static final int LINE_HEIGHT = 10;
    private static final int BOTTOM_PADDING = 5;
    private static final int MIN_HEIGHT = 40;
    private static final int INFO_COLOR = 0xFF404040;
    private static final int SUCCESS_COLOR = 0xFF2E7D32;
    private static final int PARTIAL_COLOR = 0xFFB26A00;
    private static final long FLUID_AMOUNT = 1000L;
    private static final Identifier LIGHTNING_TEXTURE = Identifier.fromNamespaceAndPath(
            Constants.MOD_ID, "textures/gui/jei/arrow_lightning.png");

    private final KeenRecipeKind kind;
    private final IRecipeType<RecipeHolder<KeenConversionRecipe>> recipeType;
    private final IDrawable icon;
    private final IDrawable arrow;
    private final IDrawable bolt;
    private final int width;
    private final int arrowX;
    private final int outputX;
    private int height;

    KeenRecipeCategory(KeenRecipeKind kind, IGuiHelper guiHelper) {
        this.kind = kind;
        this.recipeType = createRecipeType(kind);
        this.icon = guiHelper.createDrawableItemLike(iconItem(kind));
        this.arrow = guiHelper.getRecipeArrow();
        int arrowZone = ARROW_WIDTH;
        if (kind == KeenRecipeKind.LIGHTNING) {
            arrowZone += BOLT_WIDTH + BOLT_GAP;
            this.bolt = guiHelper.drawableBuilder(LIGHTNING_TEXTURE, 0, 0, BOLT_WIDTH, ARROW_HEIGHT)
                    .setTextureSize(LIGHTNING_TEXTURE_WIDTH, ARROW_HEIGHT)
                    .build();
        } else {
            this.bolt = null;
        }
        this.arrowX = MARGIN_X + GRID_WIDTH + GAP;
        this.outputX = arrowX + arrowZone + GAP + 1;
        this.width = MARGIN_X * 2 + GRID_WIDTH * 2 + GAP * 2 + arrowZone;
        this.height = computeHeight(contentBottom(1, 1, 0), 4);
    }

    KeenRecipeKind kind() {
        return kind;
    }

    @Override
    public IRecipeType<RecipeHolder<KeenConversionRecipe>> getRecipeType() {
        return recipeType;
    }

    @Override
    public Component getTitle() {
        return Component.translatable(kind.translationKey());
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public Identifier getIdentifier(RecipeHolder<KeenConversionRecipe> holder) {
        return holder.id().identifier();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<KeenConversionRecipe> holder, IFocusGroup focuses) {
        KeenConversionRecipe recipe = holder.value();

        int inputCell = 0;
        if (kind == KeenRecipeKind.FLUID_CRAFTING) {
            addFluidInput(builder, recipe, inputCell++);
        }
        for (KeenItemInput input : recipe.inputs()) {
            int x = INPUT_X + (inputCell % COLUMNS) * SLOT;
            int y = TOP + (inputCell / COLUMNS) * SLOT;
            inputCell++;
            builder.addSlot(RecipeIngredientRole.INPUT, x, y)
                    .setStandardSlotBackground()
                    .addItemStacks(ingredientStacks(input))
                    .addRichTooltipCallback((slotView, tooltip) -> {
                        tooltip.add(Component.translatable("jei.keenlib.input_count", input.count()));
                        tooltip.add(Component.translatable("jei.keenlib.input_hint"));
                    });
        }

        int outputCell = 0;
        for (KeenRecipeOutput output : recipe.outputs()) {
            addOutput(builder, recipe, output, false, outputCell++);
        }
        for (KeenRecipeOutput output : recipe.byproducts()) {
            addOutput(builder, recipe, output, true, outputCell++);
        }
    }

    @Override
    public void draw(RecipeHolder<KeenConversionRecipe> holder, IRecipeSlotsView recipeSlotsView,
                     GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        KeenConversionRecipe recipe = holder.value();
        Font font = Minecraft.getInstance().font;

        int vanillaArrowX = arrowX;
        if (bolt != null) {
            bolt.draw(guiGraphics, arrowX, ARROW_Y);
            vanillaArrowX += BOLT_WIDTH + BOLT_GAP;
        }
        arrow.draw(guiGraphics, vanillaArrowX, ARROW_Y);

        int infoTop = contentBottom(recipe) + INFO_GAP;
        List<Component> lines = infoLines(recipe);
        for (int i = 0; i < lines.size(); i++) {
            int color = i == 0 ? successColor(recipe.chance()) : INFO_COLOR;
            // No drop shadow: on the light JEI panel a dark shadow reads as a ghosted second copy.
            guiGraphics.text(font, lines.get(i), INFO_X, infoTop + i * LINE_HEIGHT, color, false);
        }
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, RecipeHolder<KeenConversionRecipe> holder,
                           IRecipeSlotsView recipeSlotsView, double mouseX, double mouseY) {
        KeenConversionRecipe recipe = holder.value();
        if (recipe.chance() < 1.0) {
            tooltip.add(Component.translatable(recipe.consumeOnFailure()
                    ? "jei.keenlib.consume_on_failure" : "jei.keenlib.keep_on_failure"));
        }
        if (kind == KeenRecipeKind.FLUID_CRAFTING && recipe.consumeFluid() > 0.0 && !hasFluidOutput(recipe)) {
            tooltip.add(Component.translatable("jei.keenlib.consume_fluid", percent(recipe.consumeFluid())));
        }
    }

    /**
     * Recomputes the category height from the recipes currently registered, keeping at least
     * {@link #MIN_HEIGHT} and enough room for the tallest info block.
     */
    void updateHeight(Collection<RecipeHolder<KeenConversionRecipe>> holders) {
        int maxBottom = contentBottom(1, 1, 0);
        int maxLines = 1;
        for (RecipeHolder<KeenConversionRecipe> holder : holders) {
            maxBottom = Math.max(maxBottom, contentBottom(holder.value()));
            maxLines = Math.max(maxLines, infoLines(holder.value()).size());
        }
        this.height = computeHeight(maxBottom, maxLines);
    }

    private int computeHeight(int contentBottom, int infoLines) {
        return Math.max(MIN_HEIGHT, contentBottom + INFO_GAP + infoLines * LINE_HEIGHT + BOTTOM_PADDING);
    }

    private int contentBottom(KeenConversionRecipe recipe) {
        int inputCells = recipe.inputs().size() + (kind == KeenRecipeKind.FLUID_CRAFTING ? 1 : 0);
        return contentBottom(inputCells, recipe.outputs().size(), recipe.byproducts().size());
    }

    private int contentBottom(int inputCells, int outputCount, int byproductCount) {
        int inputBottom = TOP - 1 + rows(inputCells) * SLOT;
        int outputBottom = TOP - 1 + rows(outputCount + byproductCount) * SLOT;
        return Math.max(inputBottom, outputBottom);
    }

    private void addFluidInput(IRecipeLayoutBuilder builder, KeenConversionRecipe recipe, int cell) {
        KeenFluidIngredient ingredient = recipe.fluid();
        int x = INPUT_X + (cell % COLUMNS) * SLOT;
        int y = TOP + (cell / COLUMNS) * SLOT;
        IRecipeSlotBuilder slot = builder.addSlot(RecipeIngredientRole.INPUT, x, y)
                .setStandardSlotBackground()
                .setFluidRenderer(FLUID_AMOUNT, false, FLUID_SIZE, FLUID_SIZE);
        for (Fluid fluid : ingredient.matchingFluids()) {
            slot.addFluidStack(fluid, FLUID_AMOUNT);
        }
        slot.addRichTooltipCallback((slotView, tooltip) -> {
            tooltip.add(Component.translatable("jei.keenlib.fluid_input"));
            tooltip.add(Component.translatable(recipe.sourceOnly()
                    ? "jei.keenlib.source_only" : "jei.keenlib.any_fluid_state"));
            if (hasFluidOutput(recipe)) {
                tooltip.add(Component.translatable("jei.keenlib.fluid_replaced"));
            } else if (recipe.consumeFluid() > 0.0) {
                tooltip.add(Component.translatable("jei.keenlib.consume_fluid", percent(recipe.consumeFluid())));
            }
        });
    }

    private void addOutput(IRecipeLayoutBuilder builder, KeenConversionRecipe recipe, KeenRecipeOutput output,
                           boolean byproduct, int cell) {
        int x = outputX + (cell % COLUMNS) * SLOT;
        int y = TOP + (cell / COLUMNS) * SLOT;
        IRecipeSlotBuilder slot = builder.addSlot(RecipeIngredientRole.OUTPUT, x, y).setStandardSlotBackground();
        if (output.isItem()) {
            slot.addItemStacks(List.of(new ItemStack(output.item(), output.count())));
        } else {
            slot.setFluidRenderer(FLUID_AMOUNT, false, FLUID_SIZE, FLUID_SIZE)
                    .addFluidStack(output.fluid(), FLUID_AMOUNT);
        }
        slot.addRichTooltipCallback((slotView, tooltip) -> {
            if (byproduct) {
                tooltip.add(Component.translatable("jei.keenlib.byproduct"));
            } else if (output.isFluid()) {
                tooltip.add(Component.translatable("jei.keenlib.fluid_output"));
            } else {
                tooltip.add(Component.translatable("jei.keenlib.output"));
            }
            tooltip.add(Component.translatable("jei.keenlib.chance", percent(output.chance())));
            addProtectionTooltip(tooltip, output, recipe.protection());
        });
    }

    private static void addProtectionTooltip(ITooltipBuilder tooltip, KeenRecipeOutput output,
                                             KeenOutputProtection fallback) {
        KeenOutputProtection protection = output.protection() != null ? output.protection() : fallback;
        if (protection == null) {
            return;
        }
        tooltip.add(Component.translatable("jei.keenlib.protection", protectionName(protection)));
    }

    // Ingredient#items() is the only cross-version item enumeration; deprecated in 26.4 but not removed.
    @SuppressWarnings("deprecation")
    private static List<ItemStack> ingredientStacks(KeenItemInput input) {
        return input.ingredient().items()
                .map(holder -> new ItemStack(holder.value(), input.count()))
                .toList();
    }

    private List<Component> infoLines(KeenConversionRecipe recipe) {
        List<Component> lines = new ArrayList<>(4);
        lines.add(Component.translatable("jei.keenlib.success_chance", percent(recipe.chance())));
        switch (kind) {
            case ANVIL_SMASHING -> {
                lines.add(Component.translatable("jei.keenlib.radius", formatNumber(recipe.radius())));
                lines.add(Component.translatable("jei.keenlib.min_fall_distance",
                        formatNumber(recipe.minFallDistance())));
            }
            case LIGHTNING -> {
                lines.add(Component.translatable("jei.keenlib.radius", formatNumber(recipe.radius())));
                lines.add(Component.translatable("jei.keenlib.protection", protectionName(recipe.protection())));
            }
            case FLUID_CRAFTING -> {
                lines.add(durationLine(recipe.duration()));
                lines.add(Component.translatable(recipe.sourceOnly()
                        ? "jei.keenlib.source_only" : "jei.keenlib.any_fluid_state"));
                if (!hasFluidOutput(recipe) && recipe.consumeFluid() > 0.0) {
                    lines.add(Component.translatable("jei.keenlib.consume_fluid", percent(recipe.consumeFluid())));
                }
            }
            case FIRE_TRANSMUTATION -> {
                lines.add(Component.translatable("jei.keenlib.requires_fire"));
                lines.add(durationLine(recipe.duration()));
                lines.add(Component.translatable("jei.keenlib.protection", protectionName(recipe.protection())));
            }
            case EXPLOSION_TRANSMUTATION -> {
                lines.add(Component.translatable("jei.keenlib.requires_explosion"));
                lines.add(powerLine(recipe));
                lines.add(Component.translatable("jei.keenlib.protection", protectionName(recipe.protection())));
            }
        }
        return lines;
    }

    private static Component durationLine(int ticks) {
        return ticks <= 0
                ? Component.translatable("jei.keenlib.duration.instant")
                : Component.translatable("jei.keenlib.duration", ticks);
    }

    private static Component powerLine(KeenConversionRecipe recipe) {
        double max = recipe.maxPower();
        if (Double.isInfinite(max) || max >= Double.MAX_VALUE / 2) {
            return Component.translatable("jei.keenlib.power_min", formatNumber(recipe.minPower()));
        }
        return Component.translatable("jei.keenlib.power_range",
                formatNumber(recipe.minPower()), formatNumber(max));
    }

    private static Component protectionName(KeenOutputProtection protection) {
        return switch (protection.mode()) {
            case NONE -> Component.translatable("jei.keenlib.protection.none");
            case TIMED -> Component.translatable("jei.keenlib.protection.timed", protection.ticks());
            case INFINITE -> Component.translatable("jei.keenlib.protection.infinite");
            case UNTIL_PICKED_UP -> Component.translatable("jei.keenlib.protection.until_picked_up");
        };
    }

    private static boolean hasFluidOutput(KeenConversionRecipe recipe) {
        return recipe.outputs().stream().anyMatch(KeenRecipeOutput::isFluid)
                || recipe.byproducts().stream().anyMatch(KeenRecipeOutput::isFluid);
    }

    private static int successColor(double chance) {
        return chance >= 1.0 ? SUCCESS_COLOR : PARTIAL_COLOR;
    }

    private static String percent(double value) {
        double percentage = value * 100.0;
        if (Math.abs(percentage - Math.rint(percentage)) < 1.0E-6) {
            return Math.round(percentage) + "%";
        }
        return String.format(Locale.ROOT, "%.1f%%", percentage);
    }

    private static String formatNumber(double value) {
        if (Math.abs(value - Math.rint(value)) < 1.0E-6) {
            return Long.toString(Math.round(value));
        }
        String text = String.format(Locale.ROOT, "%.2f", value);
        int end = text.length();
        while (end > 0 && text.charAt(end - 1) == '0') {
            end--;
        }
        if (end > 0 && text.charAt(end - 1) == '.') {
            end--;
        }
        return text.substring(0, end);
    }

    private static int rows(int cells) {
        return (cells + COLUMNS - 1) / COLUMNS;
    }

    private static Item iconItem(KeenRecipeKind kind) {
        return switch (kind) {
            case ANVIL_SMASHING -> Items.ANVIL;
            case LIGHTNING -> Items.TRIDENT;
            case FLUID_CRAFTING -> Items.WATER_BUCKET;
            case FIRE_TRANSMUTATION -> Items.FLINT_AND_STEEL;
            case EXPLOSION_TRANSMUTATION -> Items.TNT;
        };
    }

    @SuppressWarnings("unchecked")
    private static IRecipeType<RecipeHolder<KeenConversionRecipe>> createRecipeType(KeenRecipeKind kind) {
        Class<RecipeHolder<KeenConversionRecipe>> holderClass =
                (Class<RecipeHolder<KeenConversionRecipe>>) (Class<?>) RecipeHolder.class;
        return IRecipeType.create(Identifier.fromNamespaceAndPath(Constants.MOD_ID, kind.id()), holderClass);
    }
}
