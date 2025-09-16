package org.betting.manager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Timeout;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StakeManagerTest {

    private StakeManager stakeManager;

    @BeforeEach
    void setUp() {
        stakeManager = new StakeManager();
    }

    @Test
    @DisplayName("Should submit valid stake")
    void shouldSubmitValidStake() {
        String offerId = "offer123";
        String customerId = "customer123";
        long stake = 100L;

        assertDoesNotThrow(() -> stakeManager.submitStake(offerId, customerId, stake));
    }

    @Test
    @DisplayName("Should reject null offer ID")
    void shouldRejectNullOfferId() {
        String customerId = "customer123";
        long stake = 100L;

        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> stakeManager.submitStake(null, customerId, stake)
        );

        assertEquals("Invalid stake parameters", exception.getMessage());
    }

    @Test
    @DisplayName("Should reject null customer ID")
    void shouldRejectNullCustomerId() {
        String offerId = "offer123";
        long stake = 100L;

        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> stakeManager.submitStake(offerId, null, stake)
        );

        assertEquals("Invalid stake parameters", exception.getMessage());
    }

    @Test
    @DisplayName("Should reject zero stake")
    void shouldRejectZeroStake() {
        String offerId = "offer123";
        String customerId = "customer123";
        long stake = 0L;

        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> stakeManager.submitStake(offerId, customerId, stake)
        );

        assertEquals("Invalid stake parameters", exception.getMessage());
    }

    @Test
    @DisplayName("Should reject negative stake")
    void shouldRejectNegativeStake() {
        String offerId = "offer123";
        String customerId = "customer123";
        long stake = -100L;

        IllegalArgumentException exception = assertThrows(
            IllegalArgumentException.class,
            () -> stakeManager.submitStake(offerId, customerId, stake)
        );

        assertEquals("Invalid stake parameters", exception.getMessage());
    }

    @Test
    @DisplayName("Should update stake when new stake is higher")
    void shouldUpdateStakeWhenNewStakeIsHigher() {
        String offerId = "offer123";
        String customerId = "customer123";

        stakeManager.submitStake(offerId, customerId, 100L);
        stakeManager.submitStake(offerId, customerId, 200L);

        String highStakes = stakeManager.getHighStakes(offerId, 10);
        assertEquals("customer123=200", highStakes);
    }

    @Test
    @DisplayName("Should not update stake when new stake is lower")
    void shouldNotUpdateStakeWhenNewStakeIsLower() {
        String offerId = "offer123";
        String customerId = "customer123";

        stakeManager.submitStake(offerId, customerId, 200L);
        stakeManager.submitStake(offerId, customerId, 100L);

        String highStakes = stakeManager.getHighStakes(offerId, 10);
        assertEquals("customer123=200", highStakes);
    }

    @Test
    @DisplayName("Should not update stake when new stake is equal")
    void shouldNotUpdateStakeWhenNewStakeIsEqual() {
        String offerId = "offer123";
        String customerId = "customer123";

        stakeManager.submitStake(offerId, customerId, 100L);
        stakeManager.submitStake(offerId, customerId, 100L);

        String highStakes = stakeManager.getHighStakes(offerId, 10);
        assertEquals("customer123=100", highStakes);
    }

    @Test
    @DisplayName("Should return empty string for non-existent offer")
    void shouldReturnEmptyStringForNonExistentOffer() {
        String highStakes = stakeManager.getHighStakes("nonexistent", 10);

        assertEquals("", highStakes);
    }

    @Test
    @DisplayName("Should return empty string for offer with no stakes")
    void shouldReturnEmptyStringForOfferWithNoStakes() {
        String offerId = "offer123";

        // Don't add any stakes, just check the offer
        String highStakes = stakeManager.getHighStakes(offerId, 10);
        assertEquals("", highStakes);
    }

    @Test
    @DisplayName("Should return high stakes in descending order")
    void shouldReturnHighStakesInDescendingOrder() {
        String offerId = "offer123";

        stakeManager.submitStake(offerId, "customer1", 100L);
        stakeManager.submitStake(offerId, "customer2", 300L);
        stakeManager.submitStake(offerId, "customer3", 200L);
        stakeManager.submitStake(offerId, "customer4", 400L);

        String highStakes = stakeManager.getHighStakes(offerId, 10);
        assertEquals("customer4=400,customer2=300,customer3=200,customer1=100", highStakes);
    }

    @Test
    @DisplayName("Should respect limit parameter")
    void shouldRespectLimitParameter() {
        String offerId = "offer123";

        stakeManager.submitStake(offerId, "customer1", 100L);
        stakeManager.submitStake(offerId, "customer2", 300L);
        stakeManager.submitStake(offerId, "customer3", 200L);

        String highStakes = stakeManager.getHighStakes(offerId, 2);
        assertEquals("customer2=300,customer3=200", highStakes);
    }

    @Test
    @DisplayName("Should use default limit when limit is zero")
    void shouldUseDefaultLimitWhenLimitIsZero() {
        String offerId = "offer123";

        for (int i = 1; i <= 25; i++) {
            stakeManager.submitStake(offerId, "customer" + i, i * 10L);
        }

        String highStakes = stakeManager.getHighStakes(offerId, 0);
        String[] parts = highStakes.split(",");
        assertEquals(20, parts.length); // Default limit is 20
    }

    @Test
    @DisplayName("Should use default limit when limit is negative")
    void shouldUseDefaultLimitWhenLimitIsNegative() {
        String offerId = "offer123";

        for (int i = 1; i <= 25; i++) {
            stakeManager.submitStake(offerId, "customer" + i, i * 10L);
        }

        String highStakes = stakeManager.getHighStakes(offerId, -5);
        String[] parts = highStakes.split(",");
        assertEquals(20, parts.length); // Default limit is 20
    }

    @Test
    @DisplayName("Should handle multiple offers independently")
    void shouldHandleMultipleOffersIndependently() {
        String offer1 = "offer1";
        String offer2 = "offer2";
        String customer1 = "customer1";
        String customer2 = "customer2";

        stakeManager.submitStake(offer1, customer1, 100L);
        stakeManager.submitStake(offer1, customer2, 200L);
        stakeManager.submitStake(offer2, customer1, 300L);
        stakeManager.submitStake(offer2, customer2, 400L);

        String highStakes1 = stakeManager.getHighStakes(offer1, 10);
        String highStakes2 = stakeManager.getHighStakes(offer2, 10);

        assertEquals("customer2=200,customer1=100", highStakes1);
        assertEquals("customer2=400,customer1=300", highStakes2);
    }

    @Test
    @DisplayName("Should handle same customer across different offers")
    void shouldHandleSameCustomerAcrossDifferentOffers() {
        String customer = "customer1";

        stakeManager.submitStake("offer1", customer, 100L);
        stakeManager.submitStake("offer2", customer, 200L);

        String highStakes1 = stakeManager.getHighStakes("offer1", 10);
        String highStakes2 = stakeManager.getHighStakes("offer2", 10);

        assertEquals("customer1=100", highStakes1);
        assertEquals("customer1=200", highStakes2);
    }

    @Test
    @DisplayName("Should check if offer exists")
    void shouldCheckIfOfferExists() {
        String offerId = "offer123";
        String customerId = "customer123";

        assertFalse(stakeManager.hasOffer(offerId));

        stakeManager.submitStake(offerId, customerId, 100L);

        assertTrue(stakeManager.hasOffer(offerId));
        assertFalse(stakeManager.hasOffer("nonexistent"));
    }

    @Test
    @DisplayName("Should handle concurrent stake submissions")
    @Timeout(value = 10, unit = TimeUnit.SECONDS)
    void shouldHandleConcurrentStakeSubmissions() throws InterruptedException {
        String offerId = "offer123";
        int numThreads = 10;
        int stakesPerThread = 100;
        CountDownLatch latch = new CountDownLatch(numThreads);
        AtomicInteger successCount = new AtomicInteger(0);

        for (int i = 0; i < numThreads; i++) {
            final int threadId = i;
            new Thread(() -> {
                try {
                    for (int j = 0; j < stakesPerThread; j++) {
                        String customerId = "customer" + threadId;
                        long stake = (threadId + 1) * 10L + j;
                        try {
                            stakeManager.submitStake(offerId, customerId, stake);
                            successCount.incrementAndGet();
                        } catch (IllegalArgumentException e) {
                            // Expected for stakes <= 0
                        }
                    }
                } finally {
                    latch.countDown();
                }
            }).start();
        }

        assertTrue(latch.await(8, TimeUnit.SECONDS), "All threads should complete within timeout");

        String highStakes = stakeManager.getHighStakes(offerId, 10);
        assertNotNull(highStakes);
        assertFalse(highStakes.isEmpty());
        assertTrue(successCount.get() > 0, "Some stake submissions should succeed");
    }

    @Test
    @DisplayName("Should handle large stake values")
    void shouldHandleLargeStakeValues() {
        String offerId = "offer123";
        String customerId = "customer123";
        long largeStake = Long.MAX_VALUE / 2;

        assertDoesNotThrow(() -> stakeManager.submitStake(offerId, customerId, largeStake));

        String highStakes = stakeManager.getHighStakes(offerId, 10);
        assertEquals(customerId + "=" + largeStake, highStakes);
    }

    @Test
    @DisplayName("Should handle empty offer ID")
    void shouldHandleEmptyOfferId() {
        String customerId = "customer123";
        long stake = 100L;

        assertDoesNotThrow(() -> stakeManager.submitStake("", customerId, stake));

        String highStakes = stakeManager.getHighStakes("", 10);
        assertEquals(customerId + "=100", highStakes);
    }

    @Test
    @DisplayName("Should handle empty customer ID")
    void shouldHandleEmptyCustomerId() {
        String offerId = "offer123";
        long stake = 100L;

        assertDoesNotThrow(() -> stakeManager.submitStake(offerId, "", stake));

        String highStakes = stakeManager.getHighStakes(offerId, 10);
        assertEquals("=100", highStakes);
    }

    @Test
    @DisplayName("Should handle special characters in IDs")
    void shouldHandleSpecialCharactersInIds() {
        String offerId = "offer_123-test.offer";
        String customerId = "customer_456-test.customer";
        long stake = 100L;

        assertDoesNotThrow(() -> stakeManager.submitStake(offerId, customerId, stake));

        String highStakes = stakeManager.getHighStakes(offerId, 10);
        assertEquals(customerId + "=100", highStakes);
    }

    @Test
    @DisplayName("Should handle unicode characters in IDs")
    void shouldHandleUnicodeCharactersInIds() {
        String offerId = "оффер123"; // Cyrillic
        String customerId = "客户456"; // Chinese
        long stake = 100L;

        assertDoesNotThrow(() -> stakeManager.submitStake(offerId, customerId, stake));

        String highStakes = stakeManager.getHighStakes(offerId, 10);
        assertEquals(customerId + "=100", highStakes);
    }

    @Test
    @DisplayName("Should handle customers with same stake")
    void shouldHandleCustomersWithSameStake() {
        String offerId = "offer123";

        stakeManager.submitStake(offerId, "customer1", 100L);
        stakeManager.submitStake(offerId, "customer2", 100L);
        stakeManager.submitStake(offerId, "customer3", 100L);

        String highStakes = stakeManager.getHighStakes(offerId, 10);

        // All customers should be included since they have the same stake
        assertTrue(highStakes.contains("customer1=100"));
        assertTrue(highStakes.contains("customer2=100"));
        assertTrue(highStakes.contains("customer3=100"));
    }

    @Test
    @DisplayName("Should handle very large number of customers")
    void shouldHandleVeryLargeNumberOfCustomers() {
        String offerId = "offer123";
        int customerCount = 1000;

        for (int i = 1; i < customerCount; i++) {
            stakeManager.submitStake(offerId, "customer" + i, i * 10L);
        }

        String highStakes = stakeManager.getHighStakes(offerId, 20);
        String[] parts = highStakes.split(",");
        assertEquals(20, parts.length);

        // Verify they are in descending order
        for (int i = 0; i < parts.length - 1; i++) {
            long currentStake = Long.parseLong(parts[i].split("=")[1]);
            long nextStake = Long.parseLong(parts[i + 1].split("=")[1]);
            assertTrue(currentStake >= nextStake, "Stakes should be in descending order");
        }
    }

    @Test
    @DisplayName("Should return empty string when limit is 1 and no stakes exist")
    void shouldReturnEmptyStringWhenLimitIs1AndNoStakesExist() {
        String highStakes = stakeManager.getHighStakes("nonexistent", 1);
        assertEquals("", highStakes);
    }

    @Test
    @DisplayName("Should handle boundary values")
    void shouldHandleBoundaryValues() {
        String offerId = "offer123";
        String customerId = "customer123";

        // Test with stake value of 1 (minimum valid)
        assertDoesNotThrow(() -> stakeManager.submitStake(offerId, customerId, 1L));
        String highStakes = stakeManager.getHighStakes(offerId, 10);
        assertEquals(customerId + "=1", highStakes);
    }
}