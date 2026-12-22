package com.ourcreation.numismaticvillagertrades.client.viewer;

import java.util.ArrayList;
import java.util.List;

import com.ourcreation.numismaticvillagertrades.CreateNumismaticVillagerTrades;

import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * EMI handles the wheel at the screen level before recipe widgets see it.
 * Only intercept input over visible trade rows, or during a scrollbar drag.
 */
@EventBusSubscriber(modid = CreateNumismaticVillagerTrades.MODID, value = Dist.CLIENT)
final class TradeListInput {
    private static final List<TradeList> visible = new ArrayList<>();
    private static Screen screen;
    private static int mouseX, mouseY;
    private static TradeList drag;

    @SubscribeEvent
    static void beginFrame(ScreenEvent.Render.Pre event) {
        visible.clear();
        if (event.getScreen() != screen) drag = null;
        screen = event.getScreen();
        mouseX = event.getMouseX();
        mouseY = event.getMouseY();
    }

    @SubscribeEvent
    static void close(ScreenEvent.Closing event) {
        if (screen == event.getScreen()) {
            visible.clear();
            screen = null;
            drag = null;
        }
    }

    static void track(TradeList list, int localX, int localY) {
        // Both viewers pass mouse coordinates relative to this recipe's translated origin.
        list.x = mouseX - localX;
        list.y = mouseY - localY;
        visible.add(list);
    }

    private static TradeList at(Screen target, double x, double y, int left) {
        if (screen != target) return null;
        for (int i = visible.size() - 1; i >= 0; i--) {
            var list = visible.get(i);
            if (x >= list.x + left && x < list.x + TradeList.BAR + TradeScrollbar.WIDTH
                    && y >= list.y + TradeList.TOP && y < list.y + TradeList.TOP + list.height()) return list;
        }
        return null;
    }

    @SubscribeEvent
    static void scroll(ScreenEvent.MouseScrolled.Pre event) {
        if (event.getScrollDeltaY() == 0) return;
        var list = at(event.getScreen(), event.getMouseX(), event.getMouseY(), TradeList.LEFT);
        if (list != null) {
            list.wheel(event.getScrollDeltaY());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void press(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() != 0) return;
        drag = at(event.getScreen(), event.getMouseX(), event.getMouseY(), TradeList.BAR);
        if (drag != null) {
            drag.grab(event.getMouseY());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void move(ScreenEvent.MouseDragged.Pre event) {
        if (event.getMouseButton() == 0 && drag != null && screen == event.getScreen() && visible.contains(drag)) {
            drag.drag(event.getMouseY());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void release(ScreenEvent.MouseButtonReleased.Pre event) {
        if (event.getButton() == 0 && drag != null) {
            if (screen == event.getScreen() && visible.contains(drag)) event.setCanceled(true);
            drag = null;
        }
    }
}
