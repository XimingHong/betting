package org.betting.manager;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.atomic.AtomicLong;

public class StakeManager {
    private final ConcurrentHashMap<String, ConcurrentHashMap<String, AtomicLong>> customerStakes = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ConcurrentSkipListMap<Long, Set<String>>> offerStakes = new ConcurrentHashMap<>();
    
    public void submitStake(String offerId, String customerId, long stake) {
        if (offerId == null || customerId == null || stake <= 0) {
            throw new IllegalArgumentException("Invalid stake parameters");
        }
        
        ConcurrentHashMap<String, AtomicLong> offerCustomerStakes = 
            customerStakes.computeIfAbsent(offerId, k -> new ConcurrentHashMap<>());
        
        AtomicLong currentStake = offerCustomerStakes.computeIfAbsent(customerId, k -> new AtomicLong(0));
        
        long oldValue;
        do {
            oldValue = currentStake.get();
            if (oldValue >= stake) {
                break;
            }
        } while (!currentStake.compareAndSet(oldValue, stake));
        
        if (oldValue < stake) {
            updateOfferStakes(offerId, customerId, oldValue, stake);
        }
    }
    
    private void updateOfferStakes(String offerId, String customerId, long oldStake, long newStake) {
        ConcurrentSkipListMap<Long, Set<String>> offerStakeMap = 
            offerStakes.computeIfAbsent(offerId, k -> new ConcurrentSkipListMap<>(Comparator.reverseOrder()));
        
        if (oldStake > 0) {
            Set<String> customers = offerStakeMap.get(oldStake);
            if (customers != null) {
                synchronized (customers) {
                    customers.remove(customerId);
                    if (customers.isEmpty()) {
                        offerStakeMap.remove(oldStake);
                    }
                }
            }
        }
        
        offerStakeMap.compute(newStake, (stake, customers) -> {
            if (customers == null) {
                customers = new HashSet<>();
            }
            synchronized (customers) {
                customers.add(customerId);
            }
            return customers;
        });
    }
    
    public String getHighStakes(String offerId, int limit) {
        if (limit <= 0) {
            limit = 20;
        }
        
        ConcurrentSkipListMap<Long, Set<String>> offerStakeMap = offerStakes.get(offerId);
        if (offerStakeMap == null || offerStakeMap.isEmpty()) {
            return "";
        }
        
        ConcurrentHashMap<String, AtomicLong> offerCustomerStakes = customerStakes.get(offerId);
        if (offerCustomerStakes == null) {
            return "";
        }
        
        List<String> result = new ArrayList<>();
        int count = 0;
        
        for (Map.Entry<Long, Set<String>> entry : offerStakeMap.entrySet()) {
            Long stake = entry.getKey();
            Set<String> customers = entry.getValue();
            
            synchronized (customers) {
                for (String customerId : customers) {
                    if (count >= limit) {
                        break;
                    }
                    result.add(customerId + "=" + stake);
                    count++;
                }
            }
            
            if (count >= limit) {
                break;
            }
        }
        
        return String.join(",", result);
    }
    
    public boolean hasOffer(String offerId) {
        return customerStakes.containsKey(offerId);
    }
}