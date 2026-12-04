package com.blackholepay;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.SkinTextures;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.Set;

/** Resolves skins by Minecraft account name, including players not on the current server. */
public final class PlayerSkinCache {
    private static final ConcurrentMap<String, SkinTextures> SKINS = new ConcurrentHashMap<>();
    private static final Set<String> LOADING = ConcurrentHashMap.newKeySet();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();

    private PlayerSkinCache() {}

    public static SkinTextures get(String playerName) {
        if (playerName == null || playerName.isBlank()) return null;
        String key = playerName.toLowerCase(Locale.ROOT);
        SkinTextures cached = SKINS.get(key);
        if (cached == null) request(playerName);
        return cached;
    }

    public static void request(String playerName) {
        if (playerName == null || !playerName.matches("[A-Za-z0-9_]{1,16}")) return;
        String key = playerName.toLowerCase(Locale.ROOT);
        if (SKINS.containsKey(key) || FAILED.contains(key) || !LOADING.add(key)) return;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.mojang.com/users/profiles/minecraft/" + playerName))
                .timeout(Duration.ofSeconds(8)).GET().build();

        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenCompose(response -> {
                    if (response.statusCode() != 200) {
                        throw new IllegalStateException("Minecraft profile not found");
                    }
                    JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
                    String rawId = json.get("id").getAsString();
                    UUID uuid = UUID.fromString(rawId.replaceFirst(
                            "([0-9a-fA-F]{8})([0-9a-fA-F]{4})([0-9a-fA-F]{4})([0-9a-fA-F]{4})([0-9a-fA-F]{12})",
                            "$1-$2-$3-$4-$5"));
                    GameProfile profile = new GameProfile(uuid, playerName);
                    return MinecraftClient.getInstance().getSkinProvider().fetchSkinTextures(profile);
                })
                .whenComplete((textures, error) -> {
                    LOADING.remove(key);
                    if (error == null && textures != null && textures.isPresent()) {
                        MinecraftClient.getInstance().execute(() -> SKINS.put(key, textures.get()));
                    } else {
                        FAILED.add(key);
                    }
                });
    }
}
