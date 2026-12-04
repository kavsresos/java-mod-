package com.blackholepay;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

import java.util.Random;

/**
 * Procedural black hole: swirling stars, accretion disk, lensed halo, collapse, flash,
 * shockwaves, sparks and a gold "+$1" payoff. Only uses DrawContext#fill so it has no texture needs.
 */
public final class BlackHoleAnimation {
    // ---- timeline (seconds) ----
    private static final float T_COLLAPSE = 3.6f;  // hole starts shrinking, screen whitens
    private static final float T_BOOM = 4.15f;     // flash + boom sound
    private static final float T_END = 6.4f;

    private static final int DISK = 800;
    private static final int STARS = 150;
    private static final int SPARKS = 110;

    private static final float SQUASH = 0.26f;
    private static final float TILT = -0.2f;
    private static final float CT = (float) Math.cos(TILT);
    private static final float ST = (float) Math.sin(TILT);

    private static final float[] DISK_RAD = new float[DISK];
    private static final float[] DISK_ANG = new float[DISK];
    private static final float[] DISK_JIT = new float[DISK];
    private static final boolean[] DISK_BIG = new boolean[DISK];
    private static final float[] STAR_PHASE = new float[STARS];
    private static final float[] STAR_ANG = new float[STARS];
    private static final boolean[] STAR_BIG = new boolean[STARS];
    private static final float[] SPARK_ANG = new float[SPARKS];
    private static final float[] SPARK_SPEED = new float[SPARKS];

    static {
        Random r = new Random(1337L);
        for (int i = 0; i < DISK; i++) {
            DISK_RAD[i] = 1.25f + 2.6f * (float) Math.pow(r.nextFloat(), 1.6);
            DISK_ANG[i] = r.nextFloat() * (float) (Math.PI * 2);
            DISK_JIT[i] = (r.nextFloat() - 0.5f) * 0.05f;
            DISK_BIG[i] = DISK_RAD[i] < 2.3f && r.nextFloat() < 0.55f;
        }
        for (int i = 0; i < STARS; i++) {
            STAR_PHASE[i] = r.nextFloat();
            STAR_ANG[i] = r.nextFloat() * (float) (Math.PI * 2);
            STAR_BIG[i] = r.nextFloat() < 0.3f;
        }
        for (int i = 0; i < SPARKS; i++) {
            SPARK_ANG[i] = r.nextFloat() * (float) (Math.PI * 2);
            SPARK_SPEED[i] = 0.35f + 0.65f * r.nextFloat();
        }
    }

    private static final SoundEvent CHARGE = SoundEvent.of(Identifier.of("blackholepay", "blackhole.charge"));
    private static final SoundEvent BOOM = SoundEvent.of(Identifier.of("blackholepay", "blackhole.boom"));

    private static volatile boolean active = false;
    private static long startNanos;
    private static boolean boomPlayed;
    private static boolean extraSoundPlayed;
    private static int animationTier;
    private static String label = "$10.00";
    private static String playerName = "";

    // screen size for the current frame (used by rect())
    private static int sw, sh;

    private BlackHoleAnimation() {}

    public static void start(String text, String name) {
        start(text, name, 0);
    }

    public static void start(String text, String name, int tier) {
        if (active) {
            return;
        }
        label = text;
        playerName = name;
        animationTier = Math.max(0, Math.min(3, tier));
        PlayerSkinCache.request(name);
        startNanos = System.nanoTime();
        boomPlayed = false;
        extraSoundPlayed = false;
        active = true;
        play(CHARGE, 0.92f + animationTier * 0.12f);
    }

    private static void play(SoundEvent ev) {
        play(ev, 1.0f);
    }

    private static void play(SoundEvent ev, float pitch) {
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.getSoundManager().play(PositionedSoundInstance.ui(ev, pitch, Config.volume));
    }

    // ------------------------------------------------------------------ render

    public static void render(DrawContext g) {
        if (!active) {
            return;
        }
        float t = (System.nanoTime() - startNanos) / 1_000_000_000f;
        if (t >= T_END) {
            active = false;
            return;
        }
        if (!boomPlayed && t >= T_BOOM) {
            boomPlayed = true;
            play(BOOM, 0.92f + animationTier * 0.10f);
        }
        if (!extraSoundPlayed && animationTier >= 2 && t >= T_BOOM + 0.24f) {
            extraSoundPlayed = true;
            play(CHARGE, 1.12f + animationTier * 0.10f);
        }
        if (animationTier >= 3 && t >= T_BOOM + 0.58f && extraSoundPlayed) {
            extraSoundPlayed = false;
            animationTier = 2;
            play(BOOM, 0.82f);
        }

        sw = g.getScaledWindowWidth();
        sh = g.getScaledWindowHeight();
        int cx = sw / 2;
        int cy = sh / 2;
        float minDim = Math.min(sw, sh);
        float maxR = (float) Math.hypot(sw, sh) / 2f;

        float outro = 1f - smooth(5.2f, T_END, t);
        float intro = smooth(0f, 0.9f, t);
        boolean pre = t < T_BOOM;

        // collapse progress 0..1
        float q = clamp01((t - T_COLLAPSE) / (T_BOOM - T_COLLAPSE));

        // hole radius
        float rMax = minDim * 0.17f;
        float R;
        if (t < T_COLLAPSE) {
            float p = clamp01(t / T_COLLAPSE);
            R = rMax * (0.05f + 0.95f * smooth(0f, 1f, p));
        } else if (pre) {
            R = rMax * (1f - (float) Math.pow(q, 2.2)) * (1f + 0.15f * q);
        } else {
            R = 0f;
        }

        // 1. darken the screen
        int va = (int) (185 * intro * outro);
        if (va > 0) {
            rect(g, 0, 0, sw, sh, argb(va, 2, 0, 10));
        }

        // 2. stars being pulled in
        float starVis = intro * (pre ? 1f : 0f) * outro;
        if (starVis > 0f) {
            drawStars(g, cx, cy, R, maxR, t, starVis);
        }

        // 3. the hole itself
        if (pre && R >= 1f) {
            float diskVis = smooth(0.3f, 1.8f, t) * outro;
            float spin = 2.2f * t + 1.4f * t * t;

            drawDisk(g, cx, cy, R, spin, q, diskVis, false);   // back half + lensed halo

            // glow
            float glow = smooth(0.1f, 1.4f, t) * outro;
            int glowLayers = 7 + animationTier * 3;
            for (int k = 0; k < glowLayers; k++) {
                float gr = R * (1.03f + 0.55f * (glowLayers - k) / (float) glowLayers);
                int glowColor = animationTier >= 2
                        ? argb((int) (18 * glow), 90 + k * 5, 120, 255)
                        : argb((int) (16 * glow), 255, 110 + k * 8, 40 + k * 10);
                disc(g, cx, cy, gr, glowColor);
            }
            disc(g, cx, cy, R * (1.9f + animationTier * 0.18f), argb((int) (10 * glow), 120, 40, 200));
            if (animationTier >= 1) {
                ring(g, cx, cy, R * 1.28f, Math.max(1f, R * 0.025f),
                        argb((int) (95 * glow), 100, 190, 255));
            }
            if (animationTier >= 3) {
                ring(g, cx, cy, R * 1.48f, Math.max(1f, R * 0.018f),
                        argb((int) (110 * glow), 210, 100, 255));
            }

            // event horizon
            disc(g, cx, cy, R, 0xFF000000);

            drawDisk(g, cx, cy, R, spin, q, diskVis, true);    // front half

            // photon ring
            float ringVis = smooth(0.2f, 1.2f, t) * outro;
            float thick = Math.max(1f, R * 0.045f);
            ring(g, cx, cy, R * 1.07f + 1f, thick * 2.2f, argb((int) (70 * ringVis), 255, 190, 120));
            ring(g, cx, cy, R * 1.04f + 1f, thick, argb((int) (230 * ringVis), 255, 236, 200));
        }

        // 4. build-up whitening, then flash
        if (pre && q > 0f) {
            rect(g, 0, 0, sw, sh, argb((int) (110 * q * q), 255, 240, 220));
        }
        float fl = 1f - (t - T_BOOM) / 0.7f;
        if (!pre && fl > 0f) {
            rect(g, 0, 0, sw, sh, argb((int) (255 * fl * fl), 255, 250, 235));
        }

        // 5. aftermath
        if (!pre) {
            float tb = t - T_BOOM;
            drawShockwaves(g, cx, cy, maxR, tb, outro);
            drawSparks(g, cx, cy, maxR, tb, outro);
            drawPaymentInfo(g, cx, cy, t);
        }
    }

    // ------------------------------------------------------------------ pieces

    private static void drawStars(DrawContext g, int cx, int cy, float R, float maxR, float t, float vis) {
        for (int i = 0; i < STARS; i++) {
            float life = (t * 0.32f + STAR_PHASE[i]) % 1f;
            float fadeIn = Math.min(1f, life * 6f);
            for (int k = 0; k < 5; k++) {
                float l2 = Math.max(0f, life - k * 0.012f);
                float rr = maxR * 1.05f * (float) Math.pow(1f - l2, 1.7);
                if (rr < R * 1.05f) {
                    continue;
                }
                float ang = STAR_ANG[i] + (1f - l2) * 2.4f + t * 0.15f;
                int x = cx + Math.round(rr * (float) Math.cos(ang));
                int y = cy + Math.round(rr * (float) Math.sin(ang));
                int a = (int) (235 * vis * fadeIn * (1f - k * 0.19f));
                int size = (k == 0 && STAR_BIG[i]) ? 2 : 1;
                rect(g, x, y, x + size, y + size, argb(a, 200, 220, 255));
            }
        }
    }

    private static void drawDisk(DrawContext g, int cx, int cy, float R, float spin, float q,
                                 float vis, boolean front) {
        if (vis <= 0f) {
            return;
        }
        for (int i = 0; i < DISK; i++) {
            float rad0 = DISK_RAD[i];
            float a = DISK_ANG[i] + spin / (float) Math.pow(rad0, 1.5);
            float ca = (float) Math.cos(a);
            float sa = (float) Math.sin(a);
            boolean isFront = sa > 0f;
            if (isFront != front) {
                continue;
            }

            float tau = clamp01((rad0 - 1.25f) / 2.6f);
            float bright = 0.8f + 0.2f * (-ca);            // left side (approaching) is a bit brighter
            int alpha = (int) (255 * vis * bright);
            int col = diskColor(tau, alpha);
            int size = DISK_BIG[i] ? 2 : 1;

            float rad = rad0 * (1f - 0.85f * q);
            float dx = R * rad * ca;
            float dy = R * rad * sa * SQUASH + R * DISK_JIT[i];
            int x = cx + Math.round(dx * CT - dy * ST);
            int y = cy + Math.round(dx * ST + dy * CT);
            rect(g, x, y, x + size, y + size, col);

            // short motion trail behind the particle
            float a2 = a - 0.16f / (float) Math.pow(rad0, 1.5);
            float dx2 = R * rad * (float) Math.cos(a2);
            float dy2 = R * rad * (float) Math.sin(a2) * SQUASH + R * DISK_JIT[i];
            int x2 = cx + Math.round(dx2 * CT - dy2 * ST);
            int y2 = cy + Math.round(dx2 * ST + dy2 * CT);
            rect(g, x2, y2, x2 + size, y2 + size, argb(alpha / 2, (col >> 16) & 255, (col >> 8) & 255, col & 255));

            // gravitational lensing: the far side of the disk bends over and under the hole
            if (!front) {
                float rho = R * (1.1f + (rad0 - 1.25f) * 0.2f) * (1f - 0.6f * q);
                float ax = rho * ca;
                float ay = rho * (-sa);                     // -sa > 0 on the back half
                int tx = cx + Math.round(ax * CT + ay * ST);
                int ty = cy + Math.round(ax * ST - ay * CT);
                rect(g, tx, ty, tx + size, ty + size, col);
                int bx = cx + Math.round(ax * CT - 0.9f * ay * ST);
                int by = cy + Math.round(ax * ST + 0.9f * ay * CT);
                rect(g, bx, by, bx + size, by + size, argb(alpha / 2, (col >> 16) & 255, (col >> 8) & 255, col & 255));
            }
        }
    }

    private static int diskColor(float tau, int alpha) {
        int r;
        int gr;
        int b;
        if (tau < 0.35f) {
            float u = tau / 0.35f;
            r = 255;
            gr = lerp(244, 170, u);
            b = lerp(214, 60, u);
        } else {
            float u = (tau - 0.35f) / 0.65f;
            r = lerp(255, 150, u);
            gr = lerp(170, 40, u);
            b = lerp(60, 110, u);
        }
        return argb(alpha, r, gr, b);
    }

    private static void drawShockwaves(DrawContext g, int cx, int cy, float maxR, float tb, float outro) {
        int waveCount = 3 + animationTier * 2;
        for (int k = 0; k < waveCount; k++) {
            float tk = tb - k * (0.18f - animationTier * 0.025f);
            if (tk < 0f || tk > 1.6f) {
                continue;
            }
            float p = tk / 1.6f;
            float e = 1f - (float) Math.pow(1f - p, 3);
            float r = e * maxR * 1.05f;
            float thick = 3f + (1f - p) * 8f;
            int a = (int) (200 * (1f - p) * outro);
            int red = animationTier >= 2 ? 110 : 255;
            int green = animationTier >= 2 ? 170 : 200 - Math.min(k, 2) * 30;
            int blue = animationTier >= 1 ? 255 : 120 + Math.min(k, 2) * 40;
            ring(g, cx, cy, r, thick, argb(a, red, green, blue));
        }
    }

    private static void drawSparks(DrawContext g, int cx, int cy, float maxR, float tb, float outro) {
        if (tb < 0f || tb > 1.8f) {
            return;
        }
        float p = tb / 1.8f;
        float e = 1f - (float) Math.pow(1f - p, 2.5);
        for (int i = 0; i < SPARKS; i++) {
            float dist = SPARK_SPEED[i] * e * maxR * 0.9f;
            float ca = (float) Math.cos(SPARK_ANG[i]);
            float sa = (float) Math.sin(SPARK_ANG[i]);
            for (int k = 0; k < 3 + animationTier; k++) {
                float d = Math.max(0f, dist - k * 5f);
                int x = cx + Math.round(d * ca);
                int y = cy + Math.round(d * sa);
                int a = (int) (255 * (1f - p) * (1f - k * 0.3f) * outro);
                int size = (p < 0.5f && k == 0) ? 2 : 1;
                int g2 = lerp(140, 235, SPARK_SPEED[i]);
                rect(g, x, y, x + size, y + size, argb(a, 255, g2, 90));
            }
        }
    }

    private static void drawPaymentInfo(DrawContext g, int cx, int cy, float t) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float fadeIn = smooth(T_BOOM + 0.25f, T_BOOM + 0.7f, t);
        float fadeOut = 1f - smooth(5.2f, T_END, t);
        int alpha = (int) (255 * fadeIn * fadeOut);
        if (alpha <= 0 || mc.textRenderer == null) return;

        int headSize = 40;
        int gap = 14;
        int maxTextWidth = 220;
        String name = playerName;
        if (mc.textRenderer.getWidth(name) > maxTextWidth) {
            name = mc.textRenderer.trimToWidth(name, maxTextWidth);
        }
        String amount = label;
        int textWidth = Math.max(mc.textRenderer.getWidth(name), mc.textRenderer.getWidth(amount));
        int contentWidth = headSize + gap + textWidth;
        int x = (sw - contentWidth) / 2;
        int y = (sh - headSize) / 2;
        int textX = x + headSize + gap;
        int textY = y + 5;

        SkinTextures skin = PlayerSkinCache.get(playerName);
        if (skin != null) {
            PlayerSkinDrawer.draw(g, skin, x, y, headSize, (alpha << 24) | 0x00FFFFFF);
        } else {
            g.fill(x, y, x + headSize, y + headSize, (alpha << 24) | 0x00805C42);
        }

        int white = (alpha << 24) | 0x00FFFFFF;
        int green = (alpha << 24) | 0x0042E878;
        g.drawText(mc.textRenderer, name, textX, textY, white, true);
        g.drawText(mc.textRenderer, amount, textX, textY + 16, green, true);
    }

    private static void drawLabel(DrawContext g, int cx, int cy, int s, float t) {
        float a = smooth(T_BOOM + 0.25f, T_BOOM + 0.75f, t) * (1f - smooth(5.2f, T_END, t));
        int alpha = (int) (255 * a);
        if (alpha <= 0) {
            return;
        }
        String text = label;
        int n = text.length();
        int total = (n * 6 - 1) * s;
        int x0 = cx - total / 2;
        int y0 = cy - (7 * s) / 2;
        for (int pass = 0; pass < 2; pass++) {
            int off = pass == 0 ? s : 0;
            int col = pass == 0 ? argb((int) (alpha * 0.8f), 70, 30, 0) : argb(alpha, 255, 214, 80);
            for (int c = 0; c < n; c++) {
                String[] gl = glyph(text.charAt(c));
                if (gl == null) {
                    continue;
                }
                for (int row = 0; row < 7; row++) {
                    for (int colI = 0; colI < 5; colI++) {
                        if (gl[row].charAt(colI) == '#') {
                            int px = x0 + off + (c * 6 + colI) * s;
                            int py = y0 + off + row * s;
                            rect(g, px, py, px + s, py + s, col);
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ drawing helpers

    /** fill() clamped to the screen so huge shockwave rings never send crazy coordinates. */
    private static void rect(DrawContext g, int x1, int y1, int x2, int y2, int color) {
        if ((color >>> 24) == 0) {
            return;
        }
        int ax = Math.max(0, Math.min(x1, x2));
        int bx = Math.min(sw, Math.max(x1, x2));
        int ay = Math.max(0, Math.min(y1, y2));
        int by = Math.min(sh, Math.max(y1, y2));
        if (bx <= ax || by <= ay) {
            return;
        }
        g.fill(ax, ay, bx, by, color);
    }

    private static void disc(DrawContext g, int cx, int cy, float r, int color) {
        int ri = Math.round(r);
        if (ri < 1) {
            return;
        }
        int step = Math.max(1, ri / 36);
        for (int y0 = -ri; y0 < ri; y0 += step) {
            float c = y0 + step * 0.5f;
            float d = (float) ri * ri - c * c;
            if (d <= 0f) {
                continue;
            }
            int hw = Math.round((float) Math.sqrt(d));
            rect(g, cx - hw, cy + y0, cx + hw, cy + y0 + step, color);
        }
    }

    private static void ring(DrawContext g, int cx, int cy, float outer, float thick, int color) {
        int ro = Math.round(outer);
        int ri = Math.max(0, Math.round(outer - thick));
        if (ro < 1) {
            return;
        }
        int step = Math.max(1, ro / 90);
        for (int y0 = -ro; y0 < ro; y0 += step) {
            float c = y0 + step * 0.5f;
            float dOut = (float) ro * ro - c * c;
            if (dOut <= 0f) {
                continue;
            }
            int ho = Math.round((float) Math.sqrt(dOut));
            float dIn = (float) ri * ri - c * c;
            if (dIn > 0f) {
                int hi = Math.round((float) Math.sqrt(dIn));
                rect(g, cx - ho, cy + y0, cx - hi, cy + y0 + step, color);
                rect(g, cx + hi, cy + y0, cx + ho, cy + y0 + step, color);
            } else {
                rect(g, cx - ho, cy + y0, cx + ho, cy + y0 + step, color);
            }
        }
    }

    private static int argb(int a, int r, int g, int b) {
        return (clamp255(a) << 24) | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
    }

    private static int clamp255(int v) {
        return v < 0 ? 0 : Math.min(v, 255);
    }

    private static float clamp01(float v) {
        return v < 0f ? 0f : Math.min(v, 1f);
    }

    private static float smooth(float e0, float e1, float x) {
        float t = clamp01((x - e0) / (e1 - e0));
        return t * t * (3f - 2f * t);
    }

    private static int lerp(int a, int b, float u) {
        return Math.round(a + (b - a) * u);
    }

    // 5x7 pixel font for the "+$1" payoff text
    private static String[] glyph(char c) {
        return switch (Character.toUpperCase(c)) {
            case '0' -> new String[]{".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###."};
            case '1' -> new String[]{"..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."};
            case '2' -> new String[]{".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"};
            case '3' -> new String[]{"#####", "...#.", "..#..", "...#.", "....#", "#...#", ".###."};
            case '4' -> new String[]{"...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."};
            case '5' -> new String[]{"#####", "#....", "####.", "....#", "....#", "#...#", ".###."};
            case '6' -> new String[]{"..##.", ".#...", "#....", "####.", "#...#", "#...#", ".###."};
            case '7' -> new String[]{"#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."};
            case '8' -> new String[]{".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."};
            case '9' -> new String[]{".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##.."};
            case '+' -> new String[]{".....", "..#..", "..#..", "#####", "..#..", "..#..", "....."};
            case '$' -> new String[]{"..#..", ".####", "#.#..", ".###.", "..#.#", "####.", "..#.."};
            case '.' -> new String[]{".....", ".....", ".....", ".....", ".....", ".##..", ".##.."};
            case ',' -> new String[]{".....", ".....", ".....", ".....", ".##..", "..#..", ".#..."};
            case 'K' -> new String[]{"#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"};
            case 'M' -> new String[]{"#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"};
            case 'B' -> new String[]{"####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."};
            case 'T' -> new String[]{"#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."};
            default -> null;
        };
    }
}
