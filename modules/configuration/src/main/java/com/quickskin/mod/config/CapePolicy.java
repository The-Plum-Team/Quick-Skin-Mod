package com.quickskin.mod.config;

/** The same limits apply to uploaded frames and the bundled cape catalog. */
public record CapePolicy(boolean hd, boolean animated) {
    public static final CapePolicy UNLIMITED = new CapePolicy(true, true);

    public boolean permits(String id, int width, boolean animation) {
        return (hd || width <= 64 && !"known:cubed".equalsIgnoreCase(id))
                && (animated || !animation && !"known:rickroll".equalsIgnoreCase(id));
    }

    public String filterBuiltIn(String id) {
        return permits(id, 0, false) ? id : "";
    }
}
