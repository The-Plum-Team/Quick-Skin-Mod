package com.quickskin.mod.platform;

/**
 * What a listener of a hook that can stop the game's own handling answers. The first listener
 * that does not {@link #pass()} decides and the ones after it are not asked. Whether the game's
 * handling is then skipped is the loader project's rule for that hook, kept as it was on each
 * loader: some skip it for either interruption, some only for {@link #interruptFalse()}.
 */
public enum HookResult {
    PASS,
    INTERRUPT_TRUE,
    INTERRUPT_FALSE;

    public static HookResult pass() {
        return PASS;
    }

    public static HookResult interruptTrue() {
        return INTERRUPT_TRUE;
    }

    public static HookResult interruptFalse() {
        return INTERRUPT_FALSE;
    }

    /** Whether a listener decided, so the listeners after it are not asked. */
    public boolean interruptsFurtherEvaluation() {
        return this != PASS;
    }

    public boolean isPresent() {
        return this != PASS;
    }

    public boolean isFalse() {
        return this == INTERRUPT_FALSE;
    }
}
