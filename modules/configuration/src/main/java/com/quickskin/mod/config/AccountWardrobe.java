package com.quickskin.mod.config;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Only references to carried items. No item data from disk is ever equipped or rendered. */
public final class AccountWardrobe {
    private static final Pattern SLOT = Pattern.compile("head|chest|legs|feet|curios/[a-z0-9_.-]{1,64}/[0-9]{1,4}");
    private static final Pattern ITEM = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private Map<String, Map<String, Choice>> accounts = new LinkedHashMap<>();

    public record Choice(int index, String item) {
        boolean valid() {
            return index >= 0 && index < 36 && item != null && item.length() <= 256 && ITEM.matcher(item).matches();
        }
    }

    public Map<String, Choice> get(String account) {
        return accounts.getOrDefault(account, Map.of());
    }

    public void put(String account, Map<String, Choice> choices) {
        if (!AccountSkinPreferences.isKey(account)) return;
        Map<String, Choice> clean = new LinkedHashMap<>();
        if (choices != null) {
            for (var entry : choices.entrySet()) {
                if (clean.size() >= 256) break;
                String slot = entry.getKey();
                Choice choice = entry.getValue();
                if (slot != null && SLOT.matcher(slot).matches() && choice != null && choice.valid()) {
                    clean.put(slot, choice);
                }
            }
        }
        accounts.remove(account);
        if (clean.isEmpty()) return;
        while (accounts.size() >= 128) accounts.remove(accounts.keySet().iterator().next());
        accounts.put(account, java.util.Collections.unmodifiableMap(clean));
    }

    void normalize() {
        var old = accounts;
        accounts = new LinkedHashMap<>();
        if (old != null) old.forEach(this::put);
    }
}
