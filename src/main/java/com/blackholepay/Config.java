package com.blackholepay;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Settings stored in .minecraft/config/blackholepay.properties. */
public final class Config {
    /** Minimum payment required to trigger the animation. */
    public static double amount = 10.0;
    /** Kept for compatibility; false means amount is a minimum threshold. */
    public static boolean exact = false;
    /** Sound volume, from 0.0 to 1.0. */
    public static float volume = 1.0f;
    /** Minimum payment required to show a corner notification. */
    public static double notificationAmount = 2.0;
    public static int notificationDuration = 5;
    public static int maxNotifications = 5;

    private static final Path FILE = FabricLoader.getInstance()
            .getConfigDir().resolve("blackholepay.properties");

    private Config() {}

    public static void load() {
        Properties props = new Properties();
        try {
            if (Files.exists(FILE)) {
                try (InputStream in = Files.newInputStream(FILE)) {
                    props.load(in);
                }

                // Upgrade the original out-of-the-box defaults to the new test defaults.
                boolean oldDefaults =
                        "1".equals(props.getProperty("amount", "").trim())
                        && "exact".equalsIgnoreCase(props.getProperty("mode", "exact").trim())
                        && "1".equals(props.getProperty("notificationAmount", "").trim());
                if (oldDefaults) {
                    props.setProperty("amount", "10");
                    props.setProperty("mode", "atleast");
                    props.setProperty("notificationAmount", "2");
                }
            } else {
                props.setProperty("amount", "10");
                props.setProperty("mode", "atleast");
                props.setProperty("volume", "1.0");
                props.setProperty("notificationAmount", "2");
                props.setProperty("notificationDuration", "5");
                props.setProperty("maxNotifications", "5");
            }

            amount = Math.max(0.0, Double.parseDouble(props.getProperty("amount", "10").trim()));
            exact = "exact".equalsIgnoreCase(props.getProperty("mode", "atleast").trim());
            volume = Math.max(0f, Math.min(1f,
                    Float.parseFloat(props.getProperty("volume", "1.0").trim())));
            notificationAmount = Math.max(0.0,
                    Double.parseDouble(props.getProperty("notificationAmount", "2").trim()));
            notificationDuration = Math.max(1, Math.min(30,
                    Integer.parseInt(props.getProperty("notificationDuration", "5").trim())));
            maxNotifications = Math.max(1, Math.min(10,
                    Integer.parseInt(props.getProperty("maxNotifications", "5").trim())));
            save();
        } catch (Exception e) {
            System.err.println("[BlackHolePay] Could not read config, using defaults: " + e);
        }
    }

    public static void save() {
        Properties props = new Properties();
        props.setProperty("amount", Double.toString(amount));
        props.setProperty("mode", exact ? "exact" : "atleast");
        props.setProperty("volume", Float.toString(volume));
        props.setProperty("notificationAmount", Double.toString(notificationAmount));
        props.setProperty("notificationDuration", Integer.toString(notificationDuration));
        props.setProperty("maxNotifications", Integer.toString(maxNotifications));
        try {
            Files.createDirectories(FILE.getParent());
            try (OutputStream out = Files.newOutputStream(FILE)) {
                props.store(out, "Black Hole Pay settings");
            }
        } catch (Exception e) {
            System.err.println("[BlackHolePay] Could not save config: " + e);
        }
    }
}
