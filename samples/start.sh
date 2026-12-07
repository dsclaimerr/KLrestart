#!/bin/bash
# KLrestart needs a restart script to handle the server restart gracefully.
# This script ensures that when the server stops, it automatically starts again.

while true; do
    echo "Starting server..."
    # Replace 'java -jar server.jar' with your actual startup command
    java -Xms2G -Xmx2G -jar server.jar nogui
    
    echo "Server stopped, restarting in 5 seconds..."
    sleep 5
done
