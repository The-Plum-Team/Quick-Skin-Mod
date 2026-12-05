package com.quickskin.mod.event;

import com.mojang.brigadier.CommandDispatcher;
import com.quickskin.mod.platform.Hook;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Consumer;

/** The server-side points of the game Quick Skin listens to, on a dedicated server and in a hosted world. */
public final class ServerHooks {
    /** The server finished its own initialisation and has not ticked yet. */
    public static final Hook<Consumer<MinecraftServer>> SERVER_STARTING = new Hook<>();
    public static final Hook<Consumer<MinecraftServer>> SERVER_STOPPING = new Hook<>();
    public static final Hook<Consumer<MinecraftServer>> SERVER_STOPPED = new Hook<>();
    public static final Hook<Consumer<MinecraftServer>> SERVER_TICK_END = new Hook<>();
    /** A player was placed in the world, after the game sent them everything of its own. */
    public static final Hook<Consumer<ServerPlayer>> PLAYER_JOIN = new Hook<>();
    /** A player is leaving and is still in the player list. */
    public static final Hook<Consumer<ServerPlayer>> PLAYER_QUIT = new Hook<>();
    /** The player a respawn created. */
    public static final Hook<Consumer<ServerPlayer>> PLAYER_RESPAWN = new Hook<>();
    public static final Hook<Consumer<ServerPlayer>> PLAYER_CHANGED_DIMENSION = new Hook<>();
    public static final Hook<CommandRegistration> COMMANDS = new Hook<>();

    @FunctionalInterface
    public interface CommandRegistration {
        void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext context,
                      Commands.CommandSelection selection);
    }

    private ServerHooks() {
    }

    public static void fire(Hook<Consumer<MinecraftServer>> hook, MinecraftServer server) {
        for (Consumer<MinecraftServer> listener : hook.listeners()) {
            listener.accept(server);
        }
    }

    public static void fire(Hook<Consumer<ServerPlayer>> hook, ServerPlayer player) {
        for (Consumer<ServerPlayer> listener : hook.listeners()) {
            listener.accept(player);
        }
    }

    public static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher,
                                        CommandBuildContext context, Commands.CommandSelection selection) {
        for (CommandRegistration listener : COMMANDS.listeners()) {
            listener.register(dispatcher, context, selection);
        }
    }
}
