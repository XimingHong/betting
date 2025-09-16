package org.betting.manager;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class SessionManager {
    private final ConcurrentHashMap<String, Session> sessions = new ConcurrentHashMap<>();
    private final long sessionExpiryMillis = TimeUnit.MINUTES.toMillis(10);
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    public SessionManager() {
        // clear expired sessions every second

        scheduler.scheduleAtFixedRate(this::cleanExpiredSessions, 1, 1, TimeUnit.SECONDS);
    }

    public String getOrCreateSession(String customerId) {
        synchronized (customerId) {
            long currentTime = System.currentTimeMillis();
            String key = customerId;

            Session existingSession = sessions.get(key);

            if (existingSession != null && !existingSession.isExpired(currentTime)) {
                return existingSession.getSessionKey();
            }

            String newSessionKey = generateSessionKey();
            Session newSession = new Session(newSessionKey, currentTime + sessionExpiryMillis);
            sessions.putIfAbsent(customerId, newSession);

            return newSessionKey;
        }
    }

    public boolean isValidSession(String customerId, String sessionKey) {
        if (customerId == null || sessionKey == null) {
            return false;
        }

        Session session = sessions.get(customerId);
        if (session == null) {
            return false;
        }

        if (session.isExpired(System.currentTimeMillis())) {
            sessions.remove(customerId);
            return false;
        }

        return sessionKey.equals(session.getSessionKey());
    }

    private String generateSessionKey() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static class Session {
        private final String sessionKey;
        private final long expiryTime;


        public Session(String sessionKey, long expiryTime) {
            this.sessionKey = sessionKey;
            this.expiryTime = expiryTime;
        }

        public String getSessionKey() {
            return sessionKey;
        }

        public boolean isExpired(long currentTime) {
            return currentTime > expiryTime;
        }
    }

    private void cleanExpiredSessions() {
        long now = System.currentTimeMillis();
        sessions.entrySet().removeIf(entry -> entry.getValue().expiryTime <= now);
    }

    public void shutdown() {
        scheduler.shutdown();
    }

}