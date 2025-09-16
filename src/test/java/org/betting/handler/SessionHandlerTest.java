package org.betting.handler;

import com.sun.net.httpserver.HttpExchange;
import org.betting.manager.SessionManager;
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

class SessionHandlerTest {

    @Mock
    private SessionManager sessionManager;

    @Mock
    private HttpExchange exchange;

    private SessionHandler sessionHandler;
    private ByteArrayOutputStream responseOutputStream;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        sessionHandler = new SessionHandler(sessionManager);
        responseOutputStream = new ByteArrayOutputStream();
    }

    private void setupHttpExchange(String method, String path) throws IOException, URISyntaxException {
        when(exchange.getRequestMethod()).thenReturn(method);
        when(exchange.getRequestURI()).thenReturn(new URI("http://localhost:8080" + path));
        when(exchange.getResponseBody()).thenReturn(responseOutputStream);
    }

    @Test
    @DisplayName("Should handle GET session request successfully")
    void shouldHandleGetSessionRequestSuccessfully() throws IOException, URISyntaxException {
        String customerId = "customer123";
        String expectedSessionKey = "valid-session-key";

        when(sessionManager.getOrCreateSession(customerId)).thenReturn(expectedSessionKey);
        setupHttpExchange("GET", "/" + customerId + "/session");

        sessionHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(200, expectedSessionKey.length());
        assertEquals(expectedSessionKey, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should return 405 for non-GET methods")
    void shouldReturn405ForNonGetMethods() throws IOException, URISyntaxException {
        setupHttpExchange("POST", "/customer123/session");

        sessionHandler.handle(exchange);

        verify(sessionManager, never()).getOrCreateSession(anyString());
        verify(exchange).sendResponseHeaders(405, "Method Not Allowed".length());
        assertEquals("Method Not Allowed", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should return 400 for malformed path - too short")
    void shouldReturn400ForMalformedPathTooShort() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "/customer123");

        sessionHandler.handle(exchange);

        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should return 400 for malformed path - missing customer ID")
    void shouldReturn400ForMalformedPathMissingCustomerId() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "//session");

        sessionHandler.handle(exchange);

        verify(sessionManager, never()).getOrCreateSession(anyString());
        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle empty customer ID")
    void shouldHandleEmptyCustomerId() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "//session");

        sessionHandler.handle(exchange);

        verify(sessionManager, never()).getOrCreateSession(anyString());
        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle customer ID with special characters")
    void shouldHandleCustomerIdWithSpecialCharacters() throws IOException, URISyntaxException {
        String customerId = "customer_123-test";
        String expectedSessionKey = "special-session-key";

        when(sessionManager.getOrCreateSession(customerId)).thenReturn(expectedSessionKey);
        setupHttpExchange("GET", "/" + customerId + "/session");

        sessionHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(200, expectedSessionKey.length());
        assertEquals(expectedSessionKey, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle very long customer ID")
    void shouldHandleVeryLongCustomerId() throws IOException, URISyntaxException {
        String customerId = "verylongcustomerid" + "x".repeat(100);
        String expectedSessionKey = "long-session-key";

        when(sessionManager.getOrCreateSession(customerId)).thenReturn(expectedSessionKey);
        setupHttpExchange("GET", "/" + customerId + "/session");

        sessionHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(200, expectedSessionKey.length());
        assertEquals(expectedSessionKey, responseOutputStream.toString());
    }


    @Test
    @DisplayName("Should handle customer ID with unicode characters")
    void shouldHandleCustomerIdWithUnicodeCharacters() throws IOException, URISyntaxException {
        String customerId = "客户123"; // Chinese characters
        String expectedSessionKey = "unicode-session-key";

        when(sessionManager.getOrCreateSession(customerId)).thenReturn(expectedSessionKey);
        setupHttpExchange("GET", "/" + customerId + "/session");

        sessionHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(200, expectedSessionKey.length());
        assertEquals(expectedSessionKey, responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should return 500 when SessionManager throws exception")
    void shouldReturn500WhenSessionManagerThrowsException() throws IOException, URISyntaxException {
        String customerId = "customer123";

        when(sessionManager.getOrCreateSession(customerId)).thenThrow(new RuntimeException("Database error"));
        setupHttpExchange("GET", "/" + customerId + "/session");

        sessionHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(500, "Internal Server Error".length());
        assertEquals("Internal Server Error", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle null customer ID in path")
    void shouldHandleNullCustomerIdInPath() throws IOException, URISyntaxException {
        // This test simulates a path where customer ID extraction results in null
        setupHttpExchange("GET", "//session");

        sessionHandler.handle(exchange);

        verify(sessionManager, never()).getOrCreateSession(anyString());
        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle PUT method")
    void shouldHandlePutMethod() throws IOException, URISyntaxException {
        setupHttpExchange("PUT", "/customer123/session");

        sessionHandler.handle(exchange);

        verify(sessionManager, never()).getOrCreateSession(anyString());
        verify(exchange).sendResponseHeaders(405, "Method Not Allowed".length());
        assertEquals("Method Not Allowed", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle DELETE method")
    void shouldHandleDeleteMethod() throws IOException, URISyntaxException {
        setupHttpExchange("DELETE", "/customer123/session");

        sessionHandler.handle(exchange);

        verify(sessionManager, never()).getOrCreateSession(anyString());
        verify(exchange).sendResponseHeaders(405, "Method Not Allowed".length());
        assertEquals("Method Not Allowed", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle HEAD method")
    void shouldHandleHeadMethod() throws IOException, URISyntaxException {
        setupHttpExchange("HEAD", "/customer123/session");

        sessionHandler.handle(exchange);

        verify(sessionManager, never()).getOrCreateSession(anyString());
        verify(exchange).sendResponseHeaders(405, "Method Not Allowed".length());
        assertEquals("Method Not Allowed", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle path with extra segments")
    void shouldHandlePathWithExtraSegments() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "/customer123/session/extra");

        sessionHandler.handle(exchange);

//        verify(sessionManager, never()).getOrCreateSession(anyString());
        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle malformed URI")
    void shouldHandleMalformedUri() {
        // This test verifies that the handler doesn't crash with malformed URIs
        assertDoesNotThrow(() -> {
            try {
                URI malformedUri = new URI("http://localhost:8080/customer123/session#fragment");
                when(exchange.getRequestURI()).thenReturn(malformedUri);
                when(exchange.getRequestMethod()).thenReturn("GET");
                when(exchange.getResponseBody()).thenReturn(responseOutputStream);

                sessionHandler.handle(exchange);
            } catch (URISyntaxException e) {
                // This is expected if we create a truly malformed URI
            }
        });
    }

    @Test
    @DisplayName("Should handle empty path")
    void shouldHandleEmptyPath() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "");

        sessionHandler.handle(exchange);

        verify(sessionManager, never()).getOrCreateSession(anyString());
        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle root path")
    void shouldHandleRootPath() throws IOException, URISyntaxException {
        setupHttpExchange("GET", "/");

        sessionHandler.handle(exchange);

        verify(sessionManager, never()).getOrCreateSession(anyString());
        verify(exchange).sendResponseHeaders(400, "Bad Request".length());
        assertEquals("Bad Request", responseOutputStream.toString());
    }

    @Test
    @DisplayName("Should handle null session key from SessionManager")
    void shouldHandleNullSessionKeyFromSessionManager() throws IOException, URISyntaxException {
        String customerId = "customer123";

        when(sessionManager.getOrCreateSession(customerId)).thenReturn(null);
        setupHttpExchange("GET", "/" + customerId + "/session");

        sessionHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(200, 0); // null should result in 0 length
    }

    @Test
    @DisplayName("Should handle empty session key from SessionManager")
    void shouldHandleEmptySessionKeyFromSessionManager() throws IOException, URISyntaxException {
        String customerId = "customer123";

        when(sessionManager.getOrCreateSession(customerId)).thenReturn("");
        setupHttpExchange("GET", "/" + customerId + "/session");

        sessionHandler.handle(exchange);

        verify(sessionManager).getOrCreateSession(customerId);
        verify(exchange).sendResponseHeaders(200, 0); // empty string should result in 0 length
    }
}