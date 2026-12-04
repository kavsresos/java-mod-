package com.blackholepay;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.entity.player.SkinTextures;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

public final class PaymentNotificationHud {
    private static final Deque<Notification> NOTIFICATIONS = new ArrayDeque<>();
    private static final int WIDTH = 190;
    private static final int HEIGHT = 46;
    private static final int GAP = 7;
    private static final int RIGHT_MARGIN = 7;
    private static final int TOP_MARGIN = 18;
    private static final long FADE_MS = 350L;

    private PaymentNotificationHud() {}

    private static class Notification {
        final String playerName;
        final String amount;
        final long createdAt;
        final boolean showHead;
        Notification(String playerName, String amount, boolean showHead) {
            this.playerName = playerName;
            this.amount = amount;
            this.showHead = showHead;
            this.createdAt = System.currentTimeMillis();
            if (showHead) PlayerSkinCache.request(playerName);
        }
    }

    public static void add(String playerName, String amount) {
        add(playerName, amount, true);
    }

    /** Adds a test notification without looking up or drawing a player head. */
    public static void add(String playerName, String amount, boolean showHead) {
        NOTIFICATIONS.addFirst(new Notification(playerName, amount, showHead));
        while (NOTIFICATIONS.size() > Config.maxNotifications) NOTIFICATIONS.removeLast();
    }

    public static void render(DrawContext context) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.textRenderer == null) return;

        long now = System.currentTimeMillis();
        long duration = Config.notificationDuration * 1000L;
        Iterator<Notification> iterator = NOTIFICATIONS.iterator();
        while (iterator.hasNext()) {
            if (now - iterator.next().createdAt >= duration) iterator.remove();
        }

        int x = mc.getWindow().getScaledWidth() - WIDTH - RIGHT_MARGIN;
        int y = TOP_MARGIN;
        for (Notification notification : NOTIFICATIONS) {
            long age = now - notification.createdAt;
            float fadeIn = Math.min(1f, age / (float) FADE_MS);
            float fadeOut = Math.min(1f, Math.max(0f, (duration - age) / (float) FADE_MS));
            int alpha = Math.round(255f * Math.min(fadeIn, fadeOut));
            int background = (alpha * 3 / 4 << 24) | 0x00101018;
            int border = (alpha << 24) | 0x007C83A5;
            context.fill(x, y, x + WIDTH, y + HEIGHT, background);
            context.fill(x, y, x + WIDTH, y + 1, border);
            context.fill(x, y + HEIGHT - 1, x + WIDTH, y + HEIGHT, border);
            context.fill(x, y, x + 1, y + HEIGHT, border);
            context.fill(x + WIDTH - 1, y, x + WIDTH, y + HEIGHT, border);

            int textX = x + 12;
            int textWidth = WIDTH - 24;
            if (notification.showHead) {
                SkinTextures skin = PlayerSkinCache.get(notification.playerName);
                if (skin != null) {
                    PlayerSkinDrawer.draw(context, skin, x + 8, y + 7, 32, alpha << 24 | 0x00FFFFFF);
                } else {
                    context.fill(x + 8, y + 7, x + 40, y + 39, (alpha << 24) | 0x00805C42);
                }
                textX = x + 48;
                textWidth = WIDTH - 56;
            }

            String name = mc.textRenderer.trimToWidth(notification.playerName, textWidth);
            context.drawText(mc.textRenderer, name, textX, y + 9,
                    (alpha << 24) | 0x00FFFFFF, true);
            context.drawText(mc.textRenderer, notification.amount, textX, y + 25,
                    (alpha << 24) | 0x0042E878, true);
            y += HEIGHT + GAP;
        }
    }
}
