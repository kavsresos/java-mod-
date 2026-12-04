package com.blackholepay;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
    /** Minimums for progressively more elaborate payment animations. */
    public static double supernovaAmount = 50.0;
    public static double galaxyAmount = 100.0;
    public static double cosmicAmount = 500.0;
    public static int notificationDuration = 5;
    public static int maxNotifications = 5;

    private static final Path FILE = FabricLoader.getInstance()
            .getConfigDir().resolve("blackholepay.properties");

    private static final Pattern AMOUNT_INPUT = Pattern.compile(
            "^\\$?([0-9]+(?:\\.[0-9]+)?)(trillion|tril|billion|bill|million|mil|thousand|k|m|b|t)?$",
            Pattern.CASE_INSENSITIVE
    );

    private Config() {}

    /** Returns the strongest animation tier reached by a payment. */
    public static int animationTierFor(double value) {
        if (value >= cosmicAmount) return 3;
        if (value >= galaxyAmount) return 2;
        if (value >= supernovaAmount) return 1;
        return 0;
    }

    /** Parse plain numbers and common abbreviated amounts such as 1m, 1 bill, or 1t. */
    public static double parseAmount(String input) {
        String normalized = input == null ? "" : input.trim().toLowerCase(Locale.ROOT)
                .replace(",", "").replaceAll("\\s+", "");
        Matcher matcher = AMOUNT_INPUT.matcher(normalized);
        if (!matcher.matches()) {
            throw new NumberFormatException("Invalid amount");
        }

        double value = Double.parseDouble(matcher.group(1));
        String suffix = matcher.group(2);
        if (suffix != null) {
            if (suffix.equals("k") || suffix.equals("thousand")) value *= 1_000d;
            else if (suffix.equals("m") || suffix.equals("mil") || suffix.equals("million")) value *= 1_000_000d;
            else if (suffix.equals("b") || suffix.equals("bill") || suffix.equals("billion")) value *= 1_000_000_000d;
            else if (suffix.equals("t") || suffix.equals("tril") || suffix.equals("trillion")) value *= 1_000_000_000_000d;
        }
        if (!Double.isFinite(value) || value < 0) throw new NumberFormatException("Invalid amount");
        return value;
    }

    /** Format configured values in a compact, readable form for test displays. */
    public static String formatAmount(double value) {
        if (value >= 1_000_000_000_000d) return "$" + compact(value / 1_000_000_000_000d) + "T";
        if (value >= 1_000_000_000d) return "$" + compact(value / 1_000_000_000d) + "B";
        if (value >= 1_000_000d) return "$" + compact(value / 1_000_000d) + "M";
        if (value >= 1_000d) return "$" + compact(value / 1_000d) + "K";
        return String.format(Locale.US, "$%.2f", value);
    }

    private static String compact(double value) {
        return value == Math.floor(value) ? String.format(Locale.US, "%.0f", value)
                : String.format(Locale.US, "%.2f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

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
                props.putIfAbsent("supernovaAmount", "50");
                props.putIfAbsent("galaxyAmount", "100");
                props.putIfAbsent("cosmicAmount", "500");
            } else {
                props.setProperty("amount", "10");
                props.setProperty("mode", "atleast");
                props.setProperty("volume", "1.0");
                props.setProperty("notificationAmount", "2");
                props.setProperty("supernovaAmount", "50");
                props.setProperty("galaxyAmount", "100");
                props.setProperty("cosmicAmount", "500");
                props.setProperty("notificationDuration", "5");
                props.setProperty("maxNotifications", "5");
            }

            amount = Math.max(0.0, Double.parseDouble(props.getProperty("amount", "10").trim()));
            exact = "exact".equalsIgnoreCase(props.getProperty("mode", "atleast").trim());
            volume = Math.max(0f, Math.min(1f,
                    Float.parseFloat(props.getProperty("volume", "1.0").trim())));
            notificationAmount = Math.max(0.0,
                    Double.parseDouble(props.getProperty("notificationAmount", "2").trim()));
            supernovaAmount = Math.max(0.0,
                    Double.parseDouble(props.getProperty("supernovaAmount", "50").trim()));
            galaxyAmount = Math.max(0.0,
                    Double.parseDouble(props.getProperty("galaxyAmount", "100").trim()));
            cosmicAmount = Math.max(0.0,
                    Double.parseDouble(props.getProperty("cosmicAmount", "500").trim()));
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
        props.setProperty("supernovaAmount", Double.toString(supernovaAmount));
        props.setProperty("galaxyAmount", Double.toString(galaxyAmount));
        props.setProperty("cosmicAmount", Double.toString(cosmicAmount));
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
