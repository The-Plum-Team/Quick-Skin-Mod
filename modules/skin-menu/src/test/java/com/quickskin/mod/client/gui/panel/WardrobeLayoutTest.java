package com.quickskin.mod.client.gui.panel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WardrobeLayoutTest {
    @Test
    void noEmptyColumnUntilSelectionAndBothPanelsStayCentered() {
        var closed = WardrobeLayout.at(410, 186, 640, 360, 4, 0, false);
        assertEquals(1, closed.columns());
        assertEquals(417, closed.grid());
        assertEquals(186, closed.y() + closed.height() / 2);
        assertFalse(closed.list(423, 186));
        assertEquals(1, closed.hit(432, 174));
        var open = WardrobeLayout.at(410, 186, 640, 360, 4, 0, true);
        assertEquals(32, open.grid() - closed.grid());
        assertEquals(186, open.itemY(2));
        assertTrue(open.list(430, 186));
        assertEquals(-1, open.hit(430, 186));
    }

    @Test
    void everyMergedSlotHasOneHitTargetEvenOnAPartialLastPage() {
        for (int count : new int[]{4, 5, 20, 21, 39, 40, 41, 101}) {
            for (int i = 0; i < count; i++) {
                var layout = WardrobeLayout.at(290, 90, 320, 180, count, i / 20, true);
                assertEquals(i, layout.hit(layout.x(i % 20), layout.center(i % 20)));
                assertTrue(layout.grid() + layout.width() <= 320);
                assertTrue(layout.left() >= 0);
                assertFalse(layout.slots(278, 90));
                assertEquals((count + 19) / 20, layout.pages());
            }
        }
        var last = WardrobeLayout.at(410, 186, 640, 360, 21, 1, true);
        assertEquals(-1, last.hit(last.x(1), last.center(1)));
    }
}
