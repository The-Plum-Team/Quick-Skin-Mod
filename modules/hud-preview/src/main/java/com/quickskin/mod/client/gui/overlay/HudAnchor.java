package com.quickskin.mod.client.gui.overlay;

/** The renderer takes the horizontal centre and the feet, just like the drag hitbox. */
record HudAnchor(int x, int feet) {
    static HudAnchor place(String corner, int width, int height, float scale) {
        boolean left = "TOP_LEFT".equals(corner) || "BOTTOM_LEFT".equals(corner);
        boolean top = "TOP_LEFT".equals(corner) || "TOP_RIGHT".equals(corner);
        int inset = Math.min(width / 2, 10 + Math.round(0.6f * scale));
        return new HudAnchor(left ? inset : width - inset,
                top ? Math.min(height - 10, 10 + Math.round(2 * scale)) : height - 10);
    }
}
