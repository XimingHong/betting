package org.betting.server;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import org.betting.manager.SessionManager;
import org.betting.manager.StakeManager;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

public class BettingServer {
    private static final int PORT = 8080;
    private static final int STOP_DELAY_SECONDS = 0; // Immediate stop
    
    private final HttpServer server;
    private final SessionManager sessionManager;
    private final StakeManager stakeManager;
    
    public BettingServer() throws IOException {
        this.server = HttpServer.create(new InetSocketAddress(PORT), 0);
        this.sessionManager = new SessionManager();
        this.stakeManager = new StakeManager();
        
        setupHandlers();
        server.setExecutor(Executors.newCachedThreadPool());
    }
    
    private void setupHandlers() {
        server.createContext("/", new RootHandler(sessionManager, stakeManager));
    }
    
    public void start() {
        server.start();
        System.out.println("Betting server started on port " + PORT);
    }
    
    public void stop() {
        try {
            System.out.println("Stopping betting server...");

            // First, shutdown the session manager to prevent new sessions
            if (sessionManager != null) {
                try {
                    sessionManager.shutdown();
                    System.out.println("Session manager shutdown completed");
                } catch (Exception e) {
                    System.err.println("Error shutting down session manager: " + e.getMessage());
                }
            }

            // Stop the HTTP server - this will stop accepting new connections
            // and wait for existing connections to complete (with 0 delay)
            server.stop(STOP_DELAY_SECONDS);
            System.out.println("HTTP server stopped");

            // Give a small delay to ensure clean shutdown
            Thread.sleep(50);

            System.out.println("Betting server stopped successfully");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Server stop interrupted: " + e.getMessage());
        } catch (Exception e) {
            System.err.println("Unexpected error stopping server: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    public static void main(String[] args) throws IOException {
        BettingServer bettingServer = new BettingServer();

        // Add shutdown hook for graceful termination
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\nShutdown signal received, stopping server gracefully...");
            bettingServer.stop();
        }));

        try {
            bettingServer.start();

            // Keep the main thread alive
            System.out.println("Server is running. Press Ctrl+C to stop.");
            Thread.currentThread().join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Main thread interrupted");
        } finally {
            bettingServer.stop();
        }
    }
}

class RootHandler implements HttpHandler {
    private final SessionManager sessionManager;
    private final StakeManager stakeManager;
    
    public RootHandler(SessionManager sessionManager, StakeManager stakeManager) {
        this.sessionManager = sessionManager;
        this.stakeManager = stakeManager;
    }
    
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();
        
        if (path.equals("/")) {
            sendResponse(exchange, 404, "Not Found");
            return;
        }
        
        String[] pathParts = path.substring(1).split("/");
        
        // Handle /<customer_id>/session
        if (pathParts.length == 2 && "session".equals(pathParts[1]) && "GET".equals(method)) {
            handleGetSession(exchange, pathParts[0]);
            return;
        }
        
        // Handle /<offer_id>/stake/<customer_id>?sessionkey=<session_key>
        if (pathParts.length == 3 && "stake".equals(pathParts[1]) && "POST".equals(method)) {
            handlePostStake(exchange, pathParts[0], pathParts[2]);
            return;
        }
        
        // Handle /<offer_id>/highstakes
        if (pathParts.length == 2 && "highstakes".equals(pathParts[1]) && "GET".equals(method)) {
            handleGetHighStakes(exchange, pathParts[0]);
            return;
        }
        
        sendResponse(exchange, 404, "Not Found");
    }
    
    private void handleGetSession(HttpExchange exchange, String customerId) throws IOException {
        try {
            String sessionKey = sessionManager.getOrCreateSession(customerId);
            sendResponse(exchange, 200, sessionKey);
        } catch (Exception e) {
            sendResponse(exchange, 500, "Internal Server Error");
        }
    }
    
    private void handlePostStake(HttpExchange exchange, String offerId, String customerId) throws IOException {
        String query = exchange.getRequestURI().getQuery();
        if (query == null || !query.startsWith("sessionkey=")) {
            sendResponse(exchange, 400, "Bad Request - Missing sessionkey");
            return;
        }
        
        String sessionKey = query.substring("sessionkey=".length());
        if (sessionKey.isEmpty()) {
            sendResponse(exchange, 400, "Bad Request - Empty sessionkey");
            return;
        }
        
        if (!sessionManager.isValidSession(customerId, sessionKey)) {
            sendResponse(exchange, 401, "Unauthorized - Session expired or invalid");
            return;
        }
        
        String requestBody = readRequestBody(exchange);
        if (requestBody == null || requestBody.trim().isEmpty()) {
            sendResponse(exchange, 400, "Bad Request - Empty stake");
            return;
        }
        
        try {
            long stake = Long.parseLong(requestBody.trim());
            if (stake <= 0) {
                sendResponse(exchange, 400, "Bad Request - Stake must be positive");
                return;
            }
            
            stakeManager.submitStake(offerId, customerId, stake);
            sendResponse(exchange, 200, "OK");
        } catch (NumberFormatException e) {
            sendResponse(exchange, 400, "Bad Request - Invalid stake format");
        } catch (IllegalArgumentException e) {
            sendResponse(exchange, 400, "Bad Request - " + e.getMessage());
        } catch (Exception e) {
            sendResponse(exchange, 500, "Internal Server Error");
        }
    }
    
    private void handleGetHighStakes(HttpExchange exchange, String offerId) throws IOException {
        try {
            String highStakes = stakeManager.getHighStakes(offerId, 20);
            sendResponse(exchange, 200, highStakes);
        } catch (Exception e) {
            sendResponse(exchange, 500, "Internal Server Error");
        }
    }
    
    private String extractCustomerIdFromSession(String sessionKey) {
        // In a real implementation, we would need to map session keys to customer IDs
        // For this simplified version, we'll use a fixed mapping approach
        // This should be improved in a production system
        return "customer_" + sessionKey.substring(0, Math.min(8, sessionKey.length()));
    }
    
    private String readRequestBody(HttpExchange exchange) throws IOException {
        java.io.InputStream is = exchange.getRequestBody();
        byte[] buffer = new byte[1024];
        int bytesRead = is.read(buffer);
        if (bytesRead == -1) {
            return null;
        }
        return new String(buffer, 0, bytesRead).trim();
    }
    
    protected void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
        exchange.sendResponseHeaders(statusCode, response.length());
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response.getBytes());
        }
    }
}