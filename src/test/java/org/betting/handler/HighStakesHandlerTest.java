package org.betting.handler;

import com.sun.net.httpserver.HttpExchange;
import org.betting.manager.StakeManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Timeout;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.io.*;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HighStakesHandlerTest {

    @Mock
    private StakeManager stakeManager;

    @Mock
    private HttpExchange exchange;

    private HighStakesHandler highStakesHandler;
    private ByteArrayOutputStream responseOutputStream;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        highStakesHandler = new HighStakesHandler(stakeManager);
        responseOutputStream = new ByteArrayOutputStream();
    }

    private void setupHttpExchange(String method, String path) throws IOException, URISyntaxException {
        when(exchange.getRequestMethod()).thenReturn(method);
        when(exchange.getRequestURI()).thenReturn(new URI("http://localhost:8080" + path));
        when(exchange.getResponseBody()).thenReturn(responseOutputStream);
    }

    @Test
    @DisplayName("Should handle GET high stakes request successfully")
    void shouldHandleGetHighStakesRequestSuccessfully() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String expectedHighStakes = "customer1=100,customer2=200";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle GET high stakes request with empty result")
    void shouldHandleGetHighStakesRequestWithEmptyResult() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String expectedHighStakes = "";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should return 405 for non-GET methods")
    void shouldReturn405ForNonGetMethods() throws IOException, URISyntaxException {
        setupHttpExchange("POST", "/offer123/highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager, never()).getHighStakes(anyString(), anyInt());
        verify(exchange).sendResponseHeaders(405, "Method Not Allowed".length());
        assertEquals("Method Not Allowed", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle PUT method")
    void shouldHandlePutMethod() throws IOException, URISyntaxException {
        setupHttpExchange("PUT", "/offer123/highstakes");

        highStakesHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(405, "Method Not Allowed".length());
        assertEquals("Method Not Allowed", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle DELETE method")
    void shouldHandleDeleteMethod() throws IOException, URISyntaxException {
        setupHttpExchange("DELETE", "/offer123/highstakes");

        highStakesHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(405, "Method Not Allowed".length());
        assertEquals("Method Not Allowed", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle HEAD method")
    void shouldHandleHeadMethod() throws IOException, URISyntaxException {
        setupHttpExchange("HEAD", "/offer123/highstakes");

        highStakesHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(405, "Method Not Allowed".length());
        assertEquals("Method Not Allowed", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle malformed path - too short")
    void shouldHandleMalformedPathTooShort() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "/offer123");

        highStakesHandler.handle(exchange);

        verify(stakeManager, never()).getHighStakes(anyString(), anyInt());
        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle malformed path - missing offer ID")
    void shouldHandleMalformedPathMissingOfferId() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "//highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager, never()).getHighStakes(anyString(), anyInt());
        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }


    @Test
    @DisplayName("Should handle offer ID with special characters")
    void shouldHandleOfferIdWithSpecialCharacters() throws IOException, URISyntaxException {
        String offerId = "offer_123-test.offer";
        String expectedHighStakes = "customer1=100";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle very long offer ID")
    void shouldHandleVeryLongOfferId() throws IOException, URISyntaxException {
        String offerId = "verylongofferid" + "x".repeat(100);
        String expectedHighStakes = "customer1=100";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }


    @Test
    @DisplayName("Should handle offer ID with unicode characters")
    void shouldHandleOfferIdWithUnicodeCharacters() throws IOException, URISyntaxException {
        String offerId = "оффер123"; // Cyrillic characters
        String expectedHighStakes = "customer1=100";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should return 500 when StakeManager throws exception")
    void shouldReturn500WhenStakeManagerThrowsException() throws IOException, URISyntaxException {
        String offerId = "offer123";

        when(stakeManager.getHighStakes(offerId, 20)).thenThrow(new RuntimeException("Database error"));
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(500, "Internal Server Error".length());
        assertEquals("Internal Server Error", responseOutputStream.toString());
    }


    @Test
    @DisplayName("Should handle path with extra segments")
    void shouldHandlePathWithExtraSegments() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "/offer123/highstakes/extra");

        highStakesHandler.handle(exchange);

        verify(stakeManager, never()).getHighStakes(anyString(), anyInt());
        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle empty path")
    void shouldHandleEmptyPath() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "");

        highStakesHandler.handle(exchange);

        verify(stakeManager, never()).getHighStakes(anyString(), anyInt());
        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle root path")
    void shouldHandleRootPath() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "/");

        highStakesHandler.handle(exchange);

        verify(stakeManager, never()).getHighStakes(anyString(), anyInt());
        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle malformed URI")
    void shouldHandleMalformedUri() {
        // This test verifies that the handler doesn't crash with malformed URIs
        assertDoesNotThrow(() -> {
            try {
                URI malformedUri = new URI("http://localhost:8080/offer123/highstakes#fragment");
                when(exchange.getRequestURI()).thenReturn(malformedUri);
                when(exchange.getRequestMethod()).thenReturn("GET");
                when(exchange.getResponseBody()).thenReturn(responseOutputStream);

                highStakesHandler.handle(exchange);
            } catch (URISyntaxException e) {
                // This is expected if we create a truly malformed URI
            }
        });
    }

    @Test
    @DisplayName("Should handle null result from StakeManager")
    void shouldHandleNullResultFromStakeManager() throws IOException, URISyntaxException {
        String offerId = "offer123";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(null);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(500, 21L); // null should result in 0 length
    }

    @Test
    @DisplayName("Should handle empty result from StakeManager")
    void shouldHandleEmptyResultFromStakeManager() throws IOException, URISyntaxException {
        String offerId = "offer123";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn("");
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, 0); // empty string should result in 0 length
    }

    @Test
    @DisplayName("Should handle very long high stakes result")
    void shouldHandleVeryLongHighStakesResult() throws IOException, URISyntaxException {
        String offerId = "offer123";
        StringBuilder longResult = new StringBuilder();
        for (int i = 0; i < 100; i++) {
            if (i > 0) longResult.append(",");
            longResult.append("customer").append(i).append("=").append(i * 10);
        }

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(longResult.toString());
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, longResult.length());
        assertEquals(longResult.toString(), responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle special characters in high stakes result")
    void shouldHandleSpecialCharactersInHighStakesResult() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String expectedHighStakes = "customer_123-test=100,customer.456=200";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle unicode characters in high stakes result")
    void shouldHandleUnicodeCharactersInHighStakesResult() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String expectedHighStakes = "客户123=100,оффер456=200";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle high stakes result with only whitespace")
    void shouldHandleHighStakesResultWithOnlyWhitespace() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String expectedHighStakes = "   ";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }


    @Test
    @DisplayName("Should handle path with query parameters")
    void shouldHandlePathWithQueryParameters() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String expectedHighStakes = "customer1=100";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes?param=value");

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle path with fragment")
    void shouldHandlePathWithFragment() throws IOException, URISyntaxException {
        // Note: HttpExchange doesn't typically include fragments in the path
        String offerId = "offer123";
        String expectedHighStakes = "customer1=100";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);

        URI uriWithFragment = new URI("http://localhost:8080/" + offerId + "/highstakes#fragment");
        when(exchange.getRequestURI()).thenReturn(uriWithFragment);
        when(exchange.getRequestMethod()).thenReturn("GET");
        when(exchange.getResponseBody()).thenReturn(responseOutputStream);

        highStakesHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle concurrent requests")
    @Timeout(value = 10, unit = java.util.concurrent.TimeUnit.SECONDS)
    void shouldHandleConcurrentRequests() throws InterruptedException {
        String offerId = "offer123";
        String expectedHighStakes = "customer1=100,customer2=200";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);

        int threadCount = 10;
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int i = 0; i < threadCount; i++) {
            new Thread(() -> {
                try {
                    HttpExchange mockExchange = mock(HttpExchange.class);
                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

                    when(mockExchange.getRequestMethod()).thenReturn("GET");
                    when(mockExchange.getRequestURI()).thenReturn(new URI("http://localhost:8080/" + offerId + "/highstakes"));
                    when(mockExchange.getResponseBody()).thenReturn(outputStream);

                    highStakesHandler.handle(mockExchange);

                    verify(mockExchange).sendResponseHeaders(200, expectedHighStakes.length());
                    assertEquals(expectedHighStakes, outputStream.toString());
                } catch (Exception e) {
                    fail("Concurrent request failed: " + e.getMessage());
                } finally {
                    latch.countDown();
                }
            }).start();
        }

        assertTrue(latch.await(8, java.util.concurrent.TimeUnit.SECONDS), "All concurrent requests should complete");
    }
}