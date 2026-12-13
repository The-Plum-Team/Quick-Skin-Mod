package com.quickskin.mod.client.rendering;

/**
 * The skin menu and the world exchange the player's placement and the items on the floor.
 * Either can run first: from 26.1 the GUI is extracted before the world draws the player.
 * Keep each result for its frame and the next, however long a shader pack takes to draw them.
 */
final class WorldArmorFrame {
    private int session;
    private int framesLeft;

    void remember(int session) {
        this.session = session;
        framesLeft = 2;
    }

    boolean available(int session) {
        return framesLeft > 0 && this.session == session;
    }

    void beginFrame() {
        if (framesLeft > 0) {
            framesLeft--;
        }
    }

    void clear() {
        framesLeft = 0;
    }
}
