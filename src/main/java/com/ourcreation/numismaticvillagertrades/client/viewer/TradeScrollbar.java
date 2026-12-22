package com.ourcreation.numismaticvillagertrades.client.viewer;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** MerchantScreen's recessed track and native 6 x 27 handle, including resource pack overrides. */
public final class TradeScrollbar {
    public static final int WIDTH = 6;
    private static final class Sprites {
        private static final ResourceLocation PANEL = ResourceLocation.withDefaultNamespace("textures/gui/container/villager.png");
        private static final ResourceLocation HANDLE = ResourceLocation.withDefaultNamespace("container/villager/scroller");
        private static final ResourceLocation DISABLED = ResourceLocation.withDefaultNamespace("container/villager/scroller_disabled");
    }

    private final TradeListScrollState scroll;
    private final int height;
    private final int handleHeight;
    private double grabOffset;

    public TradeScrollbar(TradeListScrollState scroll, int height) {
        this.scroll = scroll;
        this.height = height;
        this.handleHeight = Math.min(27, height - 4);
    }

    private int top() {
        return (int) Math.round((height - handleHeight) * scroll.fraction());
    }

    public void draw(GuiGraphics graphics, int x, int y) {
        // Trim the middle of the vanilla 140-pixel track, preserving both beveled ends.
        graphics.blit(Sprites.PANEL, x - 1, y - 1, 93f, 17f, WIDTH + 2, height + 1, 512, 256);
        graphics.blit(Sprites.PANEL, x - 1, y + height, 93f, 158f, WIDTH + 2, 1, 512, 256);
        graphics.blitSprite(scroll.hasOverflow() ? Sprites.HANDLE : Sprites.DISABLED, x, y + top(), 0, WIDTH, handleHeight);
    }

    public void grab(double y) {
        int top = top();
        grabOffset = y >= top && y < top + handleHeight ? y - top : handleHeight / 2.0;
        drag(y);
    }

    public void drag(double y) {
        scroll.scrollToFraction((y - grabOffset) / (height - handleHeight));
    }
}
