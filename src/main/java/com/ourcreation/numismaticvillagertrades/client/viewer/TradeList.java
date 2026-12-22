package com.ourcreation.numismaticvillagertrades.client.viewer;

import java.util.function.IntSupplier;
import java.util.function.Predicate;

import com.ourcreation.numismaticvillagertrades.NumismaticVillagerTrades.ProfessionTrades;
import com.ourcreation.numismaticvillagertrades.NumismaticVillagerTrades.TradeDisplay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.npc.Villager;

/** One instance per open recipe, with native viewer slots bound to the visible rows. */
public final class TradeList {
    static final int LEFT = 72, TOP = 20, BAR = TradeViewerPresentation.WIDTH - TradeScrollbar.WIDTH - 1;
    private final int rowHeight;
    private final ProfessionTrades profession;
    private final Villager portrait;
    private final String title;
    private final int capacity;
    private final TradeListScrollState scroll;
    private IntSupplier initialFocus;
    private int focused = -1;
    private Runnable refreshSlots;
    private Component range;
    private final TradeScrollbar scrollbar;
    int x, y;

    public TradeList(ProfessionTrades profession, int height, IntSupplier initialFocus) {
        this.profession = profession;
        this.initialFocus = initialFocus;
        this.portrait = TradeViewerPresentation.createPortrait(profession.professionId());
        title = Minecraft.getInstance().font.plainSubstrByWidth(
                TradeViewerPresentation.professionName(profession.professionId()).getString(), TradeViewerPresentation.WIDTH - 8);
        // EMI can shrink the recipe area. Leave the title and range outside the slot grid.
        int space = height - TOP - 13;
        capacity = Math.clamp(space / 19, 1, TradeViewerPresentation.VISIBLE_ROWS);
        rowHeight = Math.clamp(space / capacity, 18, 20);
        scroll = new TradeListScrollState(profession.trades().size(), capacity);
        scrollbar = new TradeScrollbar(scroll, height());
    }

    public static int findRow(ProfessionTrades profession, Predicate<TradeDisplay> matches) {
        for (int i = 0; i < profession.trades().size(); i++) {
            if (matches.test(profession.trades().get(i))) return i;
        }
        return -1;
    }

    public int firstRow() { return scroll.firstRow(); }
    public int slotCount() { return Math.min(capacity, profession.trades().size()); }
    public int slotY(int row) { return TOP + 1 + row * rowHeight; }
    public int jobSiteY() { return slotY(capacity - 1); }
    int height() { return capacity * rowHeight; }

    public void onRowsChanged(Runnable refresh) {
        refreshSlots = refresh;
        refresh.run();
    }

    private void changed(int before) {
        if (firstRow() == before) return;
        range = null;
        if (refreshSlots != null) refreshSlots.run();
    }

    void wheel(double amount) {
        int before = firstRow();
        scroll.scroll(amount);
        changed(before);
    }

    void grab(double mouseY) {
        int before = firstRow();
        scrollbar.grab(mouseY - y - TOP);
        changed(before);
    }

    void drag(double mouseY) {
        int before = firstRow();
        scrollbar.drag(mouseY - y - TOP);
        changed(before);
    }

    public void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        // Search context becomes available after the viewer has constructed its screen.
        if (initialFocus != null) {
            focused = initialFocus.getAsInt();
            initialFocus = null;
            int before = firstRow();
            scroll.reveal(focused);
            changed(before);
        }
        var font = Minecraft.getInstance().font;
        int width = TradeViewerPresentation.WIDTH;
        graphics.drawString(font, title, (width - font.width(title)) / 2, 4, 0xFF404040, false);
        graphics.fill(67, TOP, 68, TOP + height(), 0x40555555);
        for (int i = firstRow(); i < scroll.endRow(); i++) {
            int top = TOP + (i - firstRow()) * rowHeight;
            if (i == focused || i % 2 == 0) {
                graphics.fill(LEFT, top, BAR - 2, top + rowHeight, i == focused ? 0x30E0BA56 : 0x12404040);
            }
        }
        if (scroll.hasOverflow()) TradeListInput.track(this, mouseX, mouseY);
        scrollbar.draw(graphics, BAR, TOP);
        if (range == null) {
            range = Component.translatable("gui.numismatic_villager_trades.trades.range",
                    firstRow() + 1, scroll.endRow(), profession.trades().size());
        }
        graphics.drawString(font, range, (LEFT + BAR - font.width(range)) / 2, TOP + height() + 4, 0xFF606060, false);
        if (capacity > 1) {
            float scale = (height() - 20) / 100f;
            graphics.pose().pushPose();
            graphics.pose().translate(33 * (1 - scale), 18 * (1 - scale), 0);
            graphics.pose().scale(scale, scale, 1);
            TradeViewerPresentation.drawPortrait(graphics, portrait, mouseX, mouseY);
            graphics.pose().popPose();
        }
    }
}
