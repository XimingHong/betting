package org.betting.server;

import org.junit.jupiter.api.*;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class BettingServerTest {

    private BettingServer bettingServer;
    private static final int TEST_PORT = 8080;
    private static final String BASE_URL = "http://localhost:" + TEST_PORT;

    @BeforeEach
    void setUp() throws IOException {
        bettingServer = new BettingServer();
    }

    @AfterEach
    void tearDown() {
        if (bettingServer != null) {
            try {
                bettingServer.stop();
            } catch (Exception e) {
                // Ignore cleanup errors
            }
        }
    }



    @Test
    @DisplayName("Should handle multiple start-stop cycles")
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void shouldHandleMultipleStartStopCycles() throws InterruptedException, IOException {
        for (int i = 0; i < 3; i++) {
            CountDownLatch latch = new CountDownLatch(1);
            Thread serverThread = new Thread(() -> {
                try {
                    bettingServer.start();
                    latch.countDown();
                } catch (Exception e) {
                    e.printStackTrace();
                    latch.countDown();
                }
            });

            serverThread.start();
            latch.await(10, TimeUnit.SECONDS);
            Thread.sleep(500);

            // Verify server is running
            assertDoesNotThrow(() -> {
                URL url = new URL(BASE_URL + "/test/session");
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(2000);
                connection.setReadTimeout(2000);
                connection.getResponseCode();
            });

            bettingServer.stop();
            Thread.sleep(500);

            // Create new server instance for next iteration
            bettingServer = new BettingServer();
        }
    }

}