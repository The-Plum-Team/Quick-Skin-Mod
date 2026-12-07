package com.quickskin.mod.client.sync;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * One skin, cape or CPM model of the cloud library, or of the local library as the cloud sees
 * it: its content id and the choices that travel with it. A skin also carries the cape and the
 * elytra it puts on ({@code null} when it keeps what the player wears; an empty elytra means
 * the skin's cape). {@code rev} is the cloud's revision of the entry (0 for a local one) and
 * {@code deleted} marks a cloud tombstone.
 */
public record LibraryEntry(
        String kind,
        String id,
        String name,
        String model,
        boolean favorite,
        boolean deleted,
        long rev,
        String cape,
        String elytra
) {
    public static final String SKIN = "skin";
    public static final String CAPE = "cape";
    public static final String MODEL = "model";
    public static final int MAX_NAME_LENGTH = 64;
    /** The longest cape or elytra choice the cloud keeps. */
    public static final int MAX_CHOICE_LENGTH = 128;
    private static final Pattern CONTENT_ID = Pattern.compile("sha256-[0-9a-f]{64}");

    public LibraryEntry(String kind, String id, String name, String model, boolean favorite,
                        boolean deleted, long rev) {
        this(kind, id, name, model, favorite, deleted, rev, null, null);
    }

    public LibraryEntry {
        if (!SKIN.equals(kind) && !CAPE.equals(kind) && !MODEL.equals(kind)) {
            throw new IllegalArgumentException("kind");
        }
        if (id == null || !CONTENT_ID.matcher(id).matches()) throw new IllegalArgumentException("id");
        if (!deleted && !isValidName(name)) throw new IllegalArgumentException("name");
        if (CAPE.equals(kind)) {
            model = null;
            favorite = false;
        } else if (MODEL.equals(kind)) {
            model = null;
        } else if (!deleted) {
            model = normalizeModel(model);
        }
        if (!SKIN.equals(kind) || deleted) {
            cape = null;
            elytra = null;
        } else {
            cape = validChoice(cape);
            elytra = validChoice(elytra);
        }
        if (rev < 0) throw new IllegalArgumentException("rev");
    }

    public static LibraryEntry skin(String id, String name, String model, boolean favorite,
                                    String cape, String elytra) {
        return new LibraryEntry(SKIN, id, name, model, favorite, false, 0L, cape, elytra);
    }

    /** A cape or elytra choice the cloud accepts, or null (none). */
    public static String validChoice(String choice) {
        if (choice == null || choice.length() > MAX_CHOICE_LENGTH) return null;
        for (int i = 0; i < choice.length(); i++) {
            if (Character.isISOControl(choice.charAt(i))) return null;
        }
        return choice;
    }

    public static LibraryEntry local(String kind, String id, String name, String model, boolean favorite) {
        return new LibraryEntry(kind, id, name, model, favorite, false, 0L);
    }

    public static LibraryEntry tombstone(String kind, String id, long rev) {
        return new LibraryEntry(kind, id, null, null, false, true, rev);
    }

    /** The key of the entry in both libraries: one id may be a skin and a cape at once. */
    public String key() {
        return key(kind, id);
    }

    public static String key(String kind, String id) {
        return kind + ":" + id;
    }

    /** Whether name, model and favourite are the same, whatever the revisions. */
    public boolean sameChoices(LibraryEntry other) {
        return other != null && deleted == other.deleted && favorite == other.favorite
                && Objects.equals(name, other.name) && Objects.equals(model, other.model)
                && Objects.equals(cape, other.cape) && Objects.equals(elytra, other.elytra);
    }

    public LibraryEntry withRev(long newRev) {
        return new LibraryEntry(kind, id, name, model, favorite, deleted, newRev, cape, elytra);
    }

    public static boolean isValidName(String name) {
        if (name == null || name.isEmpty() || name.length() > MAX_NAME_LENGTH) return false;
        if (!name.equals(name.trim())) return false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isISOControl(c) || "<>:\"/\\|?*".indexOf(c) >= 0) return false;
        }
        return true;
    }

    /** A local file name fitted to what the cloud accepts, or a fallback. */
    public static String fitName(String name, String fallback) {
        if (name == null) return fallback;
        StringBuilder fitted = new StringBuilder();
        for (int i = 0; i < name.length() && fitted.length() < MAX_NAME_LENGTH; i++) {
            char c = name.charAt(i);
            fitted.append(Character.isISOControl(c) || "<>:\"/\\|?*".indexOf(c) >= 0 ? '_' : c);
        }
        String trimmed = fitted.toString().trim();
        return trimmed.isEmpty() || ".".equals(trimmed) || "..".equals(trimmed) ? fallback : trimmed;
    }

    private static String normalizeModel(String model) {
        String lower = model == null ? "auto" : model.toLowerCase(Locale.ROOT);
        return "classic".equals(lower) || "slim".equals(lower) ? lower : "auto";
    }
}
