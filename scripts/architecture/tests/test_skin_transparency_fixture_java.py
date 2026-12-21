"""Exercise the shipped alpha fixture against the real skin UVs without launching Minecraft."""
from __future__ import annotations

import os
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
HARNESS = ROOT / "common/src/e2e"


class SkinTransparencyFixtureJavaTest(unittest.TestCase):
    def test_both_camera_faces_are_translucent_and_hands_stay_opaque(self):
        suffix = ".exe" if os.name == "nt" else ""
        jdk = os.environ.get("JAVA_HOME")
        javac = str(Path(jdk) / "bin" / ("javac" + suffix)) if jdk else "javac"
        java = str(Path(jdk) / "bin" / ("java" + suffix)) if jdk else "java"
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            runner = root / "FixtureCanary.java"
            runner.write_text('''import com.quickskin.mod.e2e.SkinTransparencyFixture;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

public final class FixtureCanary {
    static final boolean[][] edited = new boolean[64][64];
    static boolean checkRegisteredAlpha;
    static int rejectedMutations;
    static void alpha(BufferedImage image, int x, int y, int expected) {
        int actual = image.getRGB(x, y) >>> 24;
        if (actual != expected) throw new AssertionError(x + "," + y + ": alpha " + actual + " != " + expected);
        edited[y][x] = true;
        if (checkRegisteredAlpha) {
            int before = image.getRGB(x, y);
            int wrongAlpha = expected == 255 ? 128 : 255;
            image.setRGB(x, y, (wrongAlpha << 24) | (before & 0xFFFFFF));
            String mismatch = SkinTransparencyFixture.armAlphaMismatch(image);
            if (mismatch == null || !mismatch.contains("(" + x + "," + y + ")")) {
                throw new AssertionError("registered arm corruption not identified at " + x + "," + y);
            }
            if ((image.getRGB(x, y) >>> 24) != wrongAlpha) throw new AssertionError("validator repaired input");
            image.setRGB(x, y, before);
            rejectedMutations++;
        }
    }
    static void arm(BufferedImage image, int u, int v, int overlayU, int overlayV) {
        // Classic geometry has four 4x12 side faces and two 4x4 caps. This skin's
        // brown hand occupies the last row of each side plus the bottom cap.
        for (int face = 0; face < 4; face++) {
            for (int row = 0; row < 12; row++) {
                for (int column = 0; column < 4; column++) {
                    alpha(image, u + face * 4 + column, v + 4 + row, row == 11 ? 255 : 128);
                }
            }
        }
        for (int row = 0; row < 4; row++) {
            for (int column = 0; column < 4; column++) {
                alpha(image, u + 4 + column, v + row, 128); // shoulder
                alpha(image, u + 8 + column, v + row, 255); // palm
            }
        }
        for (int row = 0; row < 16; row++) {
            for (int column = 0; column < 16; column++) alpha(image, overlayU + column, overlayV + row, 0);
        }
    }
    static void palm(BufferedImage image) {
        int[] original = image.getRGB(0, 0, 64, 64, null, 0, 64);
        SkinTransparencyFixture.markRightPalm(image);
        if (SkinTransparencyFixture.rightPalmMismatch(image) != null)
            throw new AssertionError("valid palm rejected");
        for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
            int actual = image.getRGB(x, y);
            if (x < 48 || x > 51 || y < 16 || y > 19) {
                if (original[y * 64 + x] != actual)
                    throw new AssertionError("marker changed a pixel outside the palm");
                continue;
            }
            int expected = (x % 2 == y % 2) ? 0xffff00ff : 0xffffff00;
            if (actual != expected) throw new AssertionError("wrong checker colour at " + x + "," + y);
            for (int bit : new int[] {1, 0x80000000}) {
                image.setRGB(x, y, actual ^ bit);
                String error = SkinTransparencyFixture.rightPalmMismatch(image);
                if (error == null || !error.contains("(" + x + "," + y + ")"))
                    throw new AssertionError("missed palm mutation at " + x + "," + y);
                if (image.getRGB(x, y) != (actual ^ bit)) throw new AssertionError("validator repaired palm");
                image.setRGB(x, y, actual);
            }
        }
        // Colouring the test palm must not repair an accidentally transparent source hand.
        image.setRGB(48, 16, 0x40000000);
        SkinTransparencyFixture.markRightPalm(image);
        if (image.getRGB(48, 16) != 0x40ff00ff) throw new AssertionError("marker changed alpha");
    }

    static void ears(BufferedImage source) {
        BufferedImage shown = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        shown.setRGB(0, 0, 64, 64, source.getRGB(0, 0, 64, 64, null, 0, 64), 0, 64);
        // The plaid fixture has no Ears eraser. Make the actual body faces opaque, keeping
        // the unused corners that Ears can use as extra texture space transparent.
        int[][] faces = {{8,0,24,8}, {0,8,32,16}, {4,16,12,20}, {20,16,36,20},
                {44,16,52,20}, {0,20,56,32}, {20,48,28,52}, {36,48,44,52}, {16,52,48,64}};
        for (int[] face : faces) for (int y = face[1]; y < face[3]; y++) {
            for (int x = face[0]; x < face[2]; x++) shown.setRGB(x, y, source.getRGB(x, y) | 0xff000000);
        }
        String error = SkinTransparencyFixture.presentationMismatch(source, shown, true);
        if (error != null) throw new AssertionError(error);
        if (SkinTransparencyFixture.presentationMismatch(source, source, false) != null)
            throw new AssertionError("unchanged ordinary skin rejected");
        if (SkinTransparencyFixture.presentationMismatch(source, shown, false) == null)
            throw new AssertionError("opaque body accepted without Ears");
        if (SkinTransparencyFixture.presentationMismatch(source, source, true) == null)
            throw new AssertionError("translucent body accepted with Ears");
        // Test a lost RGB value, a translucent sleeve, a filled unused corner and a lost overlay.
        for (int[] point : new int[][] {{35,24,1}, {53,25,0x80000000}, {0,0,0xff000000}, {41,34,0xff000000}}) {
            int x = point[0], y = point[1], original = shown.getRGB(x, y);
            shown.setRGB(x, y, original ^ point[2]);
            String mismatch = SkinTransparencyFixture.presentationMismatch(source, shown, true);
            if (mismatch == null || !mismatch.contains("(" + x + "," + y + ")"))
                throw new AssertionError("Ears pixel corruption not detected at " + x + "," + y);
            shown.setRGB(x, y, original);
        }
    }

    static void renderedPalm() {
        BufferedImage frame = new BufferedImage(1920, 1080, BufferedImage.TYPE_INT_RGB);
        if (SkinTransparencyFixture.visiblePalmMismatch(frame) == null)
            throw new AssertionError("an opaque sleeve passed");
        for (int stripe : new int[] {40, 80, 2}) {
            // The dark colours stand in for the shaded palm. Two solid halves and fine
            // noise contain both colours in equal measure but do not show the four checks.
            for (int y = 810; y < 913; y++) {
                for (int x = 1422; x < 1584; x++) {
                    int square = (x - 1422) / stripe + (y - 810) / 30;
                    frame.setRGB(x, y, (square & 1) == 0 ? 0x722972 : 0x838323);
                }
            }
            boolean visible = SkinTransparencyFixture.visiblePalmMismatch(frame) == null;
            if (visible != (stripe == 40)) throw new AssertionError("stripe width " + stripe);
        }
        if (SkinTransparencyFixture.visiblePalmMismatch(new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB)) == null)
            throw new AssertionError("a texture was accepted as the captured frame");
    }

    public static void main(String[] args) throws Exception {
        renderedPalm();
        BufferedImage image = ImageIO.read(new File(args[0]));
        int[] before = image.getRGB(0, 0, 64, 64, null, 0, 64);
        SkinTransparencyFixture.apply(image);
        ears(image);
        if (SkinTransparencyFixture.armAlphaMismatch(image) != null) throw new AssertionError("valid arms rejected");
        checkRegisteredAlpha = true;
        arm(image, 40, 16, 40, 32);
        arm(image, 32, 48, 48, 48);
        checkRegisteredAlpha = false;
        if (rejectedMutations != 960) throw new AssertionError("incomplete registered-UV mutation coverage");
        if (SkinTransparencyFixture.armAlphaMismatch(image) != null) throw new AssertionError("restored arms rejected");
        for (int y = 23; y < 29; y++) for (int x = 34; x < 38; x++) alpha(image, x, y, 0);
        for (int y = 0; y < 64; y++) {
            for (int x = 0; x < 64; x++) {
                int original = before[y * 64 + x];
                int actual = image.getRGB(x, y);
                if ((original & 0xFFFFFF) != (actual & 0xFFFFFF)) throw new AssertionError("RGB changed");
                if (!edited[y][x] && original != actual) throw new AssertionError("unrelated skin pixel changed");
            }
        }
        try {
            SkinTransparencyFixture.apply(new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB));
            throw new AssertionError("legacy UVs accepted as classic");
        } catch (IllegalArgumentException expected) {}
        if (SkinTransparencyFixture.armAlphaMismatch(new BufferedImage(64, 32, BufferedImage.TYPE_INT_ARGB)) == null) {
            throw new AssertionError("registered legacy UVs accepted as classic");
        }
        if (SkinTransparencyFixture.armAlphaMismatch(new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB)) == null) {
            throw new AssertionError("registered HD UVs accepted as classic");
        }
        palm(image);
        System.out.println("transparency fixture canaries passed");
    }
}
''', encoding="utf-8")
            compiled = subprocess.run([
                javac, "--release", "17", "-d", str(root / "classes"), str(runner),
                str(HARNESS / "java/com/quickskin/mod/e2e/SkinTransparencyFixture.java"),
            ], capture_output=True, text=True, timeout=60)
            self.assertEqual(0, compiled.returncode, compiled.stdout + compiled.stderr)
            result = subprocess.run([
                java, "-Djava.awt.headless=true", "-cp", str(root / "classes"), "FixtureCanary",
                str(HARNESS / "resources/qs_e2e_test_skin.png"),
            ], capture_output=True, text=True, timeout=30)
            self.assertEqual(0, result.returncode, result.stdout + result.stderr)
            self.assertIn("transparency fixture canaries passed", result.stdout)

    def test_runtime_checks_registered_bytes_before_reporting_opacity(self):
        source = (HARNESS / "java/com/quickskin/mod/e2e/scenario/SkinFidelitySteps.java").read_text()
        first_person = source.split('Step.of("base_layer_transparency_first_person")', 1)[1]
        first_person = first_person.split('Step.of("transparency_disabled")', 1)[0]
        self.assertIn("BufferedImage decoded = decodeFull(transparentSkinHash)", first_person)
        self.assertIn("SkinTransparencyFixture.armAlphaMismatch(decoded)", first_person)
        self.assertIn("SkinTransparencyFixture.rightPalmMismatch(decoded)", first_person)
        self.assertIn('Step.Result.fail("first-person arm " + armMismatch)', first_person)
        self.assertNotIn("SkinTransparencyFixture.apply(", first_person)
        self.assertNotIn("SkinTransparencyFixture.markRightPalm(", first_person)
        self.assertNotIn("arm mixin renders", first_person)
        self.assertIn("FullScenario.readShot(handShot)", first_person)
        self.assertIn("SkinTransparencyFixture.visiblePalmMismatch(", first_person)
        self.assertIn("if (cpmHandMismatch != null)", first_person)


if __name__ == "__main__":
    unittest.main()
