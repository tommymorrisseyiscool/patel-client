package com.patelclient;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class PatelClient implements ClientModInitializer {
    static KeyBinding OPEN_MENU;

    @Override
    public void onInitializeClient() {
        HudConfig.init();
        MinecraftClient mc = MinecraftClient.getInstance();

        KeyBinding.Category cat = KeyBinding.Category.create(Identifier.of("patelclient", "main"));
        OPEN_MENU = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.patelclient.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, cat));

        // "X paid you $Y" usually arrives as a system message; some servers send it as chat, so listen to both
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (!overlay) Notifier.onMessage(message.getString());
        });
        ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, ts) ->
            Notifier.onMessage(message.getString()));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            HudConfig.tickStats(client);
            Notifier.tick();
            while (OPEN_MENU.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new MenuScreen());
            }
        });

        HudElementRegistry.attachElementAfter(
            VanillaHudElements.MISC_OVERLAYS,
            Identifier.of("patelclient", "overlay"),
            (ctx, tickCounter) -> {
                if (mc.options.hudHidden) return;
                HudConfig.pollClicks(mc);
                if (!(mc.currentScreen instanceof MenuScreen)) {
                    HudConfig.renderModules(ctx, mc.textRenderer);
                }
                Notifier.render(ctx, mc.textRenderer);
            });
    }
}
