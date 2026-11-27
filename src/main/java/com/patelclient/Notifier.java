package com.patelclient;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.List;
import java.util.regex.*;

public class Notifier {
    static final String AMT = "\\$\\s?(?<amount>[\\d,]+(?:\\.\\d+)?)\\s?(?<suffix>[KMBTkmbt]?)";
    static final String NAME = "(?<name>[.\\w]{3,17})";
    static final String PREFIX = "^\\s*(?:\\[[^\\]]*\\]\\s*)*";   // allows [Rank] tags before the name

    // Anchored to the start of the line, so a player typing "x paid you $100M" in normal chat
    // (shown as "Name: x paid you ...") does not trigger a fake popup.
    static final List<Pattern> PATTERNS = List.of(
        Pattern.compile(PREFIX + NAME + " (?:has )?(?:paid|sent) you " + AMT),
        Pattern.compile(PREFIX + "You (?:have )?received " + AMT + " from " + NAME),
        Pattern.compile(PREFIX + NAME + " (?:has )?(?:given|gave) you " + AMT)
    );

    static class Popup { String from, amount; boolean big; long start = System.currentTimeMillis(); }
    static Popup current;
    static int seq = -1;
    static SoundInstance dragon;
    static String lastLine = ""; static long lastTime;

    static final SoundEvent[] FIREWORKS = {
        SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST,
        SoundEvents.ENTITY_FIREWORK_ROCKET_LARGE_BLAST, SoundEvents.ENTITY_FIREWORK_ROCKET_TWINKLE
    };

    static double mult(String s) {
        return switch (s.toUpperCase()) {
            case "K" -> 1e3; case "M" -> 1e6; case "B" -> 1e9; case "T" -> 1e12; default -> 1;
        };
    }

    public static void onMessage(String raw) {
        long now = System.currentTimeMillis();
        if (raw.equals(lastLine) && now - lastTime < 500) return;   // same line via GAME + CHAT
        lastLine = raw; lastTime = now;

        if (HudConfig.chatDebug && (raw.contains("$") || raw.toLowerCase().contains("paid"))) {
            MinecraftClient.getInstance().inGameHud.getChatHud()
                .addMessage(Text.literal("[TFL Client debug] " + raw));
        }
        if (!HudConfig.payAlerts) return;

        Matcher m = null;
        if (!HudConfig.customPattern.isBlank()) {
            try {
                Matcher c = Pattern.compile(HudConfig.customPattern).matcher(raw);
                if (c.find()) m = c;
            } catch (Exception ignored) {}
        }
        if (m == null) {
            for (Pattern p : PATTERNS) {
                Matcher t = p.matcher(raw);
                if (t.find()) { m = t; break; }
            }
        }
        if (m == null) return;

        String name = m.group("name"), amt = m.group("amount"), suf = m.group("suffix");
        double v;
        try { v = Double.parseDouble(amt.replace(",", "")) * mult(suf); }
        catch (NumberFormatException e) { return; }
        if (v < HudConfig.alertMin) return;
        trigger(name, amt + suf.toUpperCase(), v);
    }

    public static void trigger(String from, String amount, double value) {
        Popup p = new Popup(); p.from = from; p.amount = amount; p.big = value >= HudConfig.bigMin;
        current = p;
        if (!HudConfig.sounds) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (p.big) {
            seq = 0;
            dragon = PositionedSoundInstance.master(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 1f, 1f);
            mc.getSoundManager().play(dragon);
        } else {
            mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 1f));
        }
    }

    /** Fireworks for 80 ticks (4s), then the dragon roar is cut off. */
    public static void tick() {
        if (seq < 0) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (seq % 6 == 0) {
            SoundEvent e = FIREWORKS[(seq / 6) % FIREWORKS.length];
            mc.getSoundManager().play(PositionedSoundInstance.master(e, 0.9f + (float) Math.random() * 0.3f, 1f));
        }
        seq++;
        if (seq >= 80) {
            if (dragon != null) mc.getSoundManager().stop(dragon);
            dragon = null; seq = -1;
        }
    }

    public static void render(DrawContext ctx, TextRenderer tr) {
        Popup p = current;
        if (p == null) return;
        long age = System.currentTimeMillis() - p.start;
        if (age > 4000) { current = null; return; }

        float slide = age < 300 ? 1 - (float) Math.pow(1 - age / 300f, 3)
                    : age > 3700 ? 1 - (age - 3700) / 300f : 1f;
        String big = "+$" + p.amount;
        int w = Math.max(160, (int) (tr.getWidth(big) * 1.6f) + 24), h = 50;
        int sw = ctx.getScaledWindowWidth();
        int x = HudConfig.popupRight
            ? (int) (sw - w - 6 + (w + 10) * (1 - slide))     // slides in from the right
            : (int) (6 - (w + 10) * (1 - slide));             // slides in from the left
        int y = 6;

        if (p.big) Gfx.round(ctx, x - 1, y - 1, w + 2, h + 2, 6, 0xFFFFD34D);   // gold border for the special alert
        Gfx.round(ctx, x, y, w, h, 5, 0xCC000000);                              // black, slightly transparent
        ctx.drawText(tr, p.big ? "HUGE PAYMENT" : "PAYMENT RECEIVED", x + 10, y + 7,
            p.big ? 0xFFFFD34D : 0xFFAAAAAA, false);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x + 10, y + 19);
        ctx.getMatrices().scale(1.6f, 1.6f);
        ctx.drawText(tr, big, 0, 0, 0xFF00FF55, true);                          // solid green
        ctx.getMatrices().popMatrix();
        ctx.drawText(tr, "from " + p.from, x + 10, y + 38, 0xFFCCCCCC, false);
    }
}
