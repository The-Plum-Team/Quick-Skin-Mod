package com.quickskin.mod.e2e;

import java.awt.image.BufferedImage;

/** Builds and checks the classic skin for first- and third-person transparency evidence. */
public final class SkinTransparencyFixture {

    private static final int PALM_U = 48;
    private static final int PALM_V = 16;

    private SkinTransparencyFixture() {}

    private static void requireClassic(BufferedImage image) {
        if (image.getWidth() != 64 || image.getHeight() != 64) {
            throw new IllegalArgumentException("the transparency fixture requires a 64x64 classic skin");
        }
    }

    /** Alpha-only changes shared with the server policy skin. */
    public static void apply(BufferedImage image) {
        requireClassic(image);
        setAlpha(image, 34, 23, 4, 6, 0); // torso back window
        setAlpha(image, 40, 20, 16, 11, 128); // all four right sleeve faces, above the hand row
        setAlpha(image, 44, 16, 4, 4, 128); // right shoulder
        setAlpha(image, 32, 52, 16, 11, 128); // all four left sleeve faces, above the hand row
        setAlpha(image, 36, 48, 4, 4, 128); // left shoulder
        // An opaque outer sleeve would conceal the base layer this fixture is testing.
        setAlpha(image, 40, 32, 16, 16, 0);
        setAlpha(image, 48, 48, 16, 16, 0);
    }

    // Both colours survive the darker lighting on the back of the hand from 1.21.9.
    private static int palmRgb(int u, int v) {
        return ((u + v) & 1) == 0 ? 0xFF00FF : 0xFFFF00;
    }

    /** Colour only the 4x4 end face. Preserve the source alpha and the brown side rows. */
    public static void markRightPalm(BufferedImage image) {
        requireClassic(image);
        for (int v = PALM_V; v < PALM_V + 4; v++) {
            for (int u = PALM_U; u < PALM_U + 4; u++) {
                image.setRGB(u, v, (image.getRGB(u, v) & 0xFF000000) | palmRgb(u, v));
            }
        }
    }

    /** Check the registered colours and opacity without drawing the marker again. */
    public static String rightPalmMismatch(BufferedImage image) {
        requireClassic(image);
        for (int v = PALM_V; v < PALM_V + 4; v++) {
            for (int u = PALM_U; u < PALM_U + 4; u++) {
                int expected = 0xFF000000 | palmRgb(u, v);
                int actual = image.getRGB(u, v);
                if (actual != expected) {
                    return "right palm (" + u + "," + v + ")=" + Integer.toHexString(actual)
                            + " expected " + Integer.toHexString(expected);
                }
            }
        }
        return null;
    }

    /**
     * The centre of the right palm in the fixed 1920x1080 first-person capture. Count sustained
     * runs of the two marker colours, allowing for lighting and the translucent plaid in front.
     * Colour totals alone would also accept solid halves or a few lines of alternating noise.
     */
    public static String visiblePalmMismatch(BufferedImage frame) {
        if (frame.getWidth() != 1920 || frame.getHeight() != 1080) {
            return "expected the full 1920x1080 first-person capture";
        }
        int magenta = 0, yellow = 0, rows = 0;
        for (int y = 810; y < 913; y++) {
            int previous = 0, run = 0, lastSquare = 0, squares = 0;
            for (int x = 1422; x < 1584; x++) {
                int rgb = frame.getRGB(x, y);
                int r = (rgb >> 16) & 255, g = (rgb >> 8) & 255, b = rgb & 255;
                int colour = 0;
                if (Math.min(r, b) > g + 30 && Math.abs(r - b) < 20) {
                    colour = 1;
                    magenta++;
                } else if (Math.min(r, g) > b + 30 && Math.abs(r - g) < 14) {
                    colour = 2;
                    yellow++;
                }
                run = colour == previous ? run + 1 : 1;
                previous = colour;
                if (run == 7 && colour != 0 && colour != lastSquare) {
                    squares++;
                    lastSquare = colour;
                }
            }
            if (squares >= 4) rows++;
        }
        int area = (1584 - 1422) * (913 - 810);
        if (5 * Math.min(magenta, yellow) <= area || rows < 20) {
            return "right palm checkerboard missing through the sleeve: magenta=" + magenta
                    + ", yellow=" + yellow + ", alternating rows=" + rows;
        }
        return null;
    }

    /** Checks every arm texel in the registered image, without repairing or reapplying the fixture. */
    public static String armAlphaMismatch(BufferedImage image) {
        if (image.getWidth() != 64 || image.getHeight() != 64) {
            return "arm alpha evidence requires a 64x64 classic skin";
        }
        String mismatch = armAlphaMismatch(image, 40, 16, 40, 32);
        return mismatch != null ? mismatch : armAlphaMismatch(image, 32, 48, 48, 48);
    }

    /**
     * Our ordinary fixtures have no Ears eraser. Ears keeps their RGB and makes only the
     * base model faces opaque. Check the stored image against the renderer independently of
     * the production bridge, including the empty corners used for extra Ears geometry.
     */
    public static String presentationMismatch(BufferedImage source, BufferedImage shown, boolean ears) {
        if (source == null || shown == null || source.getWidth() != 64 || source.getHeight() != 64
                || shown.getWidth() != 64 || shown.getHeight() != 64) {
            return "expected both the stored and displayed 64x64 skin";
        }
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                int expected = source.getRGB(x, y);
                if (ears && bodyFace(x, y)) expected |= 0xFF000000;
                int actual = shown.getRGB(x, y);
                if (actual != expected) {
                    return "displayed pixel (" + x + "," + y + ")=" + Integer.toHexString(actual)
                            + " expected " + Integer.toHexString(expected);
                }
            }
        }
        return null;
    }

    private static boolean bodyFace(int x, int y) {
        if (y < 8) return x >= 8 && x < 24;
        if (y < 16) return x < 32;
        if (y < 20) return (x >= 4 && x < 12) || (x >= 20 && x < 36) || (x >= 44 && x < 52);
        if (y < 32) return x < 56;
        if (y < 48) return false;
        if (y < 52) return (x >= 20 && x < 28) || (x >= 36 && x < 44);
        return x >= 16 && x < 48;
    }

    private static String armAlphaMismatch(BufferedImage image, int u, int v, int overlayU, int overlayV) {
        String mismatch = alphaMismatch(image, u, v + 4, 16, 11, 128);
        if (mismatch == null) mismatch = alphaMismatch(image, u, v + 15, 16, 1, 255);
        if (mismatch == null) mismatch = alphaMismatch(image, u + 4, v, 4, 4, 128);
        if (mismatch == null) mismatch = alphaMismatch(image, u + 8, v, 4, 4, 255);
        if (mismatch == null) mismatch = alphaMismatch(image, overlayU, overlayV, 16, 16, 0);
        return mismatch;
    }

    private static String alphaMismatch(BufferedImage image, int x, int y, int width, int height, int expected) {
        for (int row = y; row < y + height; row++) {
            for (int column = x; column < x + width; column++) {
                int actual = image.getRGB(column, row) >>> 24;
                if (actual != expected) {
                    return "(" + column + "," + row + ") alpha " + actual + " expected " + expected;
                }
            }
        }
        return null;
    }

    private static void setAlpha(BufferedImage image, int x, int y, int width, int height, int alpha) {
        for (int row = y; row < y + height; row++) {
            for (int column = x; column < x + width; column++) {
                image.setRGB(column, row, (alpha << 24) | (image.getRGB(column, row) & 0xFFFFFF));
            }
        }
    }
}
