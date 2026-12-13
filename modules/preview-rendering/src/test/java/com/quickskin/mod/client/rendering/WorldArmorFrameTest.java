package com.quickskin.mod.client.rendering;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldArmorFrameTest {
    @Test
    void theVisiblePlayerCanBePickedUntilTheNextDrawEvenOnASlowFrame() {
        WorldArmorFrame player = new WorldArmorFrame();
        assertFalse(player.available(1));
        player.remember(1);
        assertTrue(player.available(1));
        // Mouse input and, from 26.1, the GUI can precede the next player draw.
        player.beginFrame();
        assertTrue(player.available(1));
        player.beginFrame();
        assertFalse(player.available(1));
    }

    @Test
    void theWorldCanDrawTheLastLayoutUntilTheMenuStopsProvidingOne() {
        WorldArmorFrame drops = new WorldArmorFrame();
        for (int frame = 0; frame < 5; frame++) {
            drops.remember(3);
            assertTrue(drops.available(3));
            drops.beginFrame();
            assertTrue(drops.available(3));
        }
        drops.beginFrame();
        assertFalse(drops.available(3));
    }

    @Test
    void neitherClosingNorChangingSessionsLeavesAPickTarget() {
        WorldArmorFrame player = new WorldArmorFrame();
        player.remember(2);
        player.beginFrame();
        assertFalse(player.available(3));
        player.remember(3);
        assertFalse(player.available(2));
        player.clear();
        assertFalse(player.available(3));
        player.beginFrame();
        assertFalse(player.available(3));
    }
}
