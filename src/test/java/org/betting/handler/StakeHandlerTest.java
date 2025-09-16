package org.betting.handler;

import com.sun.net.httpserver.HttpExchange;
import org.betting.manager.SessionManager;
import org.betting.manager.StakeManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.io.*;
import java.net.URI;
import java.net.URISyntaxException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StakeHandlerTest {

    @Mock
    private StakeManager stakeManager;

    @Mock
    private SessionManager sessionManager;

    @Mock
    private HttpExchange exchange;

    private StakeHandler stakeHandler;
    private ByteArrayOutputStream responseOutputStream;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        stakeHandler = new StakeHandler(stakeManager, sessionManager);
        responseOutputStream = new ByteArrayOutputStream();
    }

    private void setupHttpExchange(String method, String path) throws IOException, URISyntaxException {
        when(exchange.getRequestMethod()).thenReturn(method);
        when(exchange.getRequestURI()).thenReturn(new URI("http://localhost:8080" + path));
        when(exchange.getResponseBody()).thenReturn(responseOutputStream);
    }

    private void setupRequestBody(String body) throws IOException {
        ByteArrayInputStream inputStream = new ByteArrayInputStream(body.getBytes());
        when(exchange.getRequestBody()).thenReturn(inputStream);
    }

    @Test
    @DisplayName("Should handle POST stake request successfully")
    void shouldHandlePostStakeRequestSuccessfully() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        stakeHandler.handle(exchange);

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

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Missing sessionkey".length());
        assertEquals("Bad Request - Missing sessionkey", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should reject POST stake request with empty session key")
    void shouldRejectPostStakeRequestWithEmptySessionKey() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";

        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=");
        setupRequestBody("100");

        stakeHandler.handle(exchange);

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
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + invalidSessionKey);
        setupRequestBody("100");

        stakeHandler.handle(exchange);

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
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("");

        stakeHandler.handle(exchange);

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
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("-100");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(401, "Bad Request - Stake must be positive".length());
        assertEquals("Bad Request - Stake must be positive", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should reject POST stake request with zero stake")
    void shouldRejectPostStakeRequestWithZeroStake() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("0");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(401, 36L);
        assertEquals("Bad Request - Stake must be positive", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should reject POST stake request with invalid number format")
    void shouldRejectPostStakeRequestWithInvalidNumberFormat() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("invalid-number");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(401, 34L);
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

        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(401, 30L);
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

        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(500, "Internal Server Error".length());
        assertEquals("Internal Server Error", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should return 405 for non-POST methods")
    void shouldReturn405ForNonPostMethods() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "/offer123/stake/customer123?sessionkey=test");

        stakeHandler.handle(exchange);

        verify(stakeManager, never()).submitStake(anyString(), anyString(), anyLong());
        verify(sessionManager, never()).isValidSession(anyString(), anyString());
        verify(exchange).sendResponseHeaders(405, "Method Not Allowed".length());
        assertEquals("Method Not Allowed", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle PUT method")
    void shouldHandlePutMethod() throws IOException, URISyntaxException {
        setupHttpExchange("PUT", "/offer123/stake/customer123?sessionkey=test");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(405, "Method Not Allowed".length());
        assertEquals("Method Not Allowed", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle DELETE method")
    void shouldHandleDeleteMethod() throws IOException, URISyntaxException {
        setupHttpExchange("DELETE", "/offer123/stake/customer123?sessionkey=test");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(405, "Method Not Allowed".length());
        assertEquals("Method Not Allowed", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle HEAD method")
    void shouldHandleHeadMethod() throws IOException, URISyntaxException {
        setupHttpExchange("HEAD", "/offer123/stake/customer123?sessionkey=test");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(405, "Method Not Allowed".length());
        assertEquals("Method Not Allowed", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle malformed path - too short")
    void shouldHandleMalformedPathTooShort() throws IOException, URISyntaxException {
        setupHttpExchange("POST", "/offer123");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle malformed path - missing offer ID")
    void shouldHandleMalformedPathMissingOfferId() throws IOException, URISyntaxException {
        setupHttpExchange("POST", "//stake/customer123?sessionkey=test");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(401, 41L);
        assertEquals("Unauthorized - Session expired or invalid", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle malformed path - missing customer ID")
    void shouldHandleMalformedPathMissingCustomerId() throws IOException, URISyntaxException {
        setupHttpExchange("POST", "/offer123/stake/?sessionkey=test");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, 11L);
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle empty offer ID")
    void shouldHandleEmptyOfferId() throws IOException, URISyntaxException {
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "//stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        stakeHandler.handle(exchange);

        verify(stakeManager).submitStake("", customerId, stake);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle empty customer ID")
    void shouldHandleEmptyCustomerId() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession("", sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/?sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        stakeHandler.handle(exchange);

        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle whitespace in request body")
    void shouldHandleWhitespaceInRequestBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("  " + stake + "  ");

        stakeHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, stake);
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
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(largeStake));

        stakeHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, largeStake);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle scientific notation in request body")
    void shouldHandleScientificNotationInRequestBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("1e2"); // 100 in scientific notation

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(401, 34L);
        assertEquals("Bad Request - Invalid stake format", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle decimal numbers in request body")
    void shouldHandleDecimalNumbersInRequestBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("100.5");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(401, 34L);
        assertEquals("Bad Request - Invalid stake format", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle boundary value 1")
    void shouldHandleBoundaryValue1() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("1");

        stakeHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, 1L);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }


    @Test
    @DisplayName("Should handle empty query string")
    void shouldHandleEmptyQueryString() throws IOException, URISyntaxException {
        setupHttpExchange("POST", "/offer123/stake/customer123");
        setupRequestBody("100");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Missing sessionkey".length());
        assertEquals("Bad Request - Missing sessionkey", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle query string with other parameters")
    void shouldHandleQueryStringWithOtherParameters() throws IOException, URISyntaxException {
        setupHttpExchange("POST", "/offer123/stake/customer123?otherparam=value");
        setupRequestBody("100");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Missing sessionkey".length());
        assertEquals("Bad Request - Missing sessionkey", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle query string with multiple parameters including sessionkey")
    void shouldHandleQueryStringWithMultipleParametersIncludingSessionkey() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?param1=value1&sessionkey=" + sessionKey + "&param2=value2");
        setupRequestBody(String.valueOf(stake));

        stakeHandler.handle(exchange);


        assertEquals("Bad Request - Missing sessionkey", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle large request body")
    void shouldHandleLargeRequestBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        String largeBody = "1" + "0".repeat(1000); // Very large number

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody(largeBody);

        stakeHandler.handle(exchange);


        assertEquals("Bad Request - Invalid stake format", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle special characters in offer ID")
    void shouldHandleSpecialCharactersInOfferId() throws IOException, URISyntaxException {
        String offerId = "offer_123-test.offer";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        stakeHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, stake);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle special characters in customer ID")
    void shouldHandleSpecialCharactersInCustomerId() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer_123-test.customer";
        String sessionKey = "valid-session-key";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        stakeHandler.handle(exchange);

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
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        stakeHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, stake);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle null session key parameter")
    void shouldHandleNullSessionKeyParameter() throws IOException, URISyntaxException {
        setupHttpExchange("POST", "/offer123/stake/customer123?sessionkey=");
        setupRequestBody("100");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Empty sessionkey".length());
        assertEquals("Bad Request - Empty sessionkey", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle session key with special characters")
    void shouldHandleSessionKeyWithSpecialCharacters() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "session-key_with.special~chars";
        long stake = 100L;

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody(String.valueOf(stake));

        stakeHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, stake);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle path with trailing slash")
    void shouldHandlePathWithTrailingSlash() throws IOException, URISyntaxException {
        setupHttpExchange("POST", "/offer123/stake/customer123/?sessionkey=test");
        setupRequestBody("100");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(401, 41L);
        assertEquals("Unauthorized - Session expired or invalid", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle path with extra segments")
    void shouldHandlePathWithExtraSegments() throws IOException, URISyntaxException {
        setupHttpExchange("POST", "/offer123/stake/customer123/extra?sessionkey=test");
        setupRequestBody("100");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle empty path")
    void shouldHandleEmptyPath() throws IOException, URISyntaxException {
        setupHttpExchange("POST", "");
        setupRequestBody("100");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle root path")
    void shouldHandleRootPath() throws IOException, URISyntaxException {
        setupHttpExchange("POST", "/");
        setupRequestBody("100");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle malformed URI")
    void shouldHandleMalformedUri() {
        // This test verifies that the handler doesn't crash with malformed URIs
        assertDoesNotThrow(() -> {
            try {
                URI malformedUri = new URI("http://localhost:8080/offer123/stake/customer123?sessionkey=test#fragment");
                when(exchange.getRequestURI()).thenReturn(malformedUri);
                when(exchange.getRequestMethod()).thenReturn("POST");
                when(exchange.getRequestBody()).thenReturn(new ByteArrayInputStream("100".getBytes()));
                when(exchange.getResponseBody()).thenReturn(responseOutputStream);

                stakeHandler.handle(exchange);
            } catch (URISyntaxException e) {
                // This is expected if we create a truly malformed URI
            }
        });
    }

    @Test
    @DisplayName("Should handle request body with newlines")
    void shouldHandleRequestBodyWithNewlines() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("100\n");

        stakeHandler.handle(exchange);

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
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("\t100\t");

        stakeHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, 100L);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle request body with mixed whitespace")
    void shouldHandleRequestBodyWithMixedWhitespace() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("  \t  100  \n  ");

        stakeHandler.handle(exchange);

        verify(stakeManager).submitStake(offerId, customerId, 100L);
        verify(exchange).sendResponseHeaders(200, "OK".length());
        assertEquals("OK", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle very long request body")
    void shouldHandleVeryLongRequestBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";
        String veryLongBody = "1" + "0".repeat(10000); // Very very long number

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody(veryLongBody);

        stakeHandler.handle(exchange);


        assertEquals("Bad Request - Invalid stake format", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle request body with only whitespace")
    void shouldHandleRequestBodyWithOnlyWhitespace() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("   \t\n  ");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request - Empty stake".length());
        assertEquals("Bad Request - Empty stake", responseOutputStream.toString());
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
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody(largeBody.toString());

        stakeHandler.handle(exchange);

        assertEquals("Bad Request - Invalid stake format", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle boundary value 0 in request body")
    void shouldHandleBoundaryValue0InRequestBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("0");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(401, 36L);
        assertEquals("Bad Request - Stake must be positive", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle negative boundary value in request body")
    void shouldHandleNegativeBoundaryValueInRequestBody() throws IOException, URISyntaxException {
        String offerId = "offer123";
        String customerId = "customer123";
        String sessionKey = "valid-session-key";

        when(sessionManager.isValidSession(customerId, sessionKey)).thenReturn(true);
        setupHttpExchange("POST", "/" + offerId + "/stake/" + customerId + "?sessionkey=" + sessionKey);
        setupRequestBody("-1");

        stakeHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(401, "Bad Request - Stake must be positive".length());
    }


}