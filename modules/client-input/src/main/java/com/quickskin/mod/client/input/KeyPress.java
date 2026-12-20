package com.quickskin.mod.client.input;

import net.minecraft.client.KeyMapping;

/** Consume one press, ignoring keyboard auto-repeat while a toggle key is held down. */
public final class KeyPress {
    private boolean down;

    public boolean poll(KeyMapping key) {
        boolean clicked = false;
        while (key.consumeClick()) clicked = true;
        return update(clicked, key.isDown());
    }

    boolean update(boolean clicked, boolean held) {
        boolean first = clicked && !down;
        down = held;
        return first;
    }

    public void reset() {
        down = false;
    }
}
