package com.patelclient;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

public class MenuScreen extends Screen {
    /** state != null -> toggle switch; value != null -> shows a value; neither -> "Click" button */
    record Item(String label, BooleanSupplier state, Supplier<String> value, Runnable action) {}

    final List<Item> items = new ArrayList<>();
    HudConfig.Module drag; int offX, offY;
    int px, py;
    static final int COLS = 2, CW = 150, GAP = 6, ROW = 24;
    static final int PW = COLS * CW + (COLS - 1) * GAP + 16;
    static final int GREEN = 0xFF00DD55;

    public MenuScreen() {
        super(Text.literal("Patel Client"));
        for (HudConfig.Module m : HudConfig.MODULES)
            items.add(new Item(m.name, () -> m.enabled, null, () -> m.enabled = !m.enabled));
        items.add(new Item("Payment alerts", () -> HudConfig.payAlerts, null, () -> HudConfig.payAlerts = !HudConfig.payAlerts));
        items.add(new Item("Chat debug", () -> HudConfig.chatDebug, null, () -> HudConfig.chatDebug = !HudConfig.chatDebug));
        items.add(new Item("Alert from", null, () -> HudConfig.fmt(HudConfig.alertMin),
            () -> HudConfig.alertMin = HudConfig.cycle(HudConfig.alertMin, HudConfig.ALERT_STEPS)));
        items.add(new Item("Special from", null, () -> HudConfig.fmt(HudConfig.bigMin),
            () -> HudConfig.bigMin = HudConfig.cycle(HudConfig.bigMin, HudConfig.BIG_STEPS)));
        items.add(new Item("Test normal", null, null, () -> Notifier.trigger("TestUser", "10M", HudConfig.alertMin)));
        items.add(new Item("Test special", null, null, () -> Notifier.trigger("TestUser", "100M", HudConfig.bigMin)));
    }

    int rows() { return (items.size() + COLS - 1) / COLS; }
    int panelH() { return 34 + rows() * ROW + 6; }
    int ix(int i) { return px + 8 + (i % COLS) * (CW + GAP); }
    int iy(int i) { return py + 30 + (i / COLS) * ROW; }

    @Override public boolean shouldPause() { return false; }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        px = (width - PW) / 2; py = Math.max(4, (height - panelH()) / 2);

        HudConfig.renderModules(ctx, textRenderer);   // visible here so you can drag them

        Gfx.round(ctx, px, py, PW, panelH(), 6, 0xE6000000);
        ctx.drawText(textRenderer, "Patel Client", px + 12, py + 11, GREEN, true);
        String hint = "drag overlays to move";
        ctx.drawText(textRenderer, hint, px + PW - 12 - textRenderer.getWidth(hint), py + 11, 0xFF777777, false);

        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            int x = ix(i), y = iy(i);
            boolean hover = mx >= x && mx < x + CW && my >= y && my < y + ROW - 4;
            Gfx.round(ctx, x, y, CW, ROW - 4, 4, hover ? 0xFF2E2E2E : 0xFF1C1C1C);
            ctx.drawText(textRenderer, it.label(), x + 8, y + 6, 0xFFFFFFFF, false);
            if (it.state() != null) {
                boolean on = it.state().getAsBoolean();
                int tx = x + CW - 30, ty = y + 4;
                Gfx.round(ctx, tx, ty, 22, 11, 5, on ? GREEN : 0xFF555555);
                Gfx.round(ctx, on ? tx + 12 : tx + 1, ty + 1, 9, 9, 4, 0xFFFFFFFF);
            } else {
                String s = it.value() != null ? it.value().get() : "Click";
                ctx.drawText(textRenderer, s, x + CW - 8 - textRenderer.getWidth(s), y + 6, GREEN, false);
            }
        }
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        for (int i = 0; i < items.size(); i++) {
            int x = ix(i), y = iy(i);
            if (mx >= x && mx < x + CW && my >= y && my < y + ROW - 4) {
                items.get(i).action().run();
                HudConfig.save();
                return true;
            }
        }
        for (HudConfig.Module m : HudConfig.MODULES) {
            if (m.enabled && mx >= m.x && mx < m.x + m.w && my >= m.y && my < m.y + m.h) {
                drag = m; offX = (int) mx - m.x; offY = (int) my - m.y;
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (drag != null) {
            drag.x = Math.max(0, Math.min(width - drag.w, (int) click.x() - offX));
            drag.y = Math.max(0, Math.min(height - drag.h, (int) click.y() - offY));
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (drag != null) { drag = null; HudConfig.save(); return true; }
        return super.mouseReleased(click);
    }

    @Override public void removed() { HudConfig.save(); }
}
