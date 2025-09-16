#!/bin/bash

echo "=== Betting Odds HTTP Server Demo ==="
echo ""

# Start the server in background
echo "Starting server..."
java BettingServer &
SERVER_PID=$!

# Wait for server to start
sleep 2

echo "Server started with PID: $SERVER_PID"
echo ""

# Demo the API
echo "=== API Demo ==="
echo ""

# 1. Get session
echo "1. Getting session for customer123..."
SESSION_KEY=$(curl -s http://localhost:8080/customer123/session)
echo "Session key: $SESSION_KEY"
echo ""

# 2. Submit stake
echo "2. Submitting stake of 100..."
curl -X POST -d "100" "http://localhost:8080/offer1/stake/customer123?sessionkey=$SESSION_KEY"
echo ""

# 3. Submit higher stake (should update)
echo "3. Submitting higher stake of 200..."
curl -X POST -d "200" "http://localhost:8080/offer1/stake/customer123?sessionkey=$SESSION_KEY"
echo ""

# 4. Get high stakes
echo "4. Getting high stakes..."
curl -s http://localhost:8080/offer1/highstakes
echo ""

# 5. Multiple customers
echo "5. Adding more customers..."
SESSION_KEY2=$(curl -s http://localhost:8080/customer456/session)
curl -X POST -d "150" "http://localhost:8080/offer1/stake/customer456?sessionkey=$SESSION_KEY2"

SESSION_KEY3=$(curl -s http://localhost:8080/customer789/session)
curl -X POST -d "300" "http://localhost:8080/offer1/stake/customer789?sessionkey=$SESSION_KEY3"

# Final high stakes
echo "Final high stakes:"
curl -s http://localhost:8080/offer1/highstakes
echo ""

# Cleanup
echo ""
echo "Stopping server..."
kill $SERVER_PID

echo "Demo completed!"