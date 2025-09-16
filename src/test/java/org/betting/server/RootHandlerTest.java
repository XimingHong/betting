package org.betting.server;

import com.sun.net.httpserver.HttpExchange;
import org.betting.manager.SessionManager;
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
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class RootHandlerTest {

    @Mock
    private SessionManager sessionManager;

    @Mock
    private StakeManager stakeManager;

    @Mock
    private HttpExchange exchange;

    private RootHandler rootHandler;
    private ByteArrayOutputStream responseOutputStream;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        rootHandler = new RootHandler(sessionManager, stakeManager);
        responseOutputStream = new ByteArrayOutputStream();
    }

    private void setupHttpExchange(String method, String path, String query) throws IOException, URISyntaxException {
        when(exchange.getRequestMethod()).thenReturn(method);
        when(exchange.getRequestURI()).thenReturn(new URI("http://localhost:8080" + path + (query != null ? "?" + query : "")));
        when(exchange.getResponseBody()).thenReturn(responseOutputStream);
    }

    private void setupHttpExchange(String method, String path) throws IOException, URISyntaxException {
        setupHttpExchange(method, path, null);
    }

    private void setupRequestBody(String body) throws IOException {
        ByteArrayInputStream inputStream = new ByteArrayInputStream(body.getBytes());
        when(exchange.getRequestBody()).thenReturn(inputStream);
    }

    @Test
    @DisplayName("Should return 404 for root path")
    void shouldReturn404ForRootPath() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "/");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(404, "Not Found".length());
        assertEquals("Not Found", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should return 404 for unknown path")
    void shouldReturn404ForUnknownPath() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "/unknown/path");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(404, "Not Found".length());
        assertEquals("Not Found", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle GET session request successfully")
    void shouldHandleGetSessionRequestSuccessfully() throws IOException, URISyntaxException {
        String customerId = "customer123";
        String expectedSessionKey = "valid-session-key";

        when(sessionManager.getOrCreateSession(customerId)).thenReturn(expectedSessionKey);
        setupHttpExchange("GET", "/" + customerId + "/session");

        rootHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(200, expectedSessionKey.length());
        assertEquals(expectedSessionKey, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle GET session request with exception")
    void shouldHandleGetSessionRequestWithException() throws IOException, URISyntaxException {
        String customerId = "customer123";

        when(sessionManager.getOrCreateSession(customerId)).thenThrow(new RuntimeException("Database error"));
        setupHttpExchange("GET", "/" + customerId + "/session");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(500, "Internal Server Error".length());
        assertEquals("Internal Server Error", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle POST stake request successfully")
    void shouldHandlePostStakeRequestSuccessfully() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        rootHandler.handle(exchange);

        verify(sessionManager).isValidSession(customerId, sessionKey);
        verify(stakeManager).submitStake(offerId, customerId, stake);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should reject POST stake request without session key")
    void shouldRejectPostStakeRequestWithoutSessionKey() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";

        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId);
        setupRequestBody("100");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Missing sessionkey".length());
        assertEquals("Bad Request - Missing sessionkey", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should reject POST stake request with empty session key")
    void shouldRejectPostStakeRequestWithEmptySessionKey() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";

        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=");
        setupRequestBody("100");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Empty sessionkey".length());
        assertEquals("Bad Request - Empty sessionkey", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should reject POST stake request with invalid session")
    void shouldRejectPostStakeRequestWithInvalidSession() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String invalidSessionKey = "invalid-session-key";

        when(sessionManager.isValidSession(customerId, invalidSessionKey)).thenReturn(false);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + invalidSessionKey);
        setupRequestBody("100");

        rootHandler.handle(exchange);

        verify(sessionManager).isValidSession(customerId, invalidSessionKey);
        verify(exchange).sendResponseHeaders(401, "Unauthorized - Session expired or invalid".length());
        assertEquals("Unauthorized - Session expired or invalid", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should reject POST stake request with empty body")
    void shouldRejectPostStakeRequestWithEmptyBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Empty stake".length());
        assertEquals("Bad Request - Empty stake", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should reject POST stake request with negative stake")
    void shouldRejectPostStakeRequestWithNegativeStake() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("-100");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Stake must be positive".length());
        assertEquals("Bad Request - Stake must be positive", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should reject POST stake request with invalid number format")
    void shouldRejectPostStakeRequestWithInvalidNumberFormat() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("invalid-number");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Invalid stake format".length());
        assertEquals("Bad Request - Invalid stake format", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle POST stake request with StakeManager exception")
    void shouldHandlePostStakeRequestWithStakeManagerException() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        doThrow(new IllegalArgumentException("Invalid offer ID"))
            .when(stakeManager).submitStake(offerId, customerId, stake);

        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Invalid offer ID".length());
        assertEquals("Bad Request - Invalid offer ID", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle POST stake request with general exception")
    void shouldHandlePostStakeRequestWithGeneralException() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        doThrow(new RuntimeException("Database connection failed"))
            .when(stakeManager).submitStake(offerId, customerId, stake);

        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(500, "Internal Server Error".length());
        assertEquals("Internal Server Error", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle GET high stakes request successfully")
    void shouldHandleGetHighStakesRequestSuccessfully() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String expectedHighStakes = "customer1=100,customer2=200";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        rootHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle GET high stakes request with exception")
    void shouldHandleGetHighStakesRequestWithException() throws IOException, URISyntaxException {
        String offerId = "offer123";

        when(stakeManager.getHighStakes(offerId, 20)).thenThrow(new RuntimeException("Database error"));
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(500, "Internal Server Error".length());
        assertEquals("Internal Server Error", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle wrong HTTP method for session endpoint")
    void shouldHandleWrongHttpMethodForSessionEndpoint() throws IOException, URISyntaxException {
        String customerId = "customer123";

        setupHttpExchange("POST", "/" + customerId + "/session");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(404, "Not Found".length());
        assertEquals("Not Found", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle wrong HTTP method for stake endpoint")
    void shouldHandleWrongHttpMethodForStakeEndpoint() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";

        setupHttpExchange("GET", "/" + offerId + "/stake/" + customerId);

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(404, "Not Found".length());
        assertEquals("Not Found", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle wrong HTTP method for high stakes endpoint")
    void shouldHandleWrongHttpMethodForHighStakesEndpoint() throws IOException, URISyntaxException {
        String offerId = "offer123";

        setupHttpExchange("POST", "/" + offerId + "/highstakes");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(404, "Not Found".length());
        assertEquals("Not Found", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle malformed URI")
    void shouldHandleMalformedUri() {
        // This test verifies that the handler doesn't crash with malformed URIs
        assertDoesNotThrow(() -> {
            try {
                when(exchange.getRequestURI()).thenThrow(new URISyntaxException("test", "malformed"));
                when(exchange.getRequestMethod()).thenReturn("GET");

                rootHandler.handle(exchange);
            } catch (IOException e) {
                // Expected behavior when URI is malformed
            }
        });
    }

    @Test
    @DisplayName("Should handle POST stake request with zero stake")
    void shouldHandlePostStakeRequestWithZeroStake() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("0");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Stake must be positive".length());
        assertEquals("Bad Request - Stake must be positive", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle boundary value 1")
    void shouldHandleBoundaryValue1() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("1");

        rootHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, 1L);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle large stake values")
    void shouldHandleLargeStakeValues() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        long largeStake = Long.MAX_VALUE / 2;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(largeStake));

        rootHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, largeStake);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle whitespace in request body")
    void shouldHandleWhitespaceInRequestBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("  100  ");

        rootHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, 100L);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle request body with newlines")
    void shouldHandleRequestBodyWithNewlines() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("100\n");

        rootHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, 100L);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle request body with tabs")
    void shouldHandleRequestBodyWithTabs() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("\t100\t");

        rootHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, 100L);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle empty request body")
    void shouldHandleEmptyRequestBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Empty stake".length());
        assertEquals("Bad Request - Empty stake", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle request body with only whitespace")
    void shouldHandleRequestBodyWithOnlyWhitespace() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("   \t\n  ");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Empty stake".length());
        assertEquals("Bad Request - Empty stake", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle scientific notation in request body")
    void shouldHandleScientificNotationInRequestBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("1e2");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Invalid stake format".length());
        assertEquals("Bad Request - Invalid stake format", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle decimal numbers in request body")
    void shouldHandleDecimalNumbersInRequestBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("100.5");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Invalid stake format".length());
        assertEquals("Bad Request - Invalid stake format", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle path with trailing slash")
    void shouldHandlePathWithTrailingSlash() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "/customer123/session/");

        rootHandler.handle(exchange);

        verify(sessionManager, never()).getOrCreateSession(anyString());
        verify(exchange).sendResponseHeaders(404, "Not Found".length());
        assertEquals("Not Found", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle path with extra segments")
    void shouldHandlePathWithExtraSegments() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "/customer123/session/extra");

        rootHandler.handle(exchange);

        verify(sessionManager, never()).getOrCreateSession(anyString());
        verify(exchange).sendResponseHeaders(404, "Not Found".length());
        assertEquals("Not Found", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle query parameters in session endpoint")
    void shouldHandleQueryParametersInSessionEndpoint() throws IOException, URISyntaxException {
        String customerId = "customer123";
        String expectedSessionKey = "valid-session-key";

        when(sessionManager.getOrCreateSession(customerId)).thenReturn(expectedSessionKey);
        setupHttpExchange("GET", "/" + customerId + "/session", "param=value");

        rootHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(200, expectedSessionKey.length());
        assertEquals(expectedSessionKey, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle query parameters in high stakes endpoint")
    void shouldHandleQueryParametersInHighStakesEndpoint() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String expectedHighStakes = "customer1=100";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes", "param=value");

        rootHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle special characters in customer ID")
    void shouldHandleSpecialCharactersInCustomerId() throws IOException, URISyntaxException {
        String customerId = "customer_123-test.customer";
        String expectedSessionKey = "special-session-key";

        when(sessionManager.getOrCreateSession(customerId)).thenReturn(expectedSessionKey);
        setupHttpExchange("GET", "/" + customerId + "/session");

        rootHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(200, expectedSessionKey.length());
        assertEquals(expectedSessionKey, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle special characters in offer ID")
    void shouldHandleSpecialCharactersInOfferId() throws IOException, URISyntaxException {
        String offerId = "offer_123-test.offer";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        rootHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, stake);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle unicode characters in IDs")
    void shouldHandleUnicodeCharactersInIds() throws IOException, URISyntaxException {
        String offerId = "оффер123"; // Cyrillic
        String customerId = "客户456"; // Chinese
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        rootHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, stake);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle very long IDs")
    void shouldHandleVeryLongIds() throws IOException, URISyntaxException {
        String customerId = "verylongcustomerid" + "x".repeat(100);
        String expectedSessionKey = "long-session-key";

        when(sessionManager.getOrCreateSession(customerId)).thenReturn(expectedSessionKey);
        setupHttpExchange("GET", "/" + customerId + "/session");

        rootHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(200, expectedSessionKey.length());
        assertEquals(expectedSessionKey, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle empty customer ID")
    void shouldHandleEmptyCustomerId() throws IOException, URISyntaxException {
        String expectedSessionKey = "empty-session-key";

        when(sessionManager.getOrCreateSession("")).thenReturn(expectedSessionKey);
        setupHttpExchange("GET", "//session");

        rootHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession("");
        verify(exchange).sendResponseHeaders(200, expectedSessionKey.length());
        assertEquals(expectedSessionKey, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle empty offer ID")
    void shouldHandleEmptyOfferId() throws IOException, URISyntaxException {
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "//stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        rootHandler.handle(exchange);

        verify(stakeManager).submitStake("", customerId, stake);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle request body exceeding buffer size")
    void shouldHandleRequestBodyExceedingBufferSize() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        // Create a body larger than the 1024 byte buffer
        StringBuilder largeBody = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            largeBody.append("1234567890"); // 10 characters per iteration
        }
        // Total: 2000 characters

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody(largeBody.toString());

        rootHandler.handle(exchange);

        // Should still work, just reading first 1024 bytes
        verify(stakeManager).submitStake(eq(offerId), eq(customerId), anyLong());
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle null request body")
    void shouldHandleNullRequestBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        when(exchange.getRequestBody()).thenReturn(null);

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Empty stake".length());
        assertEquals("Bad Request - Empty stake", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle concurrent requests")
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void shouldHandleConcurrentRequests() throws InterruptedException {
        int threadCount = 10;
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            new Thread(() -> {
                try {
                    HttpExchange mockExchange = mock(HttpExchange.class);
                    ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

                    when(mockExchange.getRequestMethod()).thenReturn("GET");
                    when(mockExchange.getRequestURI()).thenReturn(new URI("http://localhost:8080/customer" + threadId + "/session"));
                    when(mockExchange.getResponseBody()).thenReturn(outputStream);

                    String expectedSessionKey = "session-key-" + threadId;
                    when(sessionManager.getOrCreateSession("customer" + threadId)).thenReturn(expectedSessionKey);

                    rootHandler.handle(mockExchange);

                    verify(mockExchange).sendResponseHeaders(200, expectedSessionKey.length());
                    assertEquals(expectedSessionKey, outputStream.toString());
                } catch (Exception e) {
                    fail("Concurrent request failed: " + e.getMessage());
                } finally {
                    latch.countDown();
                }
            }).start();
        }

        assertTrue(latch.await(8, TimeUnit.SECONDS), "All concurrent requests should complete");
    }

    @Test
    @DisplayName("Should handle session key with special characters")
    void shouldHandleSessionKeyWithSpecialCharacters() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "session-key_with.special~chars!";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        rootHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, stake);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle query string with multiple parameters")
    void shouldHandleQueryStringWithMultipleParameters() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "param1=value1&sessionkey=" + sessionKey + "&param2=value2");
        setupRequestBody(String.valueOf(stake));

        rootHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, stake);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle empty query string")
    void shouldHandleEmptyQueryString() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";

        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId);
        setupRequestBody("100");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Missing sessionkey".length());
        assertEquals("Bad Request - Missing sessionkey", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle empty high stakes result")
    void shouldHandleEmptyHighStakesResult() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String expectedHighStakes = "";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        rootHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle null high stakes result")
    void shouldHandleNullHighStakesResult() throws IOException, URISyntaxException {
        String offerId = "offer123";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(null);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        rootHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, 0); // null should result in 0 length
    }

    @Test
    @DisplayName("Should handle customers with same stake in high stakes")
    void shouldHandleCustomersWithSameStakeInHighStakes() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String expectedHighStakes = "customer1=100,customer2=100,customer3=100";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        rootHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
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

        rootHandler.handle(exchange);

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

        rootHandler.handle(exchange);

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

        rootHandler.handle(exchange);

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

        rootHandler.handle(exchange);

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

        rootHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, expectedHighStakes.length());
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }


    @Test
    @DisplayName("Should handle path with fragment in request")
    void shouldHandlePathWithFragmentInRequest() throws IOException, URISyntaxException {
        // Test that fragments don't interfere with path parsing
        String customerId = "customer123";
        String expectedSessionKey = "fragment-session-key";

        when(sessionManager.getOrCreateSession(customerId)).thenReturn(expectedSessionKey);

        URI uriWithFragment = new URI("http://localhost:8080/" + customerId + "/session#test");
        when(exchange.getRequestURI()).thenReturn(uriWithFragment);
        when(exchange.getRequestMethod()).thenReturn("GET");
        when(exchange.getResponseBody()).thenReturn(responseOutputStream);

        rootHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(200, expectedSessionKey.length());
        assertEquals(expectedSessionKey, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle very large request body")
    void shouldHandleVeryLargeRequestBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        // Create a body larger than the 1024 byte buffer
        StringBuilder largeBody = new StringBuilder();
        for (int i = 0; i < 200; i++) {
            largeBody.append("1234567890"); // 10 characters per iteration
        }
        // Total: 2000 characters

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody(largeBody.toString());

        rootHandler.handle(exchange);

        // Should still work, just reading first 1024 bytes
        verify(stakeManager).submitStake(eq(offerId), eq(customerId), anyLong());
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle boundary conditions")
    void shouldHandleBoundaryConditions() throws IOException, URISyntaxException {
        // Test with minimum valid values
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/offer123/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("1"); // Minimum valid stake

        rootHandler.handle(exchange);

        verify(stakeManager).submitStake("offer123", customerId, 1L);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle zero-length response correctly")
    void shouldHandleZeroLengthResponseCorrectly() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String expectedHighStakes = "";

        when(stakeManager.getHighStakes(offerId, 20)).thenReturn(expectedHighStakes);
        setupHttpExchange("GET", "/" + offerId + "/highstakes");

        rootHandler.handle(exchange);

        verify(stakeManager).getHighStakes(offerId, 20);
        verify(exchange).sendResponseHeaders(200, 0); // Empty string should result in 0 length
        assertEquals(expectedHighStakes, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle null result from managers")
    void shouldHandleNullResultFromManagers() throws IOException, URISyntaxException {
        String customerId = "customer123";

        when(sessionManager.getOrCreateSession(customerId)).thenReturn(null);
        setupHttpExchange("GET", "/" + customerId + "/session");

        rootHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(200, 0); // null should result in 0 length
    }

    @Test
    @DisplayName("Should handle path with URL encoding")
    void shouldHandlePathWithUrlEncoding() throws IOException, URISyntaxException {
        // Test with URL-encoded characters
        String customerId = "customer%20123"; // URL-encoded space
        String expectedSessionKey = "encoded-session-key";

        when(sessionManager.getOrCreateSession(customerId)).thenReturn(expectedSessionKey);

        URI uriWithEncoding = new URI("http://localhost:8080/" + customerId + "/session");
        when(exchange.getRequestURI()).thenReturn(uriWithEncoding);
        when(exchange.getRequestMethod()).thenReturn("GET");
        when(exchange.getResponseBody()).thenReturn(responseOutputStream);

        rootHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(200, expectedSessionKey.length());
        assertEquals(expectedSessionKey, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle all HTTP methods correctly")
    void shouldHandleAllHttpMethodsCorrectly() throws IOException, URISyntaxException {
        String[] methods = {"GET", "POST", "PUT", "DELETE", "HEAD", "OPTIONS", "PATCH"};

        for (String method : methods) {
            responseOutputStream.reset();

            setupHttpExchange(method, "/test/path");

            rootHandler.handle(exchange);

            if ("GET".equals(method) || "POST".equals(method)) {
                // GET and POST might be handled by specific endpoints
                verify(exchange, atLeastOnce()).sendResponseHeaders(anyInt(), anyInt());
            } else {
                // Other methods should return 404
                verify(exchange, atLeastOnce()).sendResponseHeaders(eq(404), anyInt());
            }
        }
    }

    @Test
    @DisplayName("Should handle request body with mixed whitespace")
    void shouldHandleRequestBodyWithMixedWhitespace() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody("  \t  100  \n  ");

        rootHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, 100L);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle session key with special characters in query")
    void shouldHandleSessionKeyWithSpecialCharactersInQuery() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "session-key_with.special~chars!";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        rootHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, stake);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle query string with only other parameters")
    void shouldHandleQueryStringWithOnlyOtherParameters() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";

        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "param1=value1&param2=value2");
        setupRequestBody("100");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Missing sessionkey".length());
        assertEquals("Bad Request - Missing sessionkey", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle query string with empty session key parameter")
    void shouldHandleQueryStringWithEmptySessionKeyParameter() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";

        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId, "sessionkey=");
        setupRequestBody("100");

        rootHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Empty sessionkey".length());
        assertEquals("Bad Request - Empty sessionkey", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should demonstrate proper error handling flow")
    void shouldDemonstrateProperErrorHandlingFlow() throws IOException, URISyntaxException {
        // Test a sequence of operations that should trigger different error conditions

        // 1. Test missing session key
        responseOutputStream.reset();
        setupHttpExchange("POST", "/offer123/stake/customer123");
        setupRequestBody("100");
        rootHandler.handle(exchange);
        assertEquals("Bad Request - Missing sessionkey", responseOutputStream.toString());

        // 2. Test empty session key
        responseOutputStream.reset();
        setupHttpExchange("POST", "/offer123/stake/customer123", "sessionkey=");
        setupRequestBody("100");
        rootHandler.handle(exchange);
        assertEquals("Bad Request - Empty sessionkey", responseOutputStream.toString());

        // 3. Test invalid session
        responseOutputStream.reset();
        when(sessionManager.isValidSession("customer123", "invalid-key")).thenReturn(false);
        setupHttpExchange("POST", "/offer123/stake/customer123", "sessionkey=invalid-key");
        setupRequestBody("100");
        rootHandler.handle(exchange);
        assertEquals("Unauthorized - Session expired or invalid", responseOutputStream.toString());

        // 4. Test empty stake
        responseOutputStream.reset();
        when(sessionManager.isValidSession("customer123", "valid-key")).thenReturn(true);
        setupHttpExchange("POST", "/offer123/stake/customer123", "sessionkey=valid-key");
        setupRequestBody("");
        rootHandler.handle(exchange);
        assertEquals("Bad Request - Empty stake", responseOutputStream.toString());

        // 5. Test invalid stake format
        responseOutputStream.reset();
        setupHttpExchange("POST", "/offer123/stake/customer123", "sessionkey=valid-key");
        setupRequestBody("invalid");
        rootHandler.handle(exchange);
        assertEquals("Bad Request - Invalid stake format", responseOutputStream.toString());

        // 6. Test negative stake
        responseOutputStream.reset();
        setupHttpExchange("POST", "/offer123/stake/customer123", "sessionkey=valid-key");
        setupRequestBody("-100");
        rootHandler.handle(exchange);
        assertEquals("Bad Request - Stake must be positive", responseOutputStream.toString());

        // 7. Test zero stake
        responseOutputStream.reset();
        setupHttpExchange("POST", "/offer123/stake/customer123", "sessionkey=valid-key");
        setupRequestBody("0");
        rootHandler.handle(exchange);
        assertEquals("Bad Request - Stake must be positive", responseOutputStream.toString());

        // 8. Finally, test successful stake submission
        responseOutputStream.reset();
        setupHttpExchange("POST", "/offer123/stake/customer123", "sessionkey=valid-key");
        setupRequestBody("100");
        rootHandler.handle(exchange);
        assertEquals("OK", responseOutputStream.toString());
    }
}