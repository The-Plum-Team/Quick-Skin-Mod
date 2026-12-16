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
    void footerCentersTextBetweenSlotsAndFrameAndReservesSpaceForPaging() {
        for (int count : new int[]{5, 12, 20, 21, 41}) {
            var layout = WardrobeLayout.at(410, 186, 640, 360, count, 0, true);
            int afterSlots = layout.center((layout.rows() - 1) * 4) + 11;
            int beforeFrame = layout.y() + layout.height() - 2;
            int textY = layout.footerTextY(9);
            assertEquals(textY - afterSlots, beforeFrame - textY - 9);
            assertEquals(layout.grid() + 4, layout.titleX() - layout.titleWidth() / 2);
            if (count <= 20) assertEquals(layout.grid() + layout.width() / 2, layout.titleX());
            else {
                assertTrue(layout.titleWidth() >= 53); // Chestplate in the default font
                assertTrue(layout.titleX() + layout.titleWidth() / 2 < layout.previousX() - 3);
            }
        }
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
