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
 * JEI category shared by the five KeenLib in-world conversion recipe types. Regular kinds use
 * JEI's vanilla recipe arrow; lightning recipes instead show a looping gray-to-yellow charging
 * bolt. Fluid inputs and outputs use JEI's fluid renderer to preview the actual fluid.
 */
public final class KeenRecipeCategory implements IRecipeCategory<RecipeHolder<KeenConversionRecipe>> {

    private static final int COLUMNS = 3;
    private static final int SLOT = 18;
    private static final int MARGIN_X = 8;
    private static final int GAP = 6;
    private static final int CONTENT_TOP = 4;
    private static final int TOP = CONTENT_TOP + 1;
    private static final int ARROW_WIDTH = 22;
    private static final int ARROW_HEIGHT = 16;
    private static final int FLUID_SIZE = 16;
    // Vertically centered on the first slot row (16 px ingredient area).
    private static final int ARROW_Y = TOP + (FLUID_SIZE - ARROW_HEIGHT) / 2;
    private static final int BOLT_WIDTH = 17;
    private static final long BOLT_CYCLE_MS = 1200L;
    private static final int INFO_GAP = 6;
    private static final int LINE_HEIGHT = 10;
    private static final int BOTTOM_PADDING = 5;
    private static final int INFO_COLOR = 0xFF404040;
    private static final int SUCCESS_COLOR = 0xFF2E7D32;
    private static final int PARTIAL_COLOR = 0xFFB26A00;
    private static final long FLUID_AMOUNT = 1000L;
    private static final String INFO_SEPARATOR = "  ";
    private static final Identifier BOLT_YELLOW_TEXTURE = Identifier.fromNamespaceAndPath(
            Constants.MOD_ID, "textures/gui/jei/bolt_yellow.png");
    private static final Identifier BOLT_GRAY_TEXTURE = Identifier.fromNamespaceAndPath(
            Constants.MOD_ID, "textures/gui/jei/bolt_gray.png");

    private final KeenRecipeKind kind;
    private final IRecipeType<RecipeHolder<KeenConversionRecipe>> recipeType;
    private final IDrawable icon;
    private final IDrawable arrow;
    private final IDrawable boltGray;
    private final IDrawable boltYellow;
    private int width;
    private int height;
    private int contentHeight;
    private int contentLeft;
    private int inCols;
    private int outCols;
    private int arrowX;
    private int outputLeft;

    KeenRecipeCategory(KeenRecipeKind kind, IGuiHelper guiHelper) {
        this.kind = kind;
        this.recipeType = createRecipeType(kind);
        this.icon = guiHelper.createDrawableItemLike(iconItem(kind));
        if (kind == KeenRecipeKind.LIGHTNING) {
            this.arrow = null;
            this.boltGray = boltDrawable(guiHelper, BOLT_GRAY_TEXTURE);
            this.boltYellow = boltDrawable(guiHelper, BOLT_YELLOW_TEXTURE);
        } else {
            this.arrow = guiHelper.getRecipeArrow();
            this.boltGray = null;
            this.boltYellow = null;
        }
        applyLayout(1, 1, 1, 0);
    }

    private static IDrawable boltDrawable(IGuiHelper guiHelper, Identifier texture) {
        // DrawableBuilder assumes a 256x256 sheet unless told otherwise; the bolt textures are 17x16.
        return guiHelper.drawableBuilder(texture, 0, 0, BOLT_WIDTH, ARROW_HEIGHT)
                .setTextureSize(BOLT_WIDTH, ARROW_HEIGHT)
                .build();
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
            int x = contentLeft + 1 + (inputCell % inCols) * SLOT;
            int y = TOP + (inputCell / inCols) * SLOT;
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

        if (kind == KeenRecipeKind.LIGHTNING) {
            drawChargingBolt(guiGraphics);
        } else {
            arrow.draw(guiGraphics, arrowX, ARROW_Y);
        }

        List<Component> lines = infoLines(recipe);
        int x = (width - infoRowWidth(font, lines)) / 2;
        int y = CONTENT_TOP + contentHeight + INFO_GAP;
        for (int i = 0; i < lines.size(); i++) {
            int color = i == 0 ? successColor(recipe.chance()) : INFO_COLOR;
            // No drop shadow: on the light JEI panel a dark shadow reads as a ghosted second copy.
            guiGraphics.text(font, lines.get(i), x, y, color, false);
            x += font.width(lines.get(i)) + font.width(INFO_SEPARATOR);
        }
    }

    // Gray bolt always visible; the yellow bolt is revealed from the top down on a loop.
    private void drawChargingBolt(GuiGraphicsExtractor guiGraphics) {
        boltGray.draw(guiGraphics, arrowX, ARROW_Y);
        long elapsed = System.currentTimeMillis() % BOLT_CYCLE_MS;
        int fill = (int) Math.round(elapsed / (double) BOLT_CYCLE_MS * ARROW_HEIGHT);
        if (fill <= 0) {
            return;
        }
        guiGraphics.enableScissor(arrowX, ARROW_Y, arrowX + BOLT_WIDTH, ARROW_Y + fill);
        boltYellow.draw(guiGraphics, arrowX, ARROW_Y);
        guiGraphics.disableScissor();
    }

    /**
     * Sizes the category from the recipes actually registered: column counts and width follow
     * the widest recipe, and the info row is laid out horizontally under the slots.
     */
    void updateLayout(Collection<RecipeHolder<KeenConversionRecipe>> holders) {
        int maxIn = 1;
        int maxOut = 1;
        List<KeenConversionRecipe> recipes = new ArrayList<>(holders.size());
        for (RecipeHolder<KeenConversionRecipe> holder : holders) {
            KeenConversionRecipe recipe = holder.value();
            recipes.add(recipe);
            maxIn = Math.max(maxIn, inputCells(recipe));
            maxOut = Math.max(maxOut, recipe.outputs().size() + recipe.byproducts().size());
        }
        int in = Math.min(COLUMNS, maxIn);
        int out = Math.min(COLUMNS, maxOut);
        int contentWidth = in * SLOT + GAP + arrowZone() + GAP + out * SLOT;
        int innerWidth = Math.max(contentWidth, maxInfoRowWidth(recipes));
        int rows = 1;
        this.inCols = in;
        this.outCols = out;
        for (KeenConversionRecipe recipe : recipes) {
            rows = Math.max(rows, recipeRows(recipe));
        }
        applyLayout(in, out, rows, innerWidth);
    }

    private void applyLayout(int in, int out, int rows, int innerWidth) {
        int contentWidth = in * SLOT + GAP + arrowZone() + GAP + out * SLOT;
        int inner = Math.max(contentWidth, innerWidth);
        this.inCols = in;
        this.outCols = out;
        this.width = MARGIN_X * 2 + inner;
        this.contentLeft = MARGIN_X + (inner - contentWidth) / 2;
        this.arrowX = contentLeft + in * SLOT + GAP;
        this.outputLeft = arrowX + arrowZone() + GAP;
        this.contentHeight = rows * SLOT;
        this.height = CONTENT_TOP + contentHeight + INFO_GAP + LINE_HEIGHT + BOTTOM_PADDING;
    }

    private int arrowZone() {
        return kind == KeenRecipeKind.LIGHTNING ? BOLT_WIDTH : ARROW_WIDTH;
    }

    private int inputCells(KeenConversionRecipe recipe) {
        return recipe.inputs().size() + (kind == KeenRecipeKind.FLUID_CRAFTING ? 1 : 0);
    }

    private int recipeRows(KeenConversionRecipe recipe) {
        int inRows = rows(inputCells(recipe), inCols);
        int outRows = rows(recipe.outputs().size() + recipe.byproducts().size(), outCols);
        return Math.max(1, Math.max(inRows, outRows));
    }

    private int maxInfoRowWidth(List<KeenConversionRecipe> recipes) {
        Font font = Minecraft.getInstance().font;
        if (font == null) {
            return 0;
        }
        int max = 0;
        for (KeenConversionRecipe recipe : recipes) {
            max = Math.max(max, infoRowWidth(font, infoLines(recipe)));
        }
        return max;
    }

    private static int infoRowWidth(Font font, List<Component> lines) {
        int total = 0;
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                total += font.width(INFO_SEPARATOR);
            }
            total += font.width(lines.get(i));
        }
        return total;
    }

    private void addFluidInput(IRecipeLayoutBuilder builder, KeenConversionRecipe recipe, int cell) {
        KeenFluidIngredient ingredient = recipe.fluid();
        int x = contentLeft + 1 + (cell % inCols) * SLOT;
        int y = TOP + (cell / inCols) * SLOT;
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
        int x = outputLeft + 1 + (cell % outCols) * SLOT;
        int y = TOP + (cell / outCols) * SLOT;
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

    private static int rows(int cells, int cols) {
        return (cells + cols - 1) / cols;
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