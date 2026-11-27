package com.patelclient;

import net.minecraft.client.gui.DrawContext;

public class Gfx {
    /** Rounded rectangle made from filled strips. r = corner radius in pixels. */
    public static void round(DrawContext c, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        c.fill(x + r, y, x + w - r, y + h, color);
        for (int i = 0; i < r; i++) {
            double dx = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * r - dx * dx));
            c.fill(x + i, y + inset, x + i + 1, y + h - inset, color);
            c.fill(x + w - i - 1, y + inset, x + w - i, y + h - inset, color);
        }
    }

    /** Rounded rectangle with a 1px border. */
    public static void card(DrawContext c, int x, int y, int w, int h, int r, int fill, int border) {
        round(c, x - 1, y - 1, w + 2, h + 2, r + 1, border);
        round(c, x, y, w, h, r, fill);
    }
}
