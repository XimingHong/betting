package org.betting.handler;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import org.betting.manager.SessionManager;

import java.io.IOException;
import java.io.OutputStream;

public class SessionHandler implements HttpHandler {
    private final SessionManager sessionManager;
    
    public SessionHandler(SessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }
    
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "Method Not Allowed");
            return;
        }
        
        String path = exchange.getRequestURI().getPath();
        String[] pathParts = path.split("/");
        
        if (pathParts.length != 3) {
            sendResponse(exchange, 400, "Bad Request");
            return;
        }
        
        String customerId = pathParts[1];
        if (customerId == null || customerId.trim().isEmpty()) {
            sendResponse(exchange, 400, "Bad Request");
            return;
        }
        
        try {
            String sessionKey = sessionManager.getOrCreateSession(customerId);
            sendResponse(exchange, 200, sessionKey);
        } catch (Exception e) {
            sendResponse(exchange, 500, "Internal Server Error");
        }
    }
    
    private void sendResponse(HttpExchange exchange, int statusCode, String response) throws IOException {
        exchange.sendResponseHeaders(statusCode, response.length());
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response.getBytes());
        }
    }
}