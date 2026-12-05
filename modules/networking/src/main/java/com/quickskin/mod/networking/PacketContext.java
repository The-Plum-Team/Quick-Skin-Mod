package com.quickskin.mod.networking;

import net.minecraft.world.entity.player.Player;

/**
 * What a packet handler learns about the packet it was handed: the player it belongs to (the
 * sender on a server, the local player on a client) and the thread the game commits state on.
 * A handler may be called off that thread and queues whatever touches the game.
 */
public interface PacketContext {
    Player getPlayer();

    void queue(Runnable task);
}
