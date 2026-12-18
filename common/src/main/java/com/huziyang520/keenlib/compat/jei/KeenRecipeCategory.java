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
 * JEI category shared by the five KeenLib in-world conversion recipe types.
 */
public final class KeenRecipeCategory implements IRecipeCategory<RecipeHolder<KeenConversionRecipe>> {

    private static final int WIDTH = 176;
    private static final int MIN_HEIGHT = 64;
    private static final int COLUMNS = 3;
    private static final int SLOT = 18;
    private static final int TOP = 6;
    private static final int INPUT_X = 6;
    private static final int ARROW_X = 68;
    private static final int OUTPUT_X = 104;
    private static final int INFO_GAP = 4;
    private static final int LINE_HEIGHT = 10;
    private static final int BOTTOM_PADDING = 4;
    private static final int INFO_COLOR = 0xFF404040;
    private static final long FLUID_AMOUNT = 1000L;

    private final KeenRecipeKind kind;
    private final IGuiHelper guiHelper;
    private final IRecipeType<RecipeHolder<KeenConversionRecipe>> recipeType;
    private final IDrawable icon;
    private int height = computeHeight(1);

    KeenRecipeCategory(KeenRecipeKind kind, IGuiHelper guiHelper) {
        this.kind = kind;
        this.guiHelper = guiHelper;
        this.recipeType = createRecipeType(kind);
        this.icon = guiHelper.createDrawableItemLike(iconItem(kind));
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
        return WIDTH;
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
                    .addRichTooltipCallback((slotView, tooltip) ->
                            tooltip.add(Component.translatable("jei.keenlib.input_count", input.count())));
        }

        int outputCell = 0;
        for (KeenRecipeOutput output : recipe.outputs()) {
            addOutput(builder, recipe, output, false, outputCell++);
        }
        if (!recipe.byproducts().isEmpty()) {
            // Byproducts start on a fresh row so the two groups stay visually separate.
            outputCell = rows(recipe.outputs().size()) * COLUMNS;
            for (KeenRecipeOutput output : recipe.byproducts()) {
                addOutput(builder, recipe, output, true, outputCell++);
            }
        }
    }

    @Override
    public void draw(RecipeHolder<KeenConversionRecipe> holder, IRecipeSlotsView recipeSlotsView,
                     GuiGraphicsExtractor guiGraphics, double mouseX, double mouseY) {
        KeenConversionRecipe recipe = holder.value();
        IDrawable arrow = guiHelper.getRecipeArrow();
        int arrowY = TOP + Math.max(0, (contentRows(recipe) * SLOT - arrow.getHeight()) / 2);
        arrow.draw(guiGraphics, ARROW_X, arrowY);

        Font font = Minecraft.getInstance().font;
        List<Component> lines = infoLines(recipe);
        int infoTop = height - BOTTOM_PADDING - lines.size() * LINE_HEIGHT;
        for (int i = 0; i < lines.size(); i++) {
            guiGraphics.text(font, lines.get(i), INPUT_X, infoTop + i * LINE_HEIGHT, INFO_COLOR);
        }
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, RecipeHolder<KeenConversionRecipe> holder,
                           IRecipeSlotsView recipeSlotsView, double mouseX, double mouseY) {
        KeenConversionRecipe recipe = holder.value();
        tooltip.add(Component.translatable("jei.keenlib.recipe_id", holder.id().identifier().toString()));
        if (recipe.chance() < 1.0) {
            tooltip.add(Component.translatable(recipe.consumeOnFailure()
                    ? "jei.keenlib.consume_on_failure" : "jei.keenlib.keep_on_failure"));
        }
        if (kind == KeenRecipeKind.FLUID_CRAFTING && recipe.consumeFluid() > 0.0 && !hasFluidOutput(recipe)) {
            tooltip.add(Component.translatable("jei.keenlib.consume_fluid", percent(recipe.consumeFluid())));
        }
    }

    /**
     * Recomputes the category height from the recipes currently registered, keeping at least {@link #MIN_HEIGHT}.
     */
    void updateHeight(Collection<RecipeHolder<KeenConversionRecipe>> holders) {
        int maxRows = 1;
        for (RecipeHolder<KeenConversionRecipe> holder : holders) {
            maxRows = Math.max(maxRows, contentRows(holder.value()));
        }
        this.height = computeHeight(maxRows);
    }

    private int computeHeight(int contentRows) {
        return Math.max(MIN_HEIGHT,
                TOP + contentRows * SLOT + INFO_GAP + infoLineCount(kind) * LINE_HEIGHT + BOTTOM_PADDING);
    }

    private int contentRows(KeenConversionRecipe recipe) {
        int inputCells = recipe.inputs().size() + (kind == KeenRecipeKind.FLUID_CRAFTING ? 1 : 0);
        int outputRows = rows(recipe.outputs().size()) + rows(recipe.byproducts().size());
        return Math.max(1, Math.max(rows(inputCells), outputRows));
    }

    private void addFluidInput(IRecipeLayoutBuilder builder, KeenConversionRecipe recipe, int cell) {
        KeenFluidIngredient ingredient = recipe.fluid();
        int x = INPUT_X + (cell % COLUMNS) * SLOT;
        int y = TOP + (cell / COLUMNS) * SLOT;
        IRecipeSlotBuilder slot = builder.addSlot(RecipeIngredientRole.INPUT, x, y)
                .setStandardSlotBackground()
                .setFluidRenderer(FLUID_AMOUNT, false, SLOT, SLOT);
        for (Fluid fluid : ingredient.matchingFluids()) {
            slot.add(fluid, FLUID_AMOUNT);
        }
        slot.addRichTooltipCallback((slotView, tooltip) -> {
            tooltip.add(Component.translatable("jei.keenlib.fluid_input"));
            tooltip.add(Component.translatable(recipe.sourceOnly()
                    ? "jei.keenlib.source_only" : "jei.keenlib.any_fluid_state"));
        });
    }

    private void addOutput(IRecipeLayoutBuilder builder, KeenConversionRecipe recipe, KeenRecipeOutput output,
                           boolean byproduct, int cell) {
        int x = OUTPUT_X + (cell % COLUMNS) * SLOT;
        int y = TOP + (cell / COLUMNS) * SLOT;
        IRecipeSlotBuilder slot = builder.addSlot(RecipeIngredientRole.OUTPUT, x, y).setOutputSlotBackground();
        if (output.isItem()) {
            slot.addItemStacks(List.of(new ItemStack(output.item(), output.count())));
        } else {
            slot.setFluidRenderer(FLUID_AMOUNT, false, SLOT, SLOT)
                    .add(output.fluid(), FLUID_AMOUNT);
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
        if (protection == null || (protection.isNone() && output.protection() == null)) {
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
            }
            case FIRE_TRANSMUTATION -> {
                lines.add(Component.translatable("jei.keenlib.requires_fire"));
                lines.add(durationLine(recipe.duration()));
                lines.add(Component.translatable("jei.keenlib.protection", protectionName(recipe.protection())));
            }
            case EXPLOSION_TRANSMUTATION -> {
                lines.add(Component.translatable("jei.keenlib.requires_explosion"));
                lines.add(powerLine(recipe));
            }
        }
        return lines;
    }

    private static int infoLineCount(KeenRecipeKind kind) {
        return switch (kind) {
            case FIRE_TRANSMUTATION -> 4;
            default -> 3;
        };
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
