package org.betting.manager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Timeout;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SessionManagerTest {

    private SessionManager sessionManager;

    @BeforeEach
    void setUp() {
        sessionManager = new SessionManager();
    }

    @Test
    @DisplayName("Should create new session for new customer")
    void shouldCreateNewSessionForNewCustomer() {
        String customerId = "customer123";
        String sessionKey = sessionManager.getOrCreateSession(customerId);

        assertNotNull(sessionKey, "Session key should not be null");
        assertFalse(sessionKey.isEmpty(), "Session key should not be empty");
        assertEquals(32, sessionKey.length(), "Session key should be 32 characters (UUID without dashes)");
    }

    @Test
    @DisplayName("Should return existing session for same customer")
    void shouldReturnExistingSessionForSameCustomer() {
        String customerId = "customer123";
        String firstSessionKey = sessionManager.getOrCreateSession(customerId);
        String secondSessionKey = sessionManager.getOrCreateSession(customerId);

        assertEquals(firstSessionKey, secondSessionKey, "Should return the same session key for the same customer");
    }

    @Test
    @DisplayName("Should validate existing session")
    void shouldValidateExistingSession() {
        String customerId = "customer123";
        String sessionKey = sessionManager.getOrCreateSession(customerId);

        boolean isValid = sessionManager.isValidSession(customerId, sessionKey);

        assertTrue(isValid, "Should validate existing session");
    }

    @Test
    @DisplayName("Should reject invalid session key")
    void shouldRejectInvalidSessionKey() {
        String customerId = "customer123";
        sessionManager.getOrCreateSession(customerId);

        boolean isValid = sessionManager.isValidSession(customerId, "invalid-session-key");

        assertFalse(isValid, "Should reject invalid session key");
    }

    @Test
    @DisplayName("Should reject session for non-existent customer")
    void shouldRejectSessionForNonExistentCustomer() {
        boolean isValid = sessionManager.isValidSession("nonexistent", "some-session-key");

        assertFalse(isValid, "Should reject session for non-existent customer");
    }

    @Test
    @DisplayName("Should handle null customer ID")
    void shouldHandleNullCustomerId() {
        boolean isValid = sessionManager.isValidSession(null, "some-session-key");

        assertFalse(isValid, "Should handle null customer ID");
    }

    @Test
    @DisplayName("Should handle null session key")
    void shouldHandleNullSessionKey() {
        boolean isValid = sessionManager.isValidSession("customer123", null);

        assertFalse(isValid, "Should handle null session key");
    }

    @Test
    @DisplayName("Should handle both null parameters")
    void shouldHandleBothNullParameters() {
        boolean isValid = sessionManager.isValidSession(null, null);

        assertFalse(isValid, "Should handle both null parameters");
    }

    @Test
    @DisplayName("Should create different sessions for different customers")
    void shouldCreateDifferentSessionsForDifferentCustomers() {
        String customer1 = "customer123";
        String customer2 = "customer456";

        String sessionKey1 = sessionManager.getOrCreateSession(customer1);
        String sessionKey2 = sessionManager.getOrCreateSession(customer2);

        assertNotEquals(sessionKey1, sessionKey2, "Should create different sessions for different customers");
    }

    @Test
    @DisplayName("Should validate sessions independently for different customers")
    void shouldValidateSessionsIndependentlyForDifferentCustomers() {
        String customer1 = "customer123";
        String customer2 = "customer456";

        String sessionKey1 = sessionManager.getOrCreateSession(customer1);
        String sessionKey2 = sessionManager.getOrCreateSession(customer2);

        assertTrue(sessionManager.isValidSession(customer1, sessionKey1));
        assertTrue(sessionManager.isValidSession(customer2, sessionKey2));
        assertFalse(sessionManager.isValidSession(customer1, sessionKey2));
        assertFalse(sessionManager.isValidSession(customer2, sessionKey1));
    }

    @Test
    @DisplayName("Should handle concurrent session creation")
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void shouldHandleConcurrentSessionCreation() throws InterruptedException {
        String customerId = "concurrentCustomer";
        Set<String> sessionKeys = new HashSet<>();
        CountDownLatch latch = new CountDownLatch(10);

        // Create multiple threads trying to get sessions for the same customer
        for (int i = 0; i < 10; i++) {
            new Thread(() -> {
                try {
                    String sessionKey = sessionManager.getOrCreateSession(customerId);
                    synchronized (sessionKeys) {
                        sessionKeys.add(sessionKey);
                    }

                } finally {
                    latch.countDown();
                    sessionManager.shutdown();
                }
            }).start();

        }

        // Wait for all threads to complete
        assertTrue(latch.await(2, TimeUnit.SECONDS), "All threads should complete within timeout");

        // All session keys should be the same
        assertEquals(1, sessionKeys.size(), "All concurrent sessions should return the same key");
    }

    @Test
    @DisplayName("Should generate session keys in correct format")
    void shouldGenerateSessionKeysInCorrectFormat() {
        String customerId = "formatTestCustomer";
        String sessionKey = sessionManager.getOrCreateSession(customerId);

        // Should be 32 characters (UUID without dashes)
        assertEquals(32, sessionKey.length(), "Session key should be 32 characters");

        // Should only contain hexadecimal characters
        assertTrue(sessionKey.matches("[0-9a-f]+"), "Session key should only contain hexadecimal characters");
    }

    @RepeatedTest(5)
    @DisplayName("Should generate unique session keys for different customers")
    void shouldGenerateUniqueSessionKeys() {
        Set<String> sessionKeys = new HashSet<>();

        // Generate multiple session keys for different customers
        for (int i = 0; i < 10; i++) {
            String customerId = "uniqueCustomer" + i;
            String sessionKey = sessionManager.getOrCreateSession(customerId);
            sessionKeys.add(sessionKey);
        }

        // All session keys should be unique
        assertEquals(10, sessionKeys.size(), "All session keys should be unique");
    }

    @Test
    @DisplayName("Should handle session key case sensitivity")
    void shouldHandleSessionKeyCaseSensitivity() {
        String customerId = "caseTestCustomer";
        String sessionKey = sessionManager.getOrCreateSession(customerId);

        // Test with different case
        String upperCaseKey = sessionKey.toUpperCase();
        assertFalse(sessionManager.isValidSession(customerId, upperCaseKey),
                "Should reject session key with different case");
    }

    @Test
    @DisplayName("Should handle empty customer ID")
    void shouldHandleEmptyCustomerId() {
        String sessionKey = sessionManager.getOrCreateSession("");

        assertNotNull(sessionKey, "Should create session for empty customer ID");
        assertTrue(sessionManager.isValidSession("", sessionKey), "Should validate session for empty customer ID");
    }

    @Test
    @DisplayName("Should handle special characters in customer ID")
    void shouldHandleSpecialCharactersInCustomerId() {
        String customerId = "customer_123-test.customer";
        String sessionKey = sessionManager.getOrCreateSession(customerId);

        assertNotNull(sessionKey, "Should create session for customer ID with special characters");
        assertTrue(sessionManager.isValidSession(customerId, sessionKey),
                "Should validate session for customer ID with special characters");
    }

    @Test
    @DisplayName("Should handle very long customer ID")
    void shouldHandleVeryLongCustomerId() {
        String customerId = "verylongcustomerid" + "x".repeat(100);
        String sessionKey = sessionManager.getOrCreateSession(customerId);

        assertNotNull(sessionKey, "Should create session for very long customer ID");
        assertTrue(sessionManager.isValidSession(customerId, sessionKey),
                "Should validate session for very long customer ID");
    }

    @Test
    @DisplayName("Should handle whitespace in customer ID")
    void shouldHandleWhitespaceInCustomerId() {
        String customerId = "customer with spaces";
        String sessionKey = sessionManager.getOrCreateSession(customerId);

        assertNotNull(sessionKey, "Should create session for customer ID with whitespace");
        assertTrue(sessionManager.isValidSession(customerId, sessionKey),
                "Should validate session for customer ID with whitespace");
    }

    @Test
    @DisplayName("Should maintain session consistency under load")
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void shouldMaintainSessionConsistencyUnderLoad() throws InterruptedException {
        int threadCount = 50;
        int operationsPerThread = 100;
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicReference<Exception> exceptionRef = new AtomicReference<>();

        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            new Thread(() -> {
                try {
                    for (int j = 0; j < operationsPerThread; j++) {
                        String customerId = "loadTestCustomer" + (j % 10); // Use 10 different customers
                        String sessionKey = sessionManager.getOrCreateSession(customerId);

                        // Verify session is valid
                        if (!sessionManager.isValidSession(customerId, sessionKey)) {
                            throw new AssertionError("Session should be valid immediately after creation");
                        }

                        // Small delay to simulate real usage
                        Thread.sleep(1);
                    }
                } catch (Exception e) {
                    exceptionRef.set(e);
                } finally {
                    latch.countDown();
                }
            }).start();
        }

        assertTrue(latch.await(25, TimeUnit.SECONDS), "All threads should complete within timeout");
        assertNull(exceptionRef.get(), "No exceptions should occur during load test");
    }
}