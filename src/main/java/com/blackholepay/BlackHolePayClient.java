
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
import com.mojang.brigadier.arguments.StringArgumentType;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class BlackHolePayClient implements ClientModInitializer {
    public static final String MOD_ID = "blackholepay";

    /** Matches Donut SMP payment messages. */
    private static final Pattern PAID_YOU = Pattern.compile(
            "(?i)(\\S+)\\s+paid\\s+you\\s+\\$\\s?([0-9][0-9,]*(?:\\.[0-9]+)?)\\s?([kmbt])?"
    );

    private static boolean debug = false;

    @Override
    public void onInitializeClient() {
        Config.load();

        // Black hole animation.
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

        // Detect server payment messages.
        ClientReceiveMessageEvents.GAME.register(
                (message, overlay) -> onMessage(message.getString())
        );

        // /blackhole commands.
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("blackhole")
                        // /blackhole: run the animation at the configured minimum.
                        .executes(ctx -> runAnimation(Config.amount))
                        // /blackhole <amount>: run the animation at a one-time amount.
                        .then(ClientCommandManager.argument("amount", StringArgumentType.word())
                                .executes(ctx -> runAnimationArgument(
                                        StringArgumentType.getString(ctx, "amount"), false, null, ctx.getSource()))
                                .then(ClientCommandManager.argument("player", StringArgumentType.word())
                                        .executes(ctx -> runAnimationArgument(
                                                StringArgumentType.getString(ctx, "amount"), false,
                                                StringArgumentType.getString(ctx, "player"), ctx.getSource()))))
                        // /blackhole test: show the corner notification at its configured minimum.
                        .then(ClientCommandManager.literal("test")
                                .executes(ctx -> runNotification(Config.notificationAmount))
                                // /blackhole test <amount>: show a one-time notification amount.
                                .then(ClientCommandManager.argument("amount", StringArgumentType.word())
                                        .executes(ctx -> runAnimationArgument(
                                                StringArgumentType.getString(ctx, "amount"), true, null, ctx.getSource()))
                                        .then(ClientCommandManager.argument("player", StringArgumentType.word())
                                                .executes(ctx -> runAnimationArgument(
                                                        StringArgumentType.getString(ctx, "amount"), true,
                                                        StringArgumentType.getString(ctx, "player"), ctx.getSource())))))
                        .then(ClientCommandManager.literal("debug")
                                .executes(ctx -> {
                                    debug = !debug;
                                    ctx.getSource().sendFeedback(Text.literal(
                                            "[BlackHolePay] debug " + (debug ? "ON" : "OFF")
                                    ));
                                    return 1;
                                }))
                        .then(ClientCommandManager.literal("settings")
                                .executes(ctx -> {
                                    MinecraftClient mc = MinecraftClient.getInstance();
                                    mc.execute(() -> mc.setScreen(new ConfigScreen()));
                                    ctx.getSource().sendFeedback(Text.literal("[BlackHolePay] Opening settings..."));
                                    return 1;
                                }))
                )
        );
    }

    private static int runAnimation(double amount) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            String runnerName = mc.player.getName().getString();
            BlackHoleAnimation.start(Config.formatAmount(amount), runnerName, Config.animationTierFor(amount));
        }
        return 1;
    }

    private static int runNotification(double amount) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) {
            String runnerName = mc.player.getName().getString();
            PaymentNotificationHud.add(runnerName, Config.formatAmount(amount), false);
        }
        return 1;
    }

    private static int runAnimationArgument(String input, boolean notification, String targetPlayer,
                                             net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource source) {
        try {
            double amount = Config.parseAmount(input);
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.player == null) return 0;
            String playerName = targetPlayer == null ? mc.player.getName().getString() : targetPlayer;
            if (notification) {
                PaymentNotificationHud.add(playerName, Config.formatAmount(amount), false);
            } else {
                BlackHoleAnimation.start(Config.formatAmount(amount), playerName, Config.animationTierFor(amount));
            }
            return 1;
        } catch (NumberFormatException e) {
            source.sendFeedback(Text.literal(
                    "[BlackHolePay] Invalid amount. Try 1000, 1k, 1m, 1b, or 1t."
            ));
            return 0;
        }
    }

    private static void onMessage(String raw) {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (debug && raw.toLowerCase().contains("paid") && mc.player != null) {
            mc.player.sendMessage(
                    Text.literal("[BlackHolePay debug] saw: " + raw),
                    false
            );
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
                default -> {
                }
            }
        }

        boolean hit = Config.exact
                ? Math.abs(value - Config.amount) < 0.005
                : value >= Config.amount - 0.005;

        boolean showNotification =
                value >= Config.notificationAmount - 0.005;

        // Capture the parsed amount for use inside the client-thread callback.
        final double paymentValue = value;
        String playerName = m.group(1);

        String label = "$" + m.group(2)
                + (suffix == null ? "" : suffix.toUpperCase());

        mc.execute(() -> {

            // Show payment notification.
            if (showNotification) {
                PaymentNotificationHud.add(playerName, label);
            }

            // Play black hole animation.
            if (hit) {
                BlackHoleAnimation.start(label, playerName, Config.animationTierFor(paymentValue));
            }
        });
    }
}
