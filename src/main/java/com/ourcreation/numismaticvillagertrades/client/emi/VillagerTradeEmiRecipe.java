package com.ourcreation.numismaticvillagertrades.client.emi;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import com.ourcreation.numismaticvillagertrades.NumismaticVillagerTrades.ProfessionTrades;
import com.ourcreation.numismaticvillagertrades.client.viewer.TradeList;
import com.ourcreation.numismaticvillagertrades.client.viewer.TradeViewerPresentation;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class VillagerTradeEmiRecipe implements EmiRecipe {
    private static final Map<Screen, ItemStack> LOOKUPS = new WeakHashMap<>();
    private final EmiRecipeCategory category;
    private final ProfessionTrades profession;
    private final ResourceLocation id;
    private final List<EmiIngredient> inputs;
    private final List<EmiStack> outputs;
    private final List<EmiIngredient> catalysts;
    private final List<EmiStack> primary;
    private final List<EmiStack> secondary;
    private final boolean secondCost;

    public VillagerTradeEmiRecipe(EmiRecipeCategory category, ProfessionTrades profession, List<ItemStack> sites) {
        this.category = category;
        this.profession = profession;
        this.id = profession.id();
        primary = profession.trades().stream().map(t -> EmiStack.of(t.costA())).toList();
        secondary = profession.trades().stream().map(t -> EmiStack.of(t.costB())).toList();
        List<EmiIngredient> costs = new ArrayList<>();
        for (int i = 0; i < primary.size(); i++) {
            costs.add(primary.get(i));
            if (!secondary.get(i).isEmpty()) costs.add(secondary.get(i));
        }
        inputs = List.copyOf(costs);
        secondCost = costs.size() > primary.size();
        outputs = profession.trades().stream().map(trade -> EmiStack.of(trade.result())).toList();
        catalysts = sites.stream()
                .<EmiIngredient>map(EmiStack::of).toList();
    }

    @Override public EmiRecipeCategory getCategory() { return category; }
    @Override public ResourceLocation getId() { return id; }
    @Override public List<EmiIngredient> getInputs() { return inputs; }
    @Override public List<EmiStack> getOutputs() { return outputs; }
    @Override public List<EmiIngredient> getCatalysts() { return catalysts; }
    @Override public int getDisplayWidth() { return TradeViewerPresentation.WIDTH; }
    @Override public int getDisplayHeight() { return TradeViewerPresentation.HEIGHT; }

    // These are alternative merchant offers, not one multi-output crafting recipe.
    @Override public boolean supportsRecipeTree() { return false; }
    @Override public boolean hideCraftable() { return true; }

    public static void rememberLookup(Map<?, ?> recipes, EmiIngredient ingredient) {
        var screen = Minecraft.getInstance().screen;
        if (screen == null || ingredient.isEmpty() || ingredient.getEmiStacks().size() != 1) return;
        if (recipes.keySet().stream().noneMatch(key -> key instanceof EmiRecipeCategory category
                && category.getId().equals(NumismaticVillagerTradesEmiPlugin.CATEGORY_ID))) return;
        var stack = ingredient.getEmiStacks().getFirst().getItemStack();
        if (!stack.isEmpty()) LOOKUPS.put(screen, stack.copy());
    }

    private int focusedRow() {
        ItemStack stack = LOOKUPS.get(Minecraft.getInstance().screen);
        if (stack == null) return -1;
        return TradeList.findRow(profession, t -> ItemStack.isSameItemSameComponents(stack, t.result())
                || ItemStack.isSameItemSameComponents(stack, t.costA())
                || ItemStack.isSameItemSameComponents(stack, t.costB()));
    }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        var list = new TradeList(profession, widgets.getHeight(), this::focusedRow);
        widgets.addDrawable(0, 0, getDisplayWidth(), widgets.getHeight(), (graphics, mouseX, mouseY, delta) ->
                list.draw(graphics, mouseX, mouseY));
        if (!catalysts.isEmpty()) {
            widgets.addSlot(EmiIngredient.of(catalysts.stream().flatMap(c -> c.getEmiStacks().stream()).toList()), 24, list.jobSiteY());
            widgets.addTooltipText(List.of(Component.translatable(TradeViewerPresentation.JOB_SITE_KEY)), 24, list.jobSiteY(), 18, 18);
        }
        for (int row = 0; row < list.slotCount(); row++) {
            int slot = row;
            int y = list.slotY(row);
            widgets.add(new TradeSlot(74, y, () -> primary.get(list.firstRow() + slot)));
            if (secondCost) widgets.add(new TradeSlot(94, y, () -> secondary.get(list.firstRow() + slot)));
            widgets.addTexture(EmiTexture.EMPTY_ARROW, 119, y + 1);
            widgets.add(new TradeSlot(150, y, () -> outputs.get(list.firstRow() + slot))).recipeContext(this);
        }
    }

    /** EMI queries this same slot for rendering, hovering, keyboard actions and clicks. */
    private static final class TradeSlot extends SlotWidget {
        private final Supplier<EmiStack> current;

        TradeSlot(int x, int y, Supplier<EmiStack> current) {
            super(current.get(), x, y);
            this.current = current;
        }

        @Override public EmiIngredient getStack() { return current.get(); }
        @Override public Bounds getBounds() { return getStack().isEmpty() ? Bounds.EMPTY : super.getBounds(); }
    }
}
