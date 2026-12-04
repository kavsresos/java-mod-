
package com.blackholepay;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.PlayerListEntry;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

public final class PaymentNotificationHud {

    private static final Deque<Notification> NOTIFICATIONS = new ArrayDeque<>();

    private static final int WIDTH = 190;
    private static final int HEIGHT = 40;
    private static final int GAP = 7;
    private static final int MARGIN = 8;

    private PaymentNotificationHud() {}

    private static class Notification {
        final String playerName;
        final String amount;
        final long createdAt;

        Notification(String playerName, String amount) {
            this.playerName = playerName;
            this.amount = amount;
            this.createdAt = System.currentTimeMillis();
        }
    }

    public static void add(String playerName, String amount) {
        NOTIFICATIONS.addFirst(new Notification(playerName, amount));

        while (NOTIFICATIONS.size() > Config.maxNotifications) {
            NOTIFICATIONS.removeLast();
        }
    }

    public static void render(DrawContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.player == null || mc.textRenderer == null) {
            return;
        }

        long now = System.currentTimeMillis();
        long duration = Config.notificationDuration * 1000L;

        // Remove expired notifications.
        Iterator<Notification> iterator = NOTIFICATIONS.iterator();

        while (iterator.hasNext()) {
            Notification notification = iterator.next();

            if (now - notification.createdAt >= duration) {
                iterator.remove();
            }
        }

        int screenWidth = mc.getWindow().getScaledWidth();
        // Keep notifications comfortably inset from the top-right corner.
        int x = screenWidth - WIDTH - 18;
        int y = 18;

        for (Notification notification : NOTIFICATIONS) {

            // Player head, if the player is in the server player list.
            PlayerListEntry entry = null;

            if (mc.getNetworkHandler() != null) {
                for (PlayerListEntry playerEntry :
                        mc.getNetworkHandler().getPlayerList()) {

                    if (playerEntry.getProfile().name()
                            .equalsIgnoreCase(notification.playerName)) {
                        entry = playerEntry;
                        break;
                    }
                }
            }

            if (entry != null) {
                PlayerSkinDrawer.draw(
                        context,
                        entry.getSkinTextures(),
                        x + 10,
                        y + 5,
                        32
                );
            } else {
                // Placeholder if their skin isn't available.
                context.fill(
                        x + 10, y + 5,
                        x + 42, y + 37,
                        0xFF805C42
                );
            }

            // Player name.
            String name = notification.playerName;

            if (mc.textRenderer.getWidth(name) > 130) {
                name = mc.textRenderer.trimToWidth(name, 130);
            }

            context.drawText(
                    mc.textRenderer,
                    name,
                    x + 50,
                    y + 6,
                    0xFFFFFFFF,
                    true
            );

            // Payment amount.
            context.drawText(
                    mc.textRenderer,
                    notification.amount,
                    x + 50,
                    y + 22,
                    0xFF42E878,
                    true
            );

            y += HEIGHT + GAP;
        }
    }
}
