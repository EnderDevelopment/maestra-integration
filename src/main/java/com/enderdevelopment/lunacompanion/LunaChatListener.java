package com.enderdevelopment.lunacompanion;

import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;

/**
 * Listens to chat messages and player joins.
 * Every chat line from a player with an integrated key is forwarded to Luna
 * (her master) and answered in chat. Joins trigger a greeting.
 */
public final class LunaChatListener {
    private LunaChatListener() {
    }

    public static void register() {
        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
            String text = message.signedContent();
            if (text != null && !text.startsWith("/")) {
                LunaManager.getInstance().handleChat(sender, text);
            }
        });

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.player;
            server.execute(() -> LunaManager.getInstance().greet(player));
        });
    }
}
