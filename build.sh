#!/bin/bash

echo "Compiling Betting Server..."
javac -cp . *.java

if [ $? -eq 0 ]; then
    echo "Compilation successful!"
    echo ""
    echo "To run the server:"
    echo "  java BettingServer"
    echo ""
    echo "To run tests:"
    echo "  java BettingServerTest"
    echo ""
    echo "Example API calls:"
    echo "  Get session: curl http://localhost:8080/customer123/session"
    echo "  Submit stake: curl -X POST -d \"100\" \"http://localhost:8080/offer1/stake/customer123?sessionkey=SESSION_KEY\""
    echo "  Get high stakes: curl http://localhost:8080/offer1/highstakes"
else
    echo "Compilation failed!"
    exit 1
fi