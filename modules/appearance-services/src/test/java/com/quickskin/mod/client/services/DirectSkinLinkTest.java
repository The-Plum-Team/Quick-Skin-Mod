package com.quickskin.mod.client.services;

import com.quickskin.mod.common.util.HDTextureProcessor;
import com.quickskin.mod.common.util.SafeImageReader;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class DirectSkinLinkTest {
    @Test void rejectsUnsafeTargetsBeforeOpeningASocket() throws Exception {
        for (String value : new String[]{"file:///a", "http://example.org", "https://user@example.org/",
                "https://example.org:25/", "https://a/b#x", "jar:file:x"}) {
            assertThrows(DirectSkinLink.Failure.class, () -> DirectSkinLink.validate(URI.create(value)));
        }
        for (String value : new String[]{"127.0.0.1", "10.0.0.3", "::1", "fd00::1", "fe80::1",
                "169.254.169.254", "192.168.1.1", "100.64.1.1", "::ffff:127.0.0.1", "ff02::1", "0.0.0.0",
                "2001:db8::1", "2002:7f00:1::1", "64:ff9b::a00:1", "198.18.1.1", "240.0.0.1"}) {
            assertFalse(DirectSkinLink.publicAddress(InetAddress.getByName(value)), value);
        }
        assertTrue(DirectSkinLink.publicAddress(InetAddress.getByName("1.1.1.1")));
    }

    @Test void assumesHttpsOnlyForTheExactMinecraftTextureHostAndPath() {
        String value = "textures.minecraft.net/texture/" + "a".repeat(64);
        assertEquals(URI.create("https://" + value), DirectSkinLink.target(value));
        for (var host : new String[]{"textures.minecraft.net.example/texture/a", "textures.minecraft.net/page",
                "http://" + value}) {
            assertThrows(DirectSkinLink.Failure.class, () -> DirectSkinLink.validate(DirectSkinLink.target(host)));
        }
    }

    @Test void aRedirectNeverInheritsTrustFromAnEarlierHop() throws Exception {
        String header = "HTTP/1.1 302 Found\r\nLocation: file:///home/test\r\n\r\n";
        var response = DirectSkinLink.read(new ByteArrayInputStream(header.getBytes(StandardCharsets.US_ASCII)));
        URI base = URI.create("https://example.com/image");
        assertThrows(DirectSkinLink.Failure.class, () -> DirectSkinLink.validate(base.resolve(response.location())));
        var timeout = new java.util.concurrent.CompletionException(new java.util.concurrent.TimeoutException());
        assertEquals("quickskin.error.link.timeout", DirectSkinLink.errorKey(timeout));
    }

    @Test void validatesHeadersAndFraming() throws Exception {
        assertEquals("png", new String(read("Transfer-Encoding: chunked\r\n\r\n3\r\npng\r\n0\r\n\r\n").body(),
                StandardCharsets.US_ASCII));
        assertThrows(DirectSkinLink.Failure.class, () -> read("Content-Length: 2097153\r\n\r\n"));
        assertThrows(DirectSkinLink.Failure.class, () -> read("Content-Type: text/html\r\n\r\n"));
        assertThrows(IOException.class, () -> read("Content-Length: 10\r\n\r\nx"));
        assertThrows(IOException.class, () -> read("Content-Length: 1\r\nTransfer-Encoding: chunked\r\n\r\n"));
        assertThrows(DirectSkinLink.Failure.class, () -> read("Transfer-Encoding: chunked\r\n\r\nffffff\r\n"));
    }

    @Test void acceptsDecodedSkinBytesOnly() throws Exception {
        assertThrows(DirectSkinLink.Failure.class, () -> DirectSkinLink.decode(new byte[]{1, 2}));
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB), "png", bytes);
        assertEquals(64, DirectSkinLink.decode(bytes.toByteArray()).getWidth());
    }

    @Test void linkAndDiskUseTheSamePngNormalization() throws Exception {
        for (int[] size : new int[][]{{64, 32}, {64, 64}, {128, 64}, {128, 128}}) {
            var image = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_ARGB);
            image.setRGB(1, 1, 0x7f123456);
            var bytes = new ByteArrayOutputStream();
            assertTrue(ImageIO.write(image, "png", bytes));
            byte[] data = bytes.toByteArray();
            for (boolean alpha : new boolean[]{true, false}) {
                byte[] disk = HDTextureProcessor.processHDSkin(SafeImageReader.readSkin(data), alpha);
                assertNotNull(disk);
                assertArrayEquals(disk, DirectSkinLink.normalize(data, alpha));
            }
        }
        var jpeg = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB), "jpeg", jpeg));
        assertEquals(64, SafeImageReader.readSkin(DirectSkinLink.normalize(jpeg.toByteArray(), true)).getWidth());
    }

    @Test void rejectsTrackingPixelsAndUnsupportedLayouts() throws Exception {
        for (int[] size : new int[][]{{1, 1}, {64, 63}, {64, 128}}) {
            var data = new ByteArrayOutputStream();
            ImageIO.write(new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_ARGB), "png", data);
            var error = assertThrows(DirectSkinLink.Failure.class, () -> DirectSkinLink.normalize(data.toByteArray(), true));
            assertEquals("quickskin.error.link.image", DirectSkinLink.errorKey(error));
        }
    }

    @Test void binaryResponsesStillNeedAValidImage() throws Exception {
        byte[] binary = read("Content-Type: application/octet-stream\r\nContent-Length: 3\r\n\r\npng").body();
        assertArrayEquals(new byte[]{'p', 'n', 'g'}, binary);
        assertThrows(DirectSkinLink.Failure.class, () -> DirectSkinLink.decode(binary));
        assertThrows(IOException.class, () -> read("X-Fill: " + "x".repeat(32768) + "\r\n\r\n"));
    }

    private static DirectSkinLink.Reply read(String response) throws IOException {
        return DirectSkinLink.read(new ByteArrayInputStream(("HTTP/1.1 200 OK\r\n" + response)
                .getBytes(StandardCharsets.US_ASCII)));
    }
}
