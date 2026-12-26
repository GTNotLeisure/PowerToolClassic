package com.powertoolclassic.client.imagedisplay;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(value = 20, unit = TimeUnit.SECONDS)
public class DownloadTest {

    private static final List<String> LOCAL = Collections.singletonList("127.0.0.1");
    private static final String HEADER = "HTTP/1.1 200 OK\r\nContent-Length: 1000\r\n\r\n";
    private static final long LIMIT_MS = 600, SLACK_MS = 2000, DRIP_MS = 50;

    private interface Work {

        void run() throws IOException, InterruptedException;
    }

    private static void background(Work work) {
        final Thread thread = new Thread(() -> {
            try {
                work.run();
            } catch (IOException | InterruptedException e) {
                // One side hung up, which is what the tests wait for.
            }
        }, "slow picture site");
        thread.setDaemon(true);
        thread.start();
    }

    private static void answer(ServerSocket server, Socket accepted, String atOnce, String drip)
        throws IOException, InterruptedException {
        try (Socket socket = accepted; OutputStream out = socket.getOutputStream()) {
            socket.getInputStream()
                .read(new byte[4096]);
            out.write(atOnce.getBytes(StandardCharsets.US_ASCII));
            out.flush();
            for (int i = 0; !drip.isEmpty() && !server.isClosed(); i++) {
                out.write(drip.charAt(i % drip.length()));
                out.flush();
                Thread.sleep(DRIP_MS);
            }
        }
    }

    // Answers with the first part at once, then sends the second one byte at a time for as long as anyone listens.
    private static ServerSocket serve(String atOnce, String drip) throws IOException {
        final ServerSocket server = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"));
        background(() -> {
            while (!server.isClosed()) {
                final Socket socket = server.accept();
                background(() -> answer(server, socket, atOnce, drip));
            }
        });
        return server;
    }

    private static byte[] download(ServerSocket server, long limitMs, boolean ownImport) throws IOException {
        final String address = "http://127.0.0.1:" + server.getLocalPort() + "/a.png";
        return ImageImport.download(address, 1 << 20, LOCAL, limitMs, ownImport);
    }

    private static void timesOut(String atOnce, String drip, String what) throws IOException {
        try (ServerSocket server = serve(atOnce, drip)) {
            final long start = System.currentTimeMillis();
            final ImageImport.Problem problem = assertThrows(
                ImageImport.Problem.class,
                () -> download(server, LIMIT_MS, true),
                what);
            assertEquals("powertoolclassic.image_display.import.timed_out", problem.key, what);
            final long took = System.currentTimeMillis() - start;
            assertTrue(took < LIMIT_MS + SLACK_MS, what + " held the importer for " + took + " ms");
        }
    }

    @Test
    public void completeAnswer() throws IOException {
        try (ServerSocket server = serve("HTTP/1.1 200 OK\r\nContent-Length: 3\r\n\r\nabc", "")) {
            assertArrayEquals(
                "abc".getBytes(StandardCharsets.US_ASCII),
                download(server, TimeUnit.SECONDS.toMillis(10), true),
                "an ordinary download comes back whole");
        }
    }

    @Test
    public void slowHeaders() throws IOException {
        timesOut("HTTP/1.1 200 OK\r\n", "X-Wait: 1\r\n", "a site that never finishes its headers");
    }

    @Test
    public void slowBody() throws IOException {
        timesOut(HEADER, "x", "a site that sends the picture byte by byte");
    }

    @Test
    public void linksThatNeverEnd() throws IOException {
        final String endlessChunkSize = "HTTP/1.1 200 OK\r\nTransfer-Encoding: chunked\r\n\r\n1;";
        try (ServerSocket bad = serve(endlessChunkSize, "x");
            ServerSocket good = serve("HTTP/1.1 200 OK\r\nContent-Length: 3\r\n\r\nabc", "")) {
            String last = null;
            for (int i = 0; i < 9; i++) {
                last = assertThrows(ImageImport.Problem.class, () -> download(bad, 100, false)).key;
            }
            assertEquals(
                "powertoolclassic.image_display.import.too_many_downloads",
                last,
                "links other players placed can only hold so many threads");
            assertEquals(3, download(good, LIMIT_MS, true).length, "and never those of this player's own imports");
        }
    }

    @Test
    public void localAddress() {
        final ImageImport.Problem problem = assertThrows(
            ImageImport.Problem.class,
            () -> ImageImport.download("http://127.0.0.1:1/a.png", 1, Collections.emptyList(), LIMIT_MS, true));
        assertEquals("powertoolclassic.image_display.import.local_address", problem.key, "problems keep their reason");
    }
}
