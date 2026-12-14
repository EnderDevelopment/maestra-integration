package com.enderdevelopment.lunacompanion;

import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Central coordinator: knows which players have integrated a key (masters),
 * keeps per-player conversation context, and routes chat through the
 * Gemini client on a background thread so the server never blocks.
 */
public final class LunaManager {
    private static final LunaManager INSTANCE = new LunaManager();
    private static final int CONTEXT_MESSAGES = 6;

    private final Map<UUID, String> apiKeys = new ConcurrentHashMap<>();
    private final Map<UUID, List<String>> history = new ConcurrentHashMap<>();
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "luna-gemini");
        t.setDaemon(true);
        return t;
    });

    private volatile MinecraftServer server;
    private volatile Path storageFile;
    private GeminiClient client;

    private LunaManager() {
    }

    public static LunaManager getInstance() {
        return INSTANCE;
    }

    public void setServer(MinecraftServer server) {
        this.server = server;
        if (server != null) {
            this.storageFile = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)
                    .resolve("data").resolve("lunacompanion_keys.json");
            loadKeys();
            this.client = new GeminiClient();
        }
    }

    public boolean isMaster(UUID playerId) {
        return apiKeys.containsKey(playerId);
    }

    public boolean hasKey(UUID playerId) {
        return apiKeys.containsKey(playerId);
    }

    /**
     * Integrates the given Gemini API key for the player, making them Luna's master.
     */
    public boolean integrateKey(UUID playerId, String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            return false;
        }
        apiKeys.put(playerId, apiKey.trim());
        saveKeys();
        return true;
    }

    /**
     * Removes the binding for a player.
     */
    public boolean removeKey(UUID playerId) {
        boolean removed = apiKeys.remove(playerId) != null;
        if (removed) {
            saveKeys();
            history.remove(playerId);
        }
        return removed;
    }

    public String getMaskedKey(UUID playerId) {
        String key = apiKeys.get(playerId);
        if (key == null) {
            return null;
        }
        if (key.length() <= 8) {
            return "****";
        }
        return key.substring(0, 4) + "…" + key.substring(key.length() - 4);
    }

    /**
     * Sends the player's chat line to Gemini on the background thread and
     * broadcasts Luna's answer in chat. Falls back to an offline persona when
     * the API call fails.
     */
    public void handleChat(ServerPlayer sender, String message) {
        UUID id = sender.getUUID();
        String apiKey = apiKeys.get(id);
        List<String> context = history.computeIfAbsent(id, k -> new ArrayList<>());
        String tagged = (apiKey != null ? "[MASTER: " + sender.getName().getString() +"] "
                : "[STRANGER: " + sender.getName().getString() + "] ") + message;

        context.add("Player: " + message);
        while (context.size() > CONTEXT_MESSAGES) {
            context.remove(0);
        }

        executor.submit(() -> {
            String reply;
            try {
                if (apiKey == null || client == null) {
                    reply = offlineReply(sender.getName().getString());
                } else {
                    String prompt = LunaCharacter.SYSTEM_PROMPT + "\n\nRecent conversation:\n"
                            + String.join("\n", context);
                    reply = client.generate(apiKey, prompt, tagged);
                }
            } catch (Exception e) {
                LunaCompanionMod.LOGGER.warn("Gemini call failed for {}: {}", sender.getName().getString(), e.getMessage());
                reply = "Master…? My thoughts seem distant right now (API error: " + e.getMessage() + ")";
            }
            context.add("Luna: " + reply);
            while (context.size() > CONTEXT_MESSAGES) {
                context.remove(0);
            }
            broadcast(sender, reply);
        });
    }

    private String offlineReply(String name) {
        return "Nice to meet you, " + name + "! Integrate your Gemini API key with /luna key so I can truly think.";
    }

    private void broadcast(ServerPlayer sender, String reply) {
        MinecraftServer s = server;
        if (s == null) {
            return;
        }
        s.execute(() -> {
            Component text = Component.literal("<Luna> " + reply);
            s.getPlayerList().broadcastSystemMessage(text, false);
        });
    }

    public void greet(ServerPlayer player) {
        UUID id = player.getUUID();
        if (isMaster(id)) {
            broadcast(player, LunaCharacter.greetingFor(player.getName().getString(), true));
        } else {
            broadcast(player, LunaCharacter.greetingFor(player.getName().getString(), false));
        }
    }

    public void shutdown() {
        executor.shutdown();
        try {
            executor.awaitTermination(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------
    // Key persistence (server world data folder)
    // ------------------------------------------------------------------

    private void loadKeys() {
        Path file = storageFile;
        if (file == null || !Files.exists(file)) {
            return;
        }
        try {
            String body = Files.readString(file, StandardCharsets.UTF_8);
            // Simple {"uuid":"key"} map parsing without external libraries.
            int i = 0;
            while ((i = body.indexOf('"', i)) >= 0) {
                int keyStart = i + 1;
                int keyEnd = body.indexOf('"', keyStart);
                if (keyEnd < 0) {
                    break;
                }
                String uuid = body.substring(keyStart, keyEnd);
                int colon = body.indexOf(':', keyEnd);
                if (colon < 0) {
                    break;
                }
                int valStart = body.indexOf('"', colon);
                if (valStart < 0) {
                    break;
                }
                int valEnd = body.indexOf('"', valStart + 1);
                if (valEnd < 0) {
                    break;
                }
                try {
                    apiKeys.put(UUID.fromString(uuid), body.substring(valStart + 1, valEnd));
                } catch (IllegalArgumentException ignored) {
                    // skip malformed entry
                }
                i = valEnd + 1;
            }
            LunaCompanionMod.LOGGER.info("Loaded {} integrated API keys for Luna.", apiKeys.size());
        } catch (IOException e) {
            LunaCompanionMod.LOGGER.error("Could not read Luna key store: {}", e.getMessage());
        }
    }

    private void saveKeys() {
        Path file = storageFile;
        if (file == null) {
            return;
        }
        StringBuilder sb = new StringBuilder("{");
        boolean first = true;
        for (Map.Entry<UUID, String> e : apiKeys.entrySet()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append('"').append(e.getKey()).append("\":\"").append(e.getValue()).append('"');
        }
        sb.append('}');
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LunaCompanionMod.LOGGER.error("Could not save Luna key store: {}", e.getMessage());
        }
    }
}
