package org.betting.handler;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import org.betting.manager.SessionManager;
import org.betting.manager.StakeManager;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class StakeHandler implements HttpHandler {
    private final StakeManager stakeManager;
    private final SessionManager sessionManager;
    
    public StakeHandler(StakeManager stakeManager, SessionManager sessionManager) {
        this.stakeManager = stakeManager;
        this.sessionManager = sessionManager;
    }
    
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (!"POST".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "Method Not Allowed");
            return;
        }
        
        String path = exchange.getRequestURI().getPath();
        // Remove leading slash and split
        String cleanPath = path.startsWith("/") ? path.substring(1) : path;
        String[] pathParts = cleanPath.split("/");

        if (pathParts.length != 3 || !"stake".equals(pathParts[1])) {
            sendResponse(exchange, 400, "Bad Request");
            return;
        }

        String offerId = pathParts[0];
        String customerId = pathParts[2];
        
        String sessionKey = exchange.getRequestURI().getQuery();
        
        if (sessionKey == null || !sessionKey.startsWith("sessionkey=")) {
            sendResponse(exchange, 400, "Bad Request - Missing sessionkey");
            return;
        }
        
        sessionKey = sessionKey.substring("sessionkey=".length());
        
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
                sendResponse(exchange, 401, "Bad Request - Stake must be positive");
                return;
            }
            
            stakeManager.submitStake(offerId, customerId, stake);
            sendResponse(exchange, 200, "OK");
        } catch (NumberFormatException e) {
            sendResponse(exchange, 401, "Bad Request - Invalid stake format");
        } catch (IllegalArgumentException e) {
            sendResponse(exchange, 401, "Bad Request - " + e.getMessage());
        } catch (Exception e) {
            sendResponse(exchange, 500, "Internal Server Error");
        }
    }
    
    private String readRequestBody(HttpExchange exchange) throws IOException {
        InputStream is = exchange.getRequestBody();
        byte[] buffer = new byte[1024];
        int bytesRead = is.read(buffer);
        if (bytesRead == -1) {
            return null;
        }
        return new String(buffer, 0, bytesRead).trim();
    }
    
    private void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
        exchange.sendResponseHeaders(statusCode, response.length());
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response.getBytes());
        }
    }
}