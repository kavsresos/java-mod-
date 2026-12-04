package com.blackholepay;

import net.fabricmc.loader.api.FabricLoader;

import java.io.OutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Tiny settings file: .minecraft/config/blackholepay.properties */
public final class Config {
    /** Dollar amount that triggers the animation. */
    public static double amount = 1.0;
    /** true = only exactly {@link #amount}; false = {@link #amount} or more. */
    public static boolean exact = true;
    /** Sound volume, 0.0 - 1.0. */
    public static float volume = 1.0f;

    private Config() {}

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("blackholepay.properties");
        Properties props = new Properties();
        try {
            if (Files.exists(file)) {
                try (InputStream in = Files.newInputStream(file)) {
                    props.load(in);
                }
            } else {
                props.setProperty("amount", "1");
                props.setProperty("mode", "exact");
                props.setProperty("volume", "1.0");
                try (OutputStream out = Files.newOutputStream(file)) {
                    props.store(out, "Black Hole Pay - mode: exact (only that amount) or atleast (that amount or more)");
                }
            }
            amount = Double.parseDouble(props.getProperty("amount", "1").trim());
            exact = !"atleast".equalsIgnoreCase(props.getProperty("mode", "exact").trim());
            volume = Math.max(0f, Math.min(1f, Float.parseFloat(props.getProperty("volume", "1.0").trim())));
        } catch (Exception e) {
            System.err.println("[BlackHolePay] Could not read config, using defaults: " + e);
        }
    }
}
