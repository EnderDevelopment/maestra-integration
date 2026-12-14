package com.enderdevelopment.lunacompanion;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * The /luna command: integrate, check and remove a Gemini API key binding.
 * Keys are typed by the player themselves and stored only on the server.
 */
public final class LunaCommand {
    private LunaCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("luna")
                .then(Commands.literal("key")
                        .then(Commands.argument("apiKey", StringArgumentType.string())
                                .executes(ctx -> {
                                    var player = ctx.getSource().getPlayerOrException();
                                    String key = StringArgumentType.getString(ctx, "apiKey");
                                    boolean ok = LunaManager.getInstance().integrateKey(player.getUUID(), key);
                                    if (ok) {
                                        ctx.getSource().sendSuccess(() -> Component.literal(
                                                "§dLuna§f: Your API key is integrated. From now on, you are my master, "
                                                        + player.getName().getString() + " ♡"), false);
                                    } else {
                                        ctx.getSource().sendFailure(Component.literal(
                                                "That API key looks empty. Usage: /luna key \"YOUR_GEMINI_KEY\""));
                                    }
                                    return ok ? 1 : 0;
                                }))
                        .executes(ctx -> {
                            var player = ctx.getSource().getPlayer();
                            String masked = player != null
                                    ? LunaManager.getInstance().getMaskedKey(player.getUUID())
                                    : null;
                            if (masked == null) {
                                ctx.getSource().sendSuccess(() -> Component.literal(
                                        "§dLuna§f: You haven't integrated a key yet. Use /luna key \"YOUR_GEMINI_KEY\" to become my master."), false);
                            } else {
                                ctx.getSource().sendSuccess(() -> Component.literal(
                                        "§dLuna§f: Your integrated key is " + masked + ". You are bound to me, master."), false);
                            }
                            return 1;
                        }))
                .then(Commands.literal("unbind")
                        .executes(ctx -> {
                            var player = ctx.getSource().getPlayerOrException();
                            boolean removed = LunaManager.getInstance().removeKey(player.getUUID());
                            if (removed) {
                                ctx.getSource().sendSuccess(() -> Component.literal(
                                        "§dLuna§f: The bond is broken… Goodbye, former master."), false);
                            } else {
                                ctx.getSource().sendSuccess(() -> Component.literal(
                                        "§dLuna§f: There was no bond to break, stranger."), false);
                            }
                            return 1;
                        })));
    }
}
