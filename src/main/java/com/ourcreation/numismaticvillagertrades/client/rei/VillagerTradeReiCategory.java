package com.ourcreation.numismaticvillagertrades.client.rei;

import java.util.ArrayList;
import java.util.List;

import com.ourcreation.numismaticvillagertrades.NumismaticVillagerTrades.ProfessionTrades;
import com.ourcreation.numismaticvillagertrades.client.viewer.TradeList;
import com.ourcreation.numismaticvillagertrades.client.viewer.TradeViewerPresentation;

import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.screen.DisplayScreen;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class VillagerTradeReiCategory implements DisplayCategory<VillagerTradeReiDisplay> {
    @Override public CategoryIdentifier<VillagerTradeReiDisplay> getCategoryIdentifier() { return NumismaticVillagerTradesReiPlugin.CATEGORY; }
    @Override public Component getTitle() { return Component.translatable(TradeViewerPresentation.TITLE_KEY); }
    @Override public Renderer getIcon() { return EntryStacks.of(TradeViewerPresentation.iconStack()); }
    @Override public int getDisplayWidth(VillagerTradeReiDisplay display) { return TradeViewerPresentation.WIDTH + 8; }
    @Override public int getDisplayHeight() { return TradeViewerPresentation.HEIGHT + 8; }

    @Override
    public List<Widget> setupDisplay(VillagerTradeReiDisplay display, Rectangle bounds) {
        var profession = display.profession();
        int x = bounds.x + 4;
        int y = bounds.y + 4;
        var list = new TradeList(profession, bounds.height - 8, () -> focusedRow(profession));
        List<Widget> widgets = new ArrayList<>();
        widgets.add(Widgets.createRecipeBase(bounds));
        widgets.add(Widgets.createDrawableWidget((graphics, mouseX, mouseY, delta) -> {
            graphics.pose().pushPose();
            graphics.pose().translate(x, y, 0);
            list.draw(graphics, mouseX - x, mouseY - y);
            graphics.pose().popPose();
        }));
        var sites = TradeViewerPresentation.jobSites(profession.professionId());
        if (!sites.isEmpty()) {
            widgets.add(Widgets.createSlot(new Point(x + 25, y + list.jobSiteY() + 1)).entries(sites.stream().map(EntryStacks::of).toList()));
            widgets.add(Widgets.createTooltip(new Rectangle(x + 24, y + list.jobSiteY(), 18, 18),
                    Component.translatable(TradeViewerPresentation.JOB_SITE_KEY)));
        }
        var rows = new ArrayList<Row>();
        boolean secondCost = profession.trades().stream().anyMatch(t -> !t.costB().isEmpty());
        for (int row = 0; row < list.slotCount(); row++) {
            int rowY = y + list.slotY(row) + 1;
            Slot primary = Widgets.createSlot(new Point(x + 75, rowY)).markInput();
            Slot secondary = secondCost ? Widgets.createSlot(new Point(x + 95, rowY)).markInput() : null;
            Slot result = Widgets.createSlot(new Point(x + 151, rowY)).markOutput();
            widgets.add(primary);
            if (secondary != null) widgets.add(secondary);
            widgets.add(Widgets.createArrow(new Point(x + 119, rowY)).disableAnimation());
            widgets.add(result);
            rows.add(new Row(primary, secondary, result));
        }
        list.onRowsChanged(() -> {
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.get(i);
                var trade = profession.trades().get(list.firstRow() + i);
                row.primary.clearEntries().entry(EntryStacks.of(trade.costA()));
                if (row.secondary != null) {
                    row.secondary.clearEntries().backgroundEnabled(!trade.costB().isEmpty());
                    if (!trade.costB().isEmpty()) row.secondary.entry(EntryStacks.of(trade.costB()));
                }
                row.result.clearEntries().entry(EntryStacks.of(trade.result()));
            }
        });
        return widgets;
    }

    private static int focusedRow(ProfessionTrades profession) {
        if (!(Minecraft.getInstance().screen instanceof DisplayScreen screen)) return -1;
        var inputs = screen.getIngredientsToNotice();
        var outputs = screen.getResultsToNotice();
        if (inputs.isEmpty() && outputs.isEmpty()) return -1;
        return TradeList.findRow(profession, trade -> matches(outputs, trade.result())
                || matches(inputs, trade.costA()) || matches(inputs, trade.costB()));
    }

    private static boolean matches(List<EntryStack<?>> searches, ItemStack item) {
        if (item.isEmpty()) return false;
        for (var search : searches) {
            if (search.getValue() instanceof ItemStack stack && ItemStack.isSameItemSameComponents(stack, item)) return true;
        }
        return false;
    }

    private record Row(Slot primary, Slot secondary, Slot result) {}
}
