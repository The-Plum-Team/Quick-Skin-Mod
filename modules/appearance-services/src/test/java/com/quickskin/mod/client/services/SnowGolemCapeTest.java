package com.quickskin.mod.client.services;

import com.quickskin.mod.common.data.KnownCapes;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SnowGolemCapeTest {
    @Test
    void snowGolemNeedsItsOwnTextureAndLeavesSnowmanAlone() {
        KnownCapes cape = KnownCapes.getById("snow_golem");
        assertSame(KnownCapes.SNOW_GOLEM, cape);
        assertEquals(KnownCapes.Category.NEW, cape.category());
        assertFalse(cape.available(candidate -> false));
        assertTrue(cape.available(candidate -> candidate.getTextureLocation().toString()
                .equals("quickskin:textures/capes/snow_golem.png")));
        assertSame(KnownCapes.SNOWMAN, KnownCapes.getById("snowman"));
        assertTrue(KnownCapes.SNOWMAN.available(candidate -> false));
        assertTrue(KnownCapes.AURORA.available(candidate -> false));
    }
}
