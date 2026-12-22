package com.ourcreation.numismaticvillagertrades.client.jei;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import com.ourcreation.numismaticvillagertrades.CreateNumismaticVillagerTrades;
import com.ourcreation.numismaticvillagertrades.NumismaticVillagerTrades.ProfessionTrades;
import com.ourcreation.numismaticvillagertrades.client.viewer.TradeViewerPresentation;
import com.ourcreation.numismaticvillagertrades.client.jei.VillagerTradeListWidget.TradeRow;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;

public final class NumismaticVillagerTradeCategory implements IRecipeCategory<ProfessionTrades> {
    private static final int WIDTH = 180;
    private static final int HEIGHT = 154;

    private final IDrawable icon;
    private final IDrawable arrow;
    private final IDrawable slot;

    public NumismaticVillagerTradeCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemStack(TradeViewerPresentation.iconStack());
        this.arrow = guiHelper.getRecipeArrow();
        this.slot = guiHelper.getSlotDrawable();
    }

    @Override
    public RecipeType<ProfessionTrades> getRecipeType() {
        return NumismaticVillagerTradesJeiPlugin.VILLAGER_TRADES;
    }

    @Override
    public Component getTitle() {
        return Component.translatable(TradeViewerPresentation.TITLE_KEY);
    }

    @Override
    public int getWidth() {
        return WIDTH;
    }

    @Override
    public int getHeight() {
        return HEIGHT;
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public ResourceLocation getRegistryName(ProfessionTrades recipe) {
        return ResourceLocation.fromNamespaceAndPath(CreateNumismaticVillagerTrades.MODID,
                "villager_trades/" + recipe.professionId().getNamespace() + "/" + recipe.professionId().getPath());
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ProfessionTrades recipe, IFocusGroup focuses) {
        builder.addInputSlot(25, 122).setBackground(slot, -1, -1)
                .addRichTooltipCallback((view, tooltip) -> tooltip.add(Component.translatable(
                        "gui." + CreateNumismaticVillagerTrades.MODID + ".trades.job_site")))
                .addItemStacks(TradeViewerPresentation.jobSites(recipe.professionId()));

        // Register every trade with JEI, including rows that start outside the viewport.
        // The slotted widget owns drawing and hit-testing, so hidden rows stay searchable.
        for (int row = 0; row < recipe.trades().size(); row++) {
            var trade = recipe.trades().get(row);
            builder.addInputSlot().setSlotName(slotName(row, "cost_a"))
                    .setBackground(slot, -1, -1).addItemStack(trade.costA());
            if (!trade.costB().isEmpty()) {
                builder.addInputSlot().setSlotName(slotName(row, "cost_b"))
                        .setBackground(slot, -1, -1).addItemStack(trade.costB());
            }
            builder.addOutputSlot().setSlotName(slotName(row, "result"))
                    .setBackground(slot, -1, -1).addItemStack(trade.result());
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, ProfessionTrades recipe, IFocusGroup focuses) {
        // JEI's findSlotByName scans the whole slot list. Index it once for long professions.
        var slots = new HashMap<String, IRecipeSlotDrawable>();
        for (var slot : builder.getRecipeSlots().getSlots()) {
            slot.getSlotName().ifPresent(name -> slots.put(name, slot));
        }
        List<TradeRow> rows = new ArrayList<>(recipe.trades().size());
        for (int row = 0; row < recipe.trades().size(); row++) {
            rows.add(new TradeRow(
                    Objects.requireNonNull(slots.get(slotName(row, "cost_a"))),
                    Optional.ofNullable(slots.get(slotName(row, "cost_b"))),
                    Objects.requireNonNull(slots.get(slotName(row, "result")))));
        }
        var tradeList = new VillagerTradeListWidget(rows, arrow, focusedRow(recipe, focuses));
        builder.addSlottedWidget(tradeList, rows.stream().flatMap(row -> row.slots().stream()).toList());
        builder.addGuiEventListener(tradeList);

        var villager = TradeViewerPresentation.createPortrait(recipe.professionId());
        if (villager != null) {
            builder.addWidget(new VillagerPortrait(villager));
        }
    }

    @Override
    public void draw(ProfessionTrades recipe, IRecipeSlotsView recipeSlotsView,
            GuiGraphics guiGraphics, double mouseX, double mouseY) {
        var font = Minecraft.getInstance().font;
        String profession = font.plainSubstrByWidth(
                TradeViewerPresentation.professionName(recipe.professionId()).getString(), WIDTH - 8);
        guiGraphics.drawString(font, profession, (WIDTH - font.width(profession)) / 2, 4, 0xFF404040, false);
        guiGraphics.fill(67, 20, 68, 140, 0x40555555);
    }

    private static String slotName(int row, String ingredient) {
        return "trade_" + row + "_" + ingredient;
    }

    private static int focusedRow(ProfessionTrades recipe, IFocusGroup focuses) {
        var itemFocuses = focuses.getFocuses(VanillaTypes.ITEM_STACK).toList();
        if (itemFocuses.isEmpty()) return -1;
        for (int row = 0; row < recipe.trades().size(); row++) {
            var trade = recipe.trades().get(row);
            if (itemFocuses.stream().anyMatch(focus -> {
                ItemStack item = focus.getTypedValue().getIngredient();
                return switch (focus.getRole()) {
                    case INPUT -> ItemStack.isSameItemSameComponents(item, trade.costA())
                            || ItemStack.isSameItemSameComponents(item, trade.costB());
                    case OUTPUT -> ItemStack.isSameItemSameComponents(item, trade.result());
                    default -> false;
                };
            })) {
                return row;
            }
        }
        return -1;
    }

    private record VillagerPortrait(Villager villager) implements IRecipeWidget {
        @Override
        public ScreenPosition getPosition() {
            return new ScreenPosition(0, 0);
        }

        @Override
        public void drawWidget(GuiGraphics guiGraphics, double mouseX, double mouseY) {
            TradeViewerPresentation.drawPortrait(guiGraphics, villager, mouseX, mouseY);
        }
    }
}
