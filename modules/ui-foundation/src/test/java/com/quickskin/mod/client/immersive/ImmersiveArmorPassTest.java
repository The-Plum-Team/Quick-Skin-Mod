package com.quickskin.mod.client.immersive;

import org.junit.jupiter.api.Test;

import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class ImmersiveArmorPassTest {
    @Test
    void theShadowDrawCannotReplaceThePlayerOrTheFloorUnderTheMouse() {
        // Iris may submit the local player for shadows after the camera already saw them.
        assertTrue(ImmersiveMode.tracksArmor(true, true, () -> false));
        assertFalse(ImmersiveMode.tracksArmor(true, true, () -> true));
        assertTrue(ImmersiveMode.tracksArmor(true, true, () -> false));
    }

    @Test
    void otherDrawsDoNotQueryTheShaderMod() {
        BooleanSupplier unexpected = () -> fail("No armour picking outside the menu's world draw");
        assertFalse(ImmersiveMode.tracksArmor(false, true, unexpected));
        assertFalse(ImmersiveMode.tracksArmor(true, false, unexpected));
        assertFalse(ImmersiveMode.tracksArmor(false, false, unexpected));
    }
}
