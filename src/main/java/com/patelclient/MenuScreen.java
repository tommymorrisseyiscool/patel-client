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
    record Tab(String name, List<Item> items) {}

    final List<Tab> tabs = new ArrayList<>();
    int tab = 0;
    HudConfig.Module drag; int offX, offY;
    int px, py;

    static final int PW = 348, GAP = 6, ROW = 26, IH = 22, HEAD = 60, FOOT = 26;
    static final int CW = (PW - 24 - GAP) / 2;

    public MenuScreen() {
        super(Text.literal("TFL Client"));

        // ---- HUD tab: one toggle per overlay; turning one on drops it on the right side ----
        List<Item> hud = new ArrayList<>();
        for (HudConfig.Module m : HudConfig.MODULES) {
            hud.add(new Item(m.name, () -> m.enabled, null, () -> {
                m.enabled = !m.enabled;
                if (m.enabled) HudConfig.placeRight(m, this.width, this.height);
            }));
        }
        tabs.add(new Tab("HUD", hud));

        // ---- Alerts tab ----
        List<Item> al = new ArrayList<>();
        al.add(new Item("Payment alerts", () -> HudConfig.payAlerts, null, () -> HudConfig.payAlerts = !HudConfig.payAlerts));
        al.add(new Item("Alert sounds", () -> HudConfig.sounds, null, () -> HudConfig.sounds = !HudConfig.sounds));
        al.add(new Item("Alert from", null, () -> "$" + HudConfig.fmt(HudConfig.alertMin),
            () -> HudConfig.alertMin = HudConfig.cycle(HudConfig.alertMin, HudConfig.ALERT_STEPS)));
        al.add(new Item("Special from", null, () -> "$" + HudConfig.fmt(HudConfig.bigMin),
            () -> HudConfig.bigMin = HudConfig.cycle(HudConfig.bigMin, HudConfig.BIG_STEPS)));
        al.add(new Item("Popup side", null, () -> HudConfig.popupRight ? "Right" : "Left",
            () -> HudConfig.popupRight = !HudConfig.popupRight));
        al.add(new Item("Chat debug", () -> HudConfig.chatDebug, null, () -> HudConfig.chatDebug = !HudConfig.chatDebug));
        al.add(new Item("Test normal", null, null, () -> Notifier.trigger("TestUser", "10M", HudConfig.alertMin)));
        al.add(new Item("Test special", null, null, () -> Notifier.trigger("TestUser", "100M", HudConfig.bigMin)));
        tabs.add(new Tab("Alerts", al));

        // ---- Style tab ----
        List<Item> st = new ArrayList<>();
        st.add(new Item("Accent color", null, () -> HudConfig.ACCENT_NAMES[HudConfig.accent],
            () -> HudConfig.accent = (HudConfig.accent + 1) % HudConfig.ACCENTS.length));
        st.add(new Item("Overlay opacity", null, () -> HudConfig.OPACITIES[HudConfig.opacity] + "%",
            () -> HudConfig.opacity = (HudConfig.opacity + 1) % HudConfig.OPACITIES.length));
        st.add(new Item("Corner radius", null, () -> HudConfig.rad() + "px",
            () -> HudConfig.radius = (HudConfig.radius + 1) % HudConfig.RADII.length));
        st.add(new Item("Text shadow", () -> HudConfig.shadow, null, () -> HudConfig.shadow = !HudConfig.shadow));
        st.add(new Item("Reset layout", null, null, HudConfig::resetLayout));
        tabs.add(new Tab("Style", st));
    }

    int maxRows() {
        int r = 1;
        for (Tab t : tabs) r = Math.max(r, (t.items().size() + 1) / 2);
        return r;
    }
    int panelH() { return HEAD + maxRows() * ROW + FOOT; }
    int itemX(int i) { return px + 12 + (i % 2) * (CW + GAP); }
    int itemY(int i) { return py + HEAD + (i / 2) * ROW; }
    int tabW(int i) { return textRenderer.getWidth(tabs.get(i).name()) + 20; }
    int tabX(int i) { int x = px + 14; for (int k = 0; k < i; k++) x += tabW(k) + 4; return x; }
    int tabY() { return py + 32; }

    @Override public boolean shouldPause() { return false; }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);   // blurred, dimmed world behind the menu
        int ph = panelH();
        px = (width - PW) / 2; py = Math.max(6, (height - ph) / 2);
        int acc = HudConfig.accentColor();

        // panel
        Gfx.card(ctx, px, py, PW, ph, 7, 0xF2101015, 0xFF2A2A33);

        // title
        ctx.drawText(textRenderer, "TFL", px + 14, py + 11, acc, true);
        ctx.drawText(textRenderer, " Client", px + 14 + textRenderer.getWidth("TFL"), py + 11, 0xFFFFFFFF, true);
        Gfx.round(ctx, px + 14, py + 23, 22, 2, 1, acc);
        String ver = "v1.0";
        ctx.drawText(textRenderer, ver, px + PW - 14 - textRenderer.getWidth(ver), py + 11, 0xFF6B6B76, false);

        // tabs
        for (int i = 0; i < tabs.size(); i++) {
            int x = tabX(i), w = tabW(i), y = tabY();
            boolean sel = i == tab, hover = mx >= x && mx < x + w && my >= y && my < y + 18;
            Gfx.round(ctx, x, y, w, 18, 5, sel ? acc : hover ? 0xFF2A2A33 : 0xFF1C1C22);
            String n = tabs.get(i).name();
            ctx.drawText(textRenderer, n, x + 10, y + 5, sel ? 0xFF000000 : 0xFFCCCCCC, false);
        }

        // items of the selected tab
        List<Item> items = tabs.get(tab).items();
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            int x = itemX(i), y = itemY(i);
            boolean hover = mx >= x && mx < x + CW && my >= y && my < y + IH;
            Gfx.round(ctx, x, y, CW, IH, 5, hover ? 0xFF282830 : 0xFF1B1B21);
            ctx.drawText(textRenderer, it.label(), x + 8, y + 7, 0xFFFFFFFF, false);
            if (it.state() != null) {
                boolean on = it.state().getAsBoolean();
                int tx = x + CW - 32, ty = y + 5;
                Gfx.round(ctx, tx, ty, 24, 12, 6, on ? acc : 0xFF4A4A54);
                Gfx.round(ctx, on ? tx + 13 : tx + 2, ty + 2, 8, 8, 4, 0xFFFFFFFF);
            } else {
                String s = it.value() != null ? it.value().get() : "Click";
                ctx.drawText(textRenderer, s, x + CW - 8 - textRenderer.getWidth(s), y + 7, acc, false);
            }
        }

        // footer
        String foot = "Drag overlays to move   |   Left Alt to close";
        ctx.drawText(textRenderer, foot, px + (PW - textRenderer.getWidth(foot)) / 2, py + ph - 17, 0xFF6B6B76, false);

        // overlays are drawn LAST so they sit on top of the menu and can always be grabbed
        HudConfig.renderModules(ctx, textRenderer);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();

        // overlays first (they are on top)
        for (int k = HudConfig.MODULES.size() - 1; k >= 0; k--) {
            HudConfig.Module m = HudConfig.MODULES.get(k);
            if (m.enabled && mx >= m.x && mx < m.x + m.w && my >= m.y && my < m.y + m.h) {
                drag = m; offX = (int) mx - m.x; offY = (int) my - m.y;
                return true;
            }
        }
        // tabs
        for (int i = 0; i < tabs.size(); i++) {
            int x = tabX(i), w = tabW(i), y = tabY();
            if (mx >= x && mx < x + w && my >= y && my < y + 18) { tab = i; return true; }
        }
        // items
        List<Item> items = tabs.get(tab).items();
        for (int i = 0; i < items.size(); i++) {
            int x = itemX(i), y = itemY(i);
            if (mx >= x && mx < x + CW && my >= y && my < y + IH) {
                items.get(i).action().run();
                HudConfig.save();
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
