package com.quickskin.mod.config;

import com.quickskin.mod.config.AccountWardrobe.Choice;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AccountWardrobeTest {
    private static final String ACCOUNT = AccountSkinPreferences.key(new UUID(0, 1), "Alice");
    private static final Choice CHEST = new Choice(9, "minecraft:diamond_chestplate");

    @Test
    void keepsCopiesSeparateAndDoesNotSaveAnUnconfirmedEdit() {
        var wardrobe = new AccountWardrobe();
        var draft = new HashMap<>(Map.of("chest", CHEST, "curios/ring/0", new Choice(4, "test:ring"),
                "curios/ring/1", new Choice(6, "test:ring")));
        wardrobe.put(ACCOUNT, draft);
        draft.clear();
        assertEquals(4, wardrobe.get(ACCOUNT).get("curios/ring/0").index());
        assertEquals(6, wardrobe.get(ACCOUNT).get("curios/ring/1").index());
        assertEquals(CHEST, wardrobe.get(ACCOUNT).get("chest"));
        assertTrue(wardrobe.get(AccountSkinPreferences.key(new UUID(0, 2), "Alice")).isEmpty());
        wardrobe.put(ACCOUNT, draft);
        assertTrue(wardrobe.get(ACCOUNT).isEmpty());
    }

    @Test
    void filtersInvalidReferencesAndRejectsEquipmentIndices() {
        var wardrobe = new AccountWardrobe();
        wardrobe.put(ACCOUNT, Map.of("chest", CHEST, "feet", new Choice(36, "test:boots"),
                "legs", new Choice(-1, "test:pants"), "head", new Choice(3, "invalid"),
                "curios/necklace/-1", CHEST, "mainhand", CHEST));
        assertEquals(Map.of("chest", CHEST), wardrobe.get(ACCOUNT));
        wardrobe.put("bad account", Map.of("chest", CHEST));
        assertTrue(wardrobe.get("bad account").isEmpty());
    }

    @Test
    void loadsOldAndMalformedConfigurationWithoutInventingEquipment() {
        assertTrue(ClientConfig.parse("{}").accountWardrobe.get(ACCOUNT).isEmpty());
        assertTrue(ClientConfig.parse("{\"accountWardrobe\":null}").accountWardrobe.get(ACCOUNT).isEmpty());
        String json = "{\"accountWardrobe\":{\"accounts\":{\"" + ACCOUNT + "\":{"
                + "\"chest\":{\"index\":9,\"item\":\"minecraft:diamond_chestplate\"},\"head\":null}}}}";
        assertEquals(Map.of("chest", CHEST), ClientConfig.parse(json).accountWardrobe.get(ACCOUNT));
    }
}
