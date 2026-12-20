package com.quickskin.mod.client.services;

import com.quickskin.mod.client.concurrent.ClientIoExecutor;
import com.quickskin.mod.common.util.HDTextureProcessor;
import com.quickskin.mod.common.util.SafeImageReader;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

/** An anonymous HTTPS request pinned to the checked public address, including after redirects. */
public final class DirectSkinLink {
    private static final int LIMIT = 2 * 1024 * 1024;
    private static final int TIMEOUT = 15_000;

    private DirectSkinLink() {}

    static final class Failure extends RuntimeException {
        Failure(String reason) { super(reason); }
    }

    public static String errorKey(Throwable error) {
        while (error instanceof java.util.concurrent.CompletionException && error.getCause() != null) {
            error = error.getCause();
        }
        String reason = error instanceof Failure ? error.getMessage()
                : error instanceof TimeoutException ? "timeout" : "network";
        return "quickskin.error.link." + reason;
    }

    public static CompletableFuture<byte[]> fetch(String text, boolean allowTransparency) {
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(TIMEOUT);
        var active = new AtomicReference<Socket>();
        CompletableFuture<byte[]> result = ClientIoExecutor.supplyAsync(() -> {
            try {
                URI uri = target(text);
                for (int hop = 0; hop <= 2; hop++) {
                    validate(uri);
                    var reply = request(uri, deadline, active);
                    if (reply.location() == null) {
                        // PNG normalization can be expensive at 2048². Leave only the catalog
                        // update and selection to the client thread.
                        return normalize(reply.body(), allowTransparency);
                    }
                    uri = uri.resolve(reply.location());
                }
                throw new Failure("redirect");
            } catch (IllegalArgumentException ex) {
                throw new Failure("invalid");
            } catch (SocketTimeoutException ex) {
                throw new Failure("timeout");
            } catch (IOException ex) {
                throw new Failure("network");
            }
        });
        // A per-read timeout alone cannot stop a slow TLS handshake. Close the underlying
        // socket as soon as the overall deadline wins, even if the worker is still reading.
        result.orTimeout(TIMEOUT, TimeUnit.MILLISECONDS).whenComplete((image, failure) -> {
            Socket socket = active.getAndSet(null);
            if (socket != null && failure != null) {
                try { socket.close(); } catch (IOException ignored) {}
            }
        });
        return result;
    }

    static URI target(String text) {
        if (text.startsWith("textures.minecraft.net/texture/")) text = "https://" + text;
        return URI.create(text);
    }

    static byte[] normalize(byte[] bytes, boolean allowTransparency) {
        byte[] normalized = HDTextureProcessor.processHDSkin(decode(bytes), allowTransparency);
        if (normalized == null) throw new Failure("image");
        return normalized;
    }

    static BufferedImage decode(byte[] bytes) {
        try {
            var image = SafeImageReader.readSkin(bytes);
            int width = image.getWidth(), height = image.getHeight();
            if (width < 64 || (width != height && width != 2 * height)) throw new Failure("image");
            return image;
        } catch (IOException ex) {
            throw new Failure("image");
        }
    }

    static void validate(URI uri) {
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getRawUserInfo() != null
                || uri.getHost() == null || uri.getHost().contains("%") || uri.getFragment() != null
                || uri.getPort() != -1 && uri.getPort() != 443 || uri.toASCIIString().length() > 2048) {
            throw new Failure("invalid");
        }
    }

    static boolean publicAddress(InetAddress address) {
        if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                || address.isSiteLocalAddress() || address.isMulticastAddress()) return false;
        byte[] raw = address.getAddress();
        int a = raw[0] & 255, b = raw[1] & 255, c = raw[2] & 255;
        if (raw.length == 16) {
            // Global unicast only. Exclude transition mechanisms and documentation prefixes.
            return (a & 0xe0) == 0x20 && !(a == 0x20 && (b == 2 || b == 1
                    && (c <= 1 || c == 13 && (raw[3] & 255) == 184))) && !(a == 0x3f && b == 0xff);
        }
        return a > 0 && a < 224 && !(a == 100 && b >= 64 && b < 128)
                && !(a == 192 && (b == 0 && (c == 0 || c == 2) || b == 88 && c == 99))
                && !(a == 198 && (b == 18 || b == 19 || b == 51 && c == 100))
                && !(a == 203 && b == 0 && c == 113);
    }

    private static int remaining(long deadline) throws SocketTimeoutException {
        long millis = TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime());
        if (millis <= 0) throw new SocketTimeoutException();
        return (int) Math.min(5000, millis);
    }

    private static Socket connect(String host, long deadline) throws IOException {
        remaining(deadline);
        InetAddress[] addresses = InetAddress.getAllByName(host);
        for (var address : addresses) if (!publicAddress(address)) throw new Failure("private");
        // A dual-stack host may return an unreachable address family first. Try alternate
        // checked addresses only before sending a request, under the same deadline.
        IOException last = new IOException();
        for (int i = 0; i < Math.min(3, addresses.length); i++) {
            Socket socket = new Socket(Proxy.NO_PROXY);
            try {
                socket.connect(new InetSocketAddress(addresses[i], 443), remaining(deadline));
                return socket;
            } catch (IOException failure) {
                socket.close();
                last = failure;
            }
        }
        throw last;
    }

    private static Reply request(URI uri, long deadline, AtomicReference<Socket> active) throws IOException {
        String host = uri.getHost();
        try (Socket socket = connect(host, deadline)) {
            active.set(socket);
            socket.setSoTimeout(remaining(deadline));
            var factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
            try (SSLSocket tls = (SSLSocket) factory.createSocket(socket, host, 443, true)) {
                var params = tls.getSSLParameters();
                params.setEndpointIdentificationAlgorithm("HTTPS");
                tls.setSSLParameters(params);
                tls.startHandshake();
                URI ascii = URI.create(uri.toASCIIString());
                String target = ascii.getRawPath().isEmpty() ? "/" : ascii.getRawPath();
                if (ascii.getRawQuery() != null) target += "?" + ascii.getRawQuery();
                String get = "GET " + target + " HTTP/1.1\r\nHost: " + host
                        + "\r\nUser-Agent: QuickSkin\r\nAccept: image/png,image/jpeg,image/webp\r\nConnection: close\r\n\r\n";
                tls.getOutputStream().write(get.getBytes(StandardCharsets.US_ASCII));
                return read(new BufferedInputStream(new FilterInputStream(tls.getInputStream()) {
                    @Override public int read(byte[] b, int off, int len) throws IOException {
                        tls.setSoTimeout(remaining(deadline));
                        return super.read(b, off, len);
                    }
                }));
            }
        }
    }

    record Reply(String location, byte[] body) {}

    /** A single response. Reject ambiguous framing, compressed streams and oversized headers. */
    static Reply read(InputStream input) throws IOException {
        var lines = new Lines(input);
        String status = lines.next();
        String location = null, type = null;
        boolean chunked = false;
        int length = -1;
        for (String line; !(line = lines.next()).isEmpty();) {
            int colon = line.indexOf(':');
            if (colon < 1) throw new IOException();
            String value = line.substring(colon + 1).trim();
            switch (line.substring(0, colon).toLowerCase(Locale.ROOT)) {
                case "location" -> location = value;
                case "content-type" -> type = value.toLowerCase(Locale.ROOT);
                case "transfer-encoding" -> {
                    if (chunked || !value.equalsIgnoreCase("chunked")) throw new IOException();
                    chunked = true;
                }
                case "content-length" -> {
                    if (length >= 0 || !value.matches("[0-9]+")) throw new IOException();
                    length = size(value, 10);
                }
                case "content-encoding" -> {
                    if (!value.equalsIgnoreCase("identity")) throw new IOException();
                }
            }
        }
        if (status.matches("HTTP/1\\.[01] 30[12378]( .*)?") && location != null) return new Reply(location, null);
        if (!status.matches("HTTP/1\\.[01] 200( .*)?")) throw new Failure("network");
        // File hosts sometimes use a generic binary type. Decode the bytes in either case.
        if (type != null && !type.startsWith("image/")
                && !type.split(";", 2)[0].trim().equals("application/octet-stream")) throw new Failure("page");
        if (!chunked) {
            byte[] body = input.readNBytes(length < 0 ? LIMIT + 1 : length);
            if (body.length > LIMIT) throw new Failure("size");
            if (length >= 0 && body.length != length) throw new EOFException();
            return new Reply(null, body);
        }
        if (length >= 0) throw new IOException();
        var body = new ByteArrayOutputStream();
        while (true) {
            String hex = lines.next().split(";", 2)[0];
            if (!hex.matches("[0-9A-Fa-f]+")) throw new IOException();
            int count = size(hex, 16);
            if (count == 0) return new Reply(null, body.toByteArray());
            if (count > LIMIT - body.size()) throw new Failure("size");
            byte[] chunk = input.readNBytes(count);
            if (chunk.length != count || !lines.next().isEmpty()) throw new IOException();
            body.write(chunk);
        }
    }

    private static int size(String value, int radix) {
        try {
            int n = Integer.parseInt(value, radix);
            if (n <= LIMIT) return n;
        } catch (NumberFormatException ignored) {}
        throw new Failure("size");
    }

    private static final class Lines {
        private final InputStream input;
        private int budget = 32 * 1024;

        Lines(InputStream input) { this.input = input; }

        String next() throws IOException {
            var line = new StringBuilder();
            while (--budget >= 0) {
                int c = input.read();
                if (c < 0) throw new EOFException();
                if (c == '\r' && input.read() == '\n') return line.toString();
                if (c < 32 && c != '\t') throw new IOException();
                line.append((char) c);
            }
            throw new IOException();
        }
    }
}
