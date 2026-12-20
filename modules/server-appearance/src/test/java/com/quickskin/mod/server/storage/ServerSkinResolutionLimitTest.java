package com.quickskin.mod.server.storage;

import com.quickskin.mod.common.data.ContentAliases;
import com.quickskin.mod.config.CapePolicy;
import com.quickskin.mod.networking.TextureTransferLimits;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Skin width and cape limits are independent, including for shared content. */
class ServerSkinResolutionLimitTest {
    @TempDir
    Path directory;

    private final ServerTextureCache textures = ServerTextureCache.getInstance();

    @AfterEach
    void release() {
        textures.clear();
        textures.configureMaxSkinResolution(0);
        textures.configureCapes(CapePolicy.UNLIMITED);
        textures.configureUploadLimit(TextureTransferLimits.DEFAULT_SERVER_UPLOAD_BYTES);
    }

    @Test
    void aSkinWiderThanTheLimitIsRefusedAndOneWithinItIsKept() throws IOException {
        assertEquals(64, textures.configureMaxSkinResolution(64));
        textures.init(directory.resolve("world"));
        byte[] hd = noise(128, 128);
        byte[] standard = noise(64, 64);
        assertNull(textures.prepareTexture(ContentAliases.forBytes(hd).sha256(), UUID.randomUUID(), "skin", hd));
        assertTrue(textures.storeTexture(ContentAliases.forBytes(standard).sha1(), UUID.randomUUID(), "skin", standard));
    }

    @Test
    void capeLimitsApplyToBothAliasesAndDoNotDeleteStoredCapes() throws IOException {
        var world = directory.resolve("world");
        var owner = UUID.randomUUID();
        byte[] hd = noise(128, 64);
        byte[] atlas = noise(64, 96);
        var high = ContentAliases.forBytes(hd);
        var animated = ContentAliases.forBytes(atlas);
        textures.init(world);
        assertTrue(textures.storeTexture(high.sha1(), owner, "cape", hd));
        assertTrue(textures.storeTexture(animated.sha256(), owner, "cape", atlas));
        textures.configureCapes(new CapePolicy(false, false));
        textures.init(world);
        assertNull(textures.getTexture(high.sha256()));
        assertNull(textures.getTexture(animated.sha1()));
        assertFalse(textures.isRequestable(high.sha1(), "cape"));
        assertFalse(textures.isRequestable(animated.sha256(), "cape"));
        assertFalse(textures.storeTexture(high.sha256(), owner, "cape", hd));
        assertFalse(textures.storeTexture(animated.sha1(), owner, "cape", atlas));
        assertEquals("", textures.heldTextureOrEmpty("known:RICKROLL", "local_cape:"));
        assertEquals("", textures.heldTextureOrEmpty("known:cubed", "local_cape:"));
        assertEquals("known:hero", textures.heldTextureOrEmpty("known:hero", "local_cape:"));
        byte[] standard = noise(64, 32);
        assertTrue(textures.storeTexture(ContentAliases.forBytes(standard).sha1(), owner, "cape", standard));
        textures.configureCapes(CapePolicy.UNLIMITED);
        textures.init(world);
        assertTrue(textures.isRequestable(high.sha256(), "cape"));
        assertTrue(textures.isRequestable(animated.sha1(), "cape"));
    }

    @Test
    void aBlockedCapeOwnerSurvivesRewritingASharedSkin() throws IOException {
        var world = directory.resolve("world");
        var owner = UUID.randomUUID();
        byte[] square = noise(64, 64);
        var id = ContentAliases.forBytes(square);
        textures.init(world);
        assertTrue(textures.storeTexture(id.sha256(), owner, "cape", square));
        assertTrue(textures.storeTexture(id.sha1(), owner, "skin", square));
        textures.configureCapes(new CapePolicy(true, false));
        textures.init(world);
        assertTrue(textures.isRequestable(id.sha256(), "skin"));
        assertFalse(textures.isOwnedBy(id.sha1(), owner, "cape"));
        assertTrue(textures.isRetainedOverLimit(id.sha1()));
        assertFalse(textures.tryReplaceAppearancePins(owner, "", "local_cape:" + id.sha1()));
        assertTrue(textures.storeTexture(id.sha256(), UUID.randomUUID(), "skin", square));
        textures.configureCapes(CapePolicy.UNLIMITED);
        textures.init(world);
        assertTrue(textures.isOwnedBy(id.sha1(), owner, "cape"));
    }

    @Test
    void aReuploadAsAnotherTypePreservesAnUnloadedOwnersClaim() throws IOException {
        for (String first : new String[]{"skin", "cape"}) {
            var world = directory.resolve(first);
            var original = UUID.randomUUID();
            var other = UUID.randomUUID();
            String next = first.equals("skin") ? "cape" : "skin";
            byte[] square = noise(128, 128);
            var id = ContentAliases.forBytes(square);
            textures.init(world);
            assertTrue(textures.storeTexture(id.sha1(), original, first, square));

            textures.configureMaxSkinResolution(first.equals("skin") ? 64 : 0);
            textures.configureCapes(new CapePolicy(true, first.equals("skin")));
            textures.init(world);
            assertNull(textures.getTexture(id.sha256()));
            assertTrue(textures.isRetainedOverLimit(id.sha256()));
            assertTrue(textures.storeTexture(id.sha1(), other, next, square));
            assertTrue(textures.isOwnedBy(id.sha256(), other, next));
            assertFalse(textures.isRequestable(id.sha256(), first));

            textures.configureCapes(CapePolicy.UNLIMITED);
            textures.configureMaxSkinResolution(0);
            textures.init(world);
            assertTrue(textures.isOwnedBy(id.sha1(), original, first));
            assertTrue(textures.isOwnedBy(id.sha256(), other, next));
            assertFalse(textures.isOwnedBy(id.sha1(), other, first));
        }
    }

    @Test
    void aLimitChangedWhileAnUploadWasStagedStillAppliesAtCommit() throws IOException {
        textures.init(directory.resolve("world"));
        byte[] hdCape = noise(128, 64);
        var id = ContentAliases.forBytes(hdCape);
        try (var prepared = textures.prepareTexture(id.sha256(), UUID.randomUUID(), "cape", hdCape)) {
            assertNotNull(prepared);
            textures.configureCapes(new CapePolicy(false, true));
            assertFalse(textures.storePreparedTexture(prepared));
            assertNull(textures.getTexture(id.sha256()));
        }
    }

    @Test
    void theSkinResolutionLimitDoesNotAffectCapes() throws IOException {
        textures.configureMaxSkinResolution(64);
        textures.init(directory.resolve("world"));
        byte[] hdCape = noise(128, 64);
        try (ServerTextureCache.PreparedTexture prepared = textures.prepareTexture(
                ContentAliases.forBytes(hdCape).sha256(), UUID.randomUUID(), "cape", hdCape)) {
            assertNotNull(prepared);
        }
    }

    @Test
    void withoutALimitHdSkinsAreAccepted() throws IOException {
        textures.init(directory.resolve("world"));
        byte[] hd = noise(256, 256);
        assertTrue(textures.storeTexture(ContentAliases.forBytes(hd).sha1(), UUID.randomUUID(), "skin", hd));
    }

    @Test
    void aStoredHdSkinIsKeptOnDiskButNotLoadedUntilTheLimitAllowsItAgain() throws IOException {
        Path world = directory.resolve("world");
        textures.init(world);
        byte[] hd = noise(128, 128);
        byte[] hdCape = noise(256, 128);
        ContentAliases skin = ContentAliases.forBytes(hd);
        ContentAliases cape = ContentAliases.forBytes(hdCape);
        assertTrue(textures.storeTexture(skin.sha1(), UUID.randomUUID(), "skin", hd));
        assertTrue(textures.storeTexture(cape.sha1(), UUID.randomUUID(), "cape", hdCape));
        textures.clear();

        textures.configureMaxSkinResolution(64);
        textures.init(world);
        assertFalse(textures.isRequestable(skin.sha256(), "skin"));
        assertTrue(textures.isRetainedOverLimit(skin.sha256()));
        assertTrue(textures.isRequestable(cape.sha256(), "cape"), "a 2:1 cape is never taken for a skin");

        textures.clear();
        textures.configureMaxSkinResolution(128);
        textures.init(world);
        assertTrue(textures.isRequestable(skin.sha256(), "skin"));
    }

    private static byte[] noise(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Random random = new Random(31L * width + height);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(x, y, 0xFF000000 | random.nextInt(0x1000000));
            }
        }
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, "png", output));
        return output.toByteArray();
    }
}
