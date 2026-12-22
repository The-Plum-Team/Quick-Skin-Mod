package com.quickskin.mod.client.gui.panel;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ActionButtonsLayoutTest {
    @Test
    void listsClearBothTheLayerButtonAndTheInsetPoseButton() {
        var layout = new ActionButtonsPanel.Layout(210, 390, 80, 32, 38, 250, 250, 140, 32);
        assertEquals(404, layout.middleRightX());
        assertEquals(144, layout.thirdY());
        assertEquals(176, layout.bottomY());

        // The poses list fits exactly to the right of the layers button.
        assertEquals(432, layout.popupX(70, 506, 4));
        // With one pixel less it opens to the left of the pose button.
        assertEquals(316, layout.popupX(70, 505, 4));
        assertEquals(263, layout.popupX(122, 490, 5));
    }
}
