package com.patelclient;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.ItemStack;

import java.nio.file.*;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Supplier;

/**
 * Patel Client overlays. Everything here is information-only / cosmetic (no gameplay advantage):
 * no x-ray, fullbright, reach/hitbox display, auto-clicking, etc.
 */
public class HudConfig {
    public interface Painter { void paint(DrawContext c, TextRenderer tr, Module m); }

    public static class Module {
        public final String id, name;
        public boolean enabled;
        public int x, y, w = 60, h = 18;
        public final Supplier<String> text;   // simple text overlays
        public final Painter painter;         // custom overlays (armor, keystrokes, effects)
        Module(String id, String name, boolean enabled, int x, int y, Supplier<String> text, Painter painter) {
            this.id = id; this.name = name; this.enabled = enabled; this.x = x; this.y = y;
            this.text = text; this.painter = painter;
        }
    }

    public static final int H = 18;
    public static final List<Module> MODULES = new ArrayList<>();

    public static boolean payAlerts = true;
    public static boolean chatDebug = false;
    public static double alertMin = 10_000_000;   // normal payment alert from here
    public static double bigMin = 100_000_000;    // special payment alert from here
    public static String customPattern = "";      // optional regex with groups: name, amount, suffix

    public static final double[] ALERT_STEPS = {10_000, 1_000_000, 5_000_000, 10_000_000, 20_000_000, 50_000_000};
    public static final double[] BIG_STEPS = {50_000_000, 100_000_000, 250_000_000, 500_000_000, 1_000_000_000};

    static double speed, lx, lz; static boolean hasLast;
    static final ArrayDeque<Long> clicks = new ArrayDeque<>();
    static boolean wasDown;

    static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("patelclient.json");
    static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    static void text(String id, String name, boolean on, int x, int y, Supplier<String> s) {
        MODULES.add(new Module(id, name, on, x, y, s, null));
    }
    static void custom(String id, String name, boolean on, int x, int y, Painter p) {
        MODULES.add(new Module(id, name, on, x, y, null, p));
    }

    public static void init() {
        MinecraftClient mc = MinecraftClient.getInstance();

        text("fps", "FPS", true, 6, 56, () -> "FPS: " + mc.getCurrentFps());
        text("ping", "Ping", true, 70, 56, () -> {
            if (mc.getNetworkHandler() == null || mc.player == null) return "Ping: -";
            var e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            return "Ping: " + (e == null ? "-" : e.getLatency() + "ms");
        });
        text("cps", "CPS", false, 6, 80, () -> "CPS: " + cps());
        text("speed", "Speed", false, 6, 104, () -> String.format("Speed: %.1f b/s", speed));
        text("coords", "Coordinates", false, 6, 128, () -> mc.player == null ? "XYZ: -" :
            String.format("XYZ: %d %d %d", mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()));
        text("facing", "Direction", false, 6, 152, () -> mc.player == null ? "-" :
            "Facing: " + mc.player.getHorizontalFacing().asString());
        text("clock", "Clock", false, 6, 176, () -> LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        text("memory", "Memory", false, 6, 200, () -> {
            Runtime r = Runtime.getRuntime();
            long used = (r.totalMemory() - r.freeMemory()) / 1048576, max = r.maxMemory() / 1048576;
            return "Mem: " + used + "/" + max + " MB";
        });
        text("day", "World Day", false, 6, 224, () ->
            mc.world == null ? "Day: -" : "Day: " + (mc.world.getTimeOfDay() / 24000L));

        custom("armor", "Armor Status", false, 300, 56, (c, tr, m) -> {
            MinecraftClient cl = MinecraftClient.getInstance();
            m.w = 56; m.h = 4 * 18 + 4;
            Gfx.round(c, m.x, m.y, m.w, m.h, 3, 0x99000000);
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 0; i < 4; i++) {
                int yy = m.y + 2 + i * 18;
                if (cl.player == null) continue;
                ItemStack s = cl.player.getEquippedStack(slots[i]);
                if (s.isEmpty()) continue;
                c.drawItem(s, m.x + 3, yy);
                if (s.isDamageable())
                    c.drawText(tr, String.valueOf(s.getMaxDamage() - s.getDamage()), m.x + 22, yy + 5, 0xFFFFFFFF, true);
            }
        });

        custom("keys", "Keystrokes", false, 300, 150, (c, tr, m) -> {
            MinecraftClient cl = MinecraftClient.getInstance();
            m.w = 64; m.h = 66;
            key(c, tr, m.x + 22, m.y, 20, 20, "W", cl.options.forwardKey.isPressed());
            key(c, tr, m.x, m.y + 22, 20, 20, "A", cl.options.leftKey.isPressed());
            key(c, tr, m.x + 22, m.y + 22, 20, 20, "S", cl.options.backKey.isPressed());
            key(c, tr, m.x + 44, m.y + 22, 20, 20, "D", cl.options.rightKey.isPressed());
            key(c, tr, m.x, m.y + 44, 31, 20, "L " + cps(), cl.options.attackKey.isPressed());
            key(c, tr, m.x + 33, m.y + 44, 31, 20, "R", cl.options.useKey.isPressed());
        });

        custom("effects", "Potion Effects", false, 300, 230, (c, tr, m) -> {
            MinecraftClient cl = MinecraftClient.getInstance();
            List<String> lines = new ArrayList<>();
            if (cl.player != null) {
                for (StatusEffectInstance e : cl.player.getStatusEffects()) {
                    String n = e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1);
                    int sec = e.getDuration() / 20;
                    lines.add(n + (e.isInfinite() ? "" : String.format("  %d:%02d", sec / 60, sec % 60)));
                }
            }
            if (lines.isEmpty()) lines.add("Effects");
            int w = 60;
            for (String l : lines) w = Math.max(w, tr.getWidth(l) + 12);
            m.w = w; m.h = 6 + lines.size() * 11;
            Gfx.round(c, m.x, m.y, m.w, m.h, 3, 0x99000000);
            for (int i = 0; i < lines.size(); i++)
                c.drawText(tr, lines.get(i), m.x + 6, m.y + 4 + i * 11, 0xFFFFFFFF, true);
        });

        load();
    }

    static void key(DrawContext c, TextRenderer tr, int x, int y, int w, int h, String label, boolean down) {
        Gfx.round(c, x, y, w, h, 3, down ? 0xCCFFFFFF : 0x99000000);
        c.drawText(tr, label, x + (w - tr.getWidth(label)) / 2, y + (h - 8) / 2, down ? 0xFF000000 : 0xFFFFFFFF, false);
    }

    static int cps() {
        long now = System.currentTimeMillis();
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) clicks.pollFirst();
        return clicks.size();
    }

    static void pollClicks(MinecraftClient mc) {
        boolean down = mc.options.attackKey.isPressed();
        if (down && !wasDown) clicks.addLast(System.currentTimeMillis());
        wasDown = down;
    }

    static void tickStats(MinecraftClient mc) {
        if (mc.player == null) { hasLast = false; return; }
        double x = mc.player.getX(), z = mc.player.getZ();
        if (hasLast) speed = Math.hypot(x - lx, z - lz) * 20;
        lx = x; lz = z; hasLast = true;
    }

    public static void renderModules(DrawContext ctx, TextRenderer tr) {
        for (Module m : MODULES) {
            if (!m.enabled) continue;
            if (m.painter != null) { m.painter.paint(ctx, tr, m); continue; }
            String s = m.text.get();
            m.w = tr.getWidth(s) + 12; m.h = H;
            Gfx.round(ctx, m.x, m.y, m.w, m.h, 3, 0x99000000);
            ctx.drawText(tr, s, m.x + 6, m.y + 5, 0xFFFFFFFF, true);
        }
    }

    public static double cycle(double cur, double[] steps) {
        int best = 0;
        for (int i = 0; i < steps.length; i++) if (Math.abs(steps[i] - cur) < Math.abs(steps[best] - cur)) best = i;
        return steps[(best + 1) % steps.length];
    }

    public static String fmt(double v) {
        String[] suf = {"", "K", "M", "B"}; double d = v; int i = 0;
        while (d >= 1000 && i < 3) { d /= 1000; i++; }
        return (d == Math.floor(d) ? String.valueOf((long) d) : String.format("%.1f", d)) + suf[i];
    }

    public static void save() {
        try {
            JsonObject root = new JsonObject();
            for (Module m : MODULES) {
                JsonObject o = new JsonObject();
                o.addProperty("enabled", m.enabled); o.addProperty("x", m.x); o.addProperty("y", m.y);
                root.add(m.id, o);
            }
            root.addProperty("payAlerts", payAlerts);
            root.addProperty("chatDebug", chatDebug);
            root.addProperty("alertMin", alertMin);
            root.addProperty("bigMin", bigMin);
            root.addProperty("customPattern", customPattern);
            Files.writeString(FILE, GSON.toJson(root));
        } catch (Exception ignored) {}
    }

    static void load() {
        try {
            if (!Files.exists(FILE)) return;
            JsonObject root = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for (Module m : MODULES) {
                if (!root.has(m.id)) continue;
                JsonObject o = root.getAsJsonObject(m.id);
                m.enabled = o.get("enabled").getAsBoolean();
                m.x = o.get("x").getAsInt(); m.y = o.get("y").getAsInt();
            }
            if (root.has("payAlerts")) payAlerts = root.get("payAlerts").getAsBoolean();
            if (root.has("chatDebug")) chatDebug = root.get("chatDebug").getAsBoolean();
            if (root.has("alertMin")) alertMin = root.get("alertMin").getAsDouble();
            if (root.has("bigMin")) bigMin = root.get("bigMin").getAsDouble();
            if (root.has("customPattern")) customPattern = root.get("customPattern").getAsString();
        } catch (Exception ignored) {}
    }
}
