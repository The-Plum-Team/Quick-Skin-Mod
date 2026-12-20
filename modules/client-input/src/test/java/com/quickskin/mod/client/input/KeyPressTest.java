package com.quickskin.mod.client.input;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeyPressTest {
    @Test
    void oneActionPerHoldAndShortTapsStillCount() {
        KeyPress press = new KeyPress();
        assertTrue(press.update(true, true));
        assertFalse(press.update(false, true));
        assertFalse(press.update(true, true));
        assertFalse(press.update(true, false));
        assertTrue(press.update(true, false));
        assertTrue(press.update(true, false));
        assertTrue(press.update(true, true));
        press.reset();
        assertTrue(press.update(true, true));
    }
}
