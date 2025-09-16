# Betting Odds HTTP Server

A high-performance HTTP server for managing betting odds and stakes with session-based authentication.

## Features

- **Session Management**: 10-minute session expiration with automatic renewal
- **Stake Submission**: Thread-safe stake management with maximum value tracking
- **High Stakes Listing**: CSV format response with top 20 customers by stake
- **High Concurrency**: Optimized for concurrent requests using thread-safe data structures
- **No External Dependencies**: Pure Java implementation using only `com.sun.net.httpserver.HttpServer`

## Architecture

- **Thread-Safe Data Structures**: Uses `ConcurrentHashMap` and `ConcurrentSkipListMap` for optimal concurrency
- **Memory Storage**: All data stored in memory for high performance
- **Session-Based Authentication**: Secure session key validation for stake submissions

## API Endpoints

### 1. Get Session
- **URL**: `/<customer_id>/session`
- **Method**: `GET`
- **Response**: Alphanumeric session key (10-minute expiration)

### 2. Submit Stake
- **URL**: `/<offer_id>/stake/<customer_id>?sessionkey=<session_key>`
- **Method**: `POST`
- **Request Body**: Integer stake amount
- **Response**: `200 OK` or error message

### 3. Get High Stakes
- **URL**: `/<offer_id>/highstakes`
- **Method**: `GET`
- **Response**: CSV format `customer_id=stake,customer_id=stake,...` (top 20, descending order)

## Building and Running

### Compile
```bash
./build.sh
```

### Run Server
```bash
java org.betting.server.BettingServer
```

### Run Tests
```bash
java server.BettingServerTest
```

## Usage Examples

### Get Session
```bash
curl http://localhost:8080/customer123/session
```

### Submit Stake
```bash
curl -X POST -d "100" "http://localhost:8080/offer1/stake/customer123?sessionkey=SESSION_KEY_HERE"
```

### Get High Stakes
```bash
curl http://localhost:8080/offer1/highstakes
```

## Key Implementation Details

### Session Management
- Sessions expire after 10 minutes of inactivity
- Same customer ID returns the same session within the 10-minute window
- Session validation prevents unauthorized stake submissions

### Stake Management
- Each customer can have only one stake per offer
- Multiple submissions for the same offer update to the maximum value
- Thread-safe implementation ensures data consistency under high concurrency

### High Stakes Retrieval
- Returns top 20 customers by stake amount
- Results sorted in descending order by stake value
- CSV format for easy parsing

## Performance Characteristics

- **Memory Usage**: O(n) where n is number of customer-offer combinations
- **Session Lookup**: O(1) average case
- **Stake Submission**: O(log n) for maintaining sorted order
- **High Stakes Query**: O(1) for top 20 results

## Error Handling

- **400 Bad Request**: Invalid parameters, missing session key, invalid stake format
- **401 Unauthorized**: Invalid or expired session
- **404 Not Found**: Invalid endpoint
- **405 Method Not Allowed**: Wrong HTTP method
- **500 Internal Server Error**: Server processing error

## Testing

The included test suite (`server.BettingServerTest`) verifies:
- Session creation and expiration
- Stake submission with valid/invalid sessions
- Maximum stake value tracking
- High stakes listing accuracy
- Multiple customer scenarios