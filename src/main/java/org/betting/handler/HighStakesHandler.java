package org.betting.handler;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import org.betting.manager.StakeManager;

import java.io.IOException;
import java.io.OutputStream;

public class HighStakesHandler implements HttpHandler {
    private final StakeManager stakeManager;
    
    public HighStakesHandler(StakeManager stakeManager) {
        this.stakeManager = stakeManager;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        if (!"GET".equalsIgnoreCase(method)) {
            sendResponse(exchange, 405, "Method Not Allowed");
            return;
        }

        String path = exchange.getRequestURI().getPath();
        // Remove leading/trailing slashes and split
        String[] segments = path.replaceAll("^/+", "").split("/");

        // Expect exactly 2 segments: {offerId}/highstakes
        if (segments.length != 2 || !"highstakes".equals(segments[1]) || segments[0].isEmpty()) {
            sendResponse(exchange, 400, "Bad Request");
            return;
        }

        String offerId = segments[0];
        try {
            String result = stakeManager.getHighStakes(offerId, 20);
            if (result == null) {
                sendResponse(exchange, 500, "Internal Server Error");
            } else {
                sendResponse(exchange, 200, result);
            }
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