package com.enderdevelopment.lunacompanion;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point of the Luna Companion mod.
 * Wires up the server lifecycle, chat listening and the /luna command.
 */
public final class LunaCompanionMod implements ModInitializer {
    public static final String MOD_ID = "lunacompanion";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        LOGGER.info("Luna Companion initializing: an AI companion awaits her masters.");

        ServerLifecycleEvents.SERVER_STARTING.register(server ->
                LunaManager.getInstance().setServer(server));

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            LunaManager.getInstance().setServer(null);
            LunaManager.getInstance().shutdown();
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                LunaCommand.register(dispatcher));

        LunaChatListener.register();

        LOGGER.info("Luna Companion initialized. Players can integrate their Gemini API key with /luna key.");
    }
}
