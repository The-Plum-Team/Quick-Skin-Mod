package com.quickskin.mod.client.gui.overlay;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class HudAnchorTest {
    @Test void positionsTheWholeModelInsideEveryCorner() {
        assertEquals(new HudAnchor(40, 110), HudAnchor.place("TOP_LEFT", 400, 250, 50));
        assertEquals(new HudAnchor(360, 110), HudAnchor.place("TOP_RIGHT", 400, 250, 50));
        assertEquals(new HudAnchor(40, 240), HudAnchor.place("BOTTOM_LEFT", 400, 250, 50));
        var fallback = new HudAnchor(360, 240);
        assertEquals(fallback, HudAnchor.place("BOTTOM_RIGHT", 400, 250, 50));
        assertEquals(fallback, HudAnchor.place("other", 400, 250, 50));
        assertEquals(fallback, HudAnchor.place(null, 400, 250, 50));
    }
}
