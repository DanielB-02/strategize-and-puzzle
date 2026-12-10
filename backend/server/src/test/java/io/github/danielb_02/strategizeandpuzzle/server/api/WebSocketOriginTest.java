package io.github.danielb_02.strategizeandpuzzle.server.api;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.Socket;
import java.util.Base64;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * A02: the WebSocket handshake accepts only the app's own origin, also behind Cloud Run's proxy, which
 * terminates TLS and forwards plain HTTP with X-Forwarded-Proto (review finding 1.1).
 *
 * <p>The handshake is sent over a plain socket, so the test controls the Host header: 101 is accepted,
 * 403 is refused.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"DATABASE_URL=jdbc:postgresql://127.0.0.1:1/unreachable", "spring.flyway.enabled=false"})
class WebSocketOriginTest {
    private static final String PUBLIC_HOST = "skeleton-abc123-ew.a.run.app";

    @LocalServerPort
    private int port;

    @Test
    void acceptsTheAppsOwnOriginDirectly() throws Exception {
        assertThat(handshake("Origin", "http://localhost:" + port)).isEqualTo(101);
    }

    @Test
    void refusesAForeignOriginDirectly() throws Exception {
        assertThat(handshake("Origin", "https://evil.example")).isEqualTo(403);
    }

    @Test
    void acceptsTheAppsOwnOriginBehindATlsProxy() throws Exception {
        assertThat(handshake("Host", PUBLIC_HOST, "Origin", "https://" + PUBLIC_HOST, "X-Forwarded-Proto", "https"))
                .isEqualTo(101);
    }

    @Test
    void refusesAForeignOriginBehindATlsProxy() throws Exception {
        assertThat(handshake("Host", PUBLIC_HOST, "Origin", "https://evil.example", "X-Forwarded-Proto", "https"))
                .isEqualTo(403);
    }

    @Test
    void refusesThePlainHttpOriginBehindATlsProxy() throws Exception {
        assertThat(handshake("Host", PUBLIC_HOST, "Origin", "http://" + PUBLIC_HOST, "X-Forwarded-Proto", "https"))
                .isEqualTo(403);
    }

    /** A fresh 16-byte key per handshake, as the protocol asks. A fixed sample key looks like a secret to scanners. */
    private static String randomKey() {
        byte[] key = new byte[16];
        ThreadLocalRandom.current().nextBytes(key);
        return Base64.getEncoder().encodeToString(key);
    }

    /** Sends the handshake over a plain socket and returns the status code of the answer. */
    private int handshake(String... headers) throws Exception {
        StringBuilder request = new StringBuilder("GET " + WebSocketConfiguration.PATH + " HTTP/1.1\r\n");
        if (!headers[0].equals("Host")) {
            request.append("Host: localhost:").append(port).append("\r\n");
        }
        for (int i = 0; i < headers.length; i += 2) {
            request.append(headers[i]).append(": ").append(headers[i + 1]).append("\r\n");
        }
        request.append("Connection: Upgrade\r\nUpgrade: websocket\r\nSec-WebSocket-Version: 13\r\n")
                .append("Sec-WebSocket-Key: ").append(randomKey()).append("\r\n\r\n");
        try (Socket socket = new Socket("localhost", port)) {
            socket.setSoTimeout(10_000);
            socket.getOutputStream().write(request.toString().getBytes(US_ASCII));
            BufferedReader reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), US_ASCII));
            String statusLine = reader.readLine();
            assertThat(statusLine).startsWith("HTTP/1.1 ");
            return Integer.parseInt(statusLine.substring(9, 12));
        }
    }
}
