package com.quickskin.mod.client;

import com.google.gson.JsonParser;
import com.quickskin.mod.common.data.KnownCapes;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KnownCapeLanguageTest {
    @Test
    void allBuiltInsHaveNamesAndDescriptionsInTheBundledLanguages() throws Exception {
        for (String locale : List.of("en_us", "es_es", "es_mx")) {
            try (var stream = getClass().getResourceAsStream("/assets/quickskin/lang/" + locale + ".json")) {
                assertNotNull(stream);
                var keys = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                for (KnownCapes cape : KnownCapes.values()) {
                    String id = cape == KnownCapes.NONE ? "none" : cape.getId();
                    String prefix = "quickskin.cape.builtin." + id + ".";
                    for (String field : List.of("name", "description")) {
                        assertTrue(keys.has(prefix + field), locale + " " + prefix + field);
                        assertFalse(keys.get(prefix + field).getAsString().isBlank(), prefix + field);
                    }
                }
            }
        }
    }
}
