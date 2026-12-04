package com.quickskin.mod.platform;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * One point of the game Quick Skin listens to. Quick Skin's code registers listeners; the loader
 * project calls them, in the order they were registered, from the loader's own event for that
 * point (the server and client hook lists).
 */
public final class Hook<L> {
    private final List<L> listeners = new CopyOnWriteArrayList<>();

    public void register(L listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public List<L> listeners() {
        return listeners;
    }
}
