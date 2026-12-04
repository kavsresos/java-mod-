package com.blackholepay;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BlackHolePayClient implements ClientModInitializer {
    public static final String MOD_ID = "blackholepay";

    /** Matches Donut SMP style lines like "Steve paid you $1" / "$2.5k" / "$1,000". */
    private static final Pattern PAID_YOU = Pattern.compile(
            "(?i)(\\S+)\\s+paid\\s+you\\s+\\$\\s?([0-9][0-9,]*(?:\\.[0-9]+)?)\\s?([kmbt])?");

    private static boolean debug = false;

    @Override
    public void onInitializeClient() {
        Config.load();

        // Draw the animation just before the chat layer so chat stays readable on top.
        HudElementRegistry.attachElementBefore(
        VanillaHudElements.CHAT,
        Identifier.of(MOD_ID, "black_hole"),
        (context, tickCounter) -> BlackHoleAnimation.render(context)
);

        // Payment notifications in the top-right corner.
        HudElementRegistry.attachElementBefore(
        VanillaHudElements.CHAT,
        Identifier.of(MOD_ID, "payment_notifications"),
        (context, tickCounter) -> PaymentNotificationHud.render(context)
);
        // Server messages (this is how plugins like Donut SMP's /pay send their text).
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> onMessage(message.getString()));

        // /blackhole        -> play the animation now (test it without being paid)
        // /blackhole debug  -> echo any received line containing "paid" so you can see the exact format
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("blackhole")
                        .executes(ctx -> {
                            BlackHoleAnimation.start("+$1", "TestPlayer);
                            return 1;
                        })
                        .then(ClientCommandManager.literal("debug")
                                .executes(ctx -> {
                                    debug = !debug;
                                    ctx.getSource().sendFeedback(Text.literal(
                                            "[BlackHolePay] debug " + (debug ? "ON" : "OFF")));
                                    return 1;
                                }))));
    }

    private static void onMessage(String raw) {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (debug && raw.toLowerCase().contains("paid") && mc.player != null) {
            mc.player.sendMessage(Text.literal("[BlackHolePay debug] saw: " + raw), false);
        }

        Matcher m = PAID_YOU.matcher(raw);
        if (!m.find()) {
            return;
        }

        double value;
        try {
            value = Double.parseDouble(m.group(2).replace(",", ""));
        } catch (NumberFormatException e) {
            return;
        }
        String suffix = m.group(3);
        if (suffix != null) {
            switch (Character.toLowerCase(suffix.charAt(0))) {
                case 'k' -> value *= 1_000d;
                case 'm' -> value *= 1_000_000d;
                case 'b' -> value *= 1_000_000_000d;
                case 't' -> value *= 1_000_000_000_000d;
                default -> { }
            }
        }

        boolean hit = Config.exact
                ? Math.abs(value - Config.amount) < 0.005
                : value >= Config.amount - 0.005;
        if (!hit) {
            return;
        }

        String playerName = m.group(1);
        mc.execute(() -> BlackHoleAnimation.start(label, playername));
    }
}
