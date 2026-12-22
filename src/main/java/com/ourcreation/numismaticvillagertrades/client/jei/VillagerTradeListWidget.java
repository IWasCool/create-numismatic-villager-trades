package com.ourcreation.numismaticvillagertrades.client.jei;

import java.util.List;
import java.util.Optional;

import com.ourcreation.numismaticvillagertrades.CreateNumismaticVillagerTrades;
import com.ourcreation.numismaticvillagertrades.client.viewer.TradeListScrollState;
import com.ourcreation.numismaticvillagertrades.client.viewer.TradeScrollbar;

import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.inputs.IJeiGuiEventListener;
import mezz.jei.api.gui.inputs.RecipeSlotUnderMouse;
import mezz.jei.api.gui.widgets.ISlottedRecipeWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;

final class VillagerTradeListWidget implements ISlottedRecipeWidget, IJeiGuiEventListener {
    static final int VISIBLE_ROWS = 6;
    private static final int ROW_HEIGHT = 20;
    private static final int WIDTH = 108;
    private static final int HEIGHT = ROW_HEIGHT * VISIBLE_ROWS;
    private static final int SCROLLBAR_X = WIDTH - TradeScrollbar.WIDTH - 1;
    private static final ScreenPosition POSITION = new ScreenPosition(72, 20);

    private final List<TradeRow> rows;
    private final IDrawable arrow;
    private final TradeListScrollState scroll;
    private final int focusedRow;
    private boolean dragging;
    private final TradeScrollbar scrollbar;
    private int positionedRow = -1;
    private Component range;

    VillagerTradeListWidget(List<TradeRow> rows, IDrawable arrow, int focusedRow) {
        this.rows = List.copyOf(rows);
        this.arrow = arrow;
        this.focusedRow = focusedRow;
        this.scroll = new TradeListScrollState(rows.size(), VISIBLE_ROWS);
        scrollbar = new TradeScrollbar(scroll, HEIGHT);
        scroll.reveal(focusedRow);
        positionSlots();
    }

    @Override
    public ScreenPosition getPosition() {
        return POSITION;
    }

    @Override
    public ScreenRectangle getArea() {
        return new ScreenRectangle(POSITION, WIDTH, HEIGHT);
    }

    @Override
    public ScreenRectangle getScreenRectangle() {
        return getArea();
    }

    @Override
    public void drawWidget(GuiGraphics guiGraphics, double mouseX, double mouseY) {
        for (int index = scroll.firstRow(); index < scroll.endRow(); index++) {
            int y = (index - scroll.firstRow()) * ROW_HEIGHT;
            if (index == focusedRow) {
                guiGraphics.fill(0, y, SCROLLBAR_X - 2, y + ROW_HEIGHT, 0x30E0BA56);
            } else if (index % 2 == 0) {
                guiGraphics.fill(0, y, SCROLLBAR_X - 2, y + ROW_HEIGHT, 0x12404040);
            }
            arrow.draw(guiGraphics, 47, y + 2);
            for (var slot : rows.get(index).slots()) {
                slot.draw(guiGraphics, slot.isMouseOver(mouseX, mouseY));
            }
        }

        scrollbar.draw(guiGraphics, SCROLLBAR_X, 0);

        var font = Minecraft.getInstance().font;
        guiGraphics.drawString(font, range, (SCROLLBAR_X - font.width(range)) / 2, HEIGHT + 5, 0xFF606060, false);
    }

    @Override
    public Optional<RecipeSlotUnderMouse> getSlotUnderMouse(double mouseX, double mouseY) {
        if (mouseX < 0 || mouseX >= SCROLLBAR_X - 2 || mouseY < 0 || mouseY >= HEIGHT) {
            return Optional.empty();
        }
        int index = scroll.firstRow() + (int) (mouseY / ROW_HEIGHT);
        if (index < scroll.endRow()) {
            for (var slot : rows.get(index).slots()) {
                if (slot.isMouseOver(mouseX, mouseY)) {
                    return Optional.of(new RecipeSlotUnderMouse(slot, POSITION));
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!scroll.hasOverflow() || scrollY == 0) {
            return false;
        }
        scroll.scroll(scrollY);
        positionSlots();
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return false;
        }
        dragging = false;
        if (!scroll.hasOverflow() || mouseX < SCROLLBAR_X || mouseX >= WIDTH) {
            return false;
        }
        dragging = true;
        scrollbar.grab(mouseY);
        positionSlots();
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button != 0 || !dragging) {
            return false;
        }
        scrollbar.drag(mouseY);
        positionSlots();
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button != 0 || !dragging) {
            return false;
        }
        dragging = false;
        return true;
    }

    private void positionSlots() {
        if (positionedRow == scroll.firstRow()) return;
        positionedRow = scroll.firstRow();
        range = Component.translatable("gui." + CreateNumismaticVillagerTrades.MODID + ".trades.range",
                positionedRow + 1, scroll.endRow(), rows.size());
        for (int index = scroll.firstRow(); index < scroll.endRow(); index++) {
            int y = (index - scroll.firstRow()) * ROW_HEIGHT + 2;
            TradeRow row = rows.get(index);
            row.costA().setPosition(3, y);
            row.costB().ifPresent(slot -> slot.setPosition(23, y));
            row.result().setPosition(79, y);
        }
    }

    record TradeRow(IRecipeSlotDrawable costA, Optional<IRecipeSlotDrawable> costB,
            IRecipeSlotDrawable result, List<IRecipeSlotDrawable> slots) {
        TradeRow(IRecipeSlotDrawable costA, Optional<IRecipeSlotDrawable> costB, IRecipeSlotDrawable result) {
            this(costA, costB, result, costB.isPresent()
                    ? List.of(costA, costB.get(), result) : List.of(costA, result));
        }
    }
}
