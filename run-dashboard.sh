#!/usr/bin/env bash
# ==============================================================================
# ThreadGuard - Operating Systems Thread Safety Analysis Harness Launcher
# Launches the interactive real-time Web Dashboard & REST/SSE Server
# ==============================================================================

set -e

PORT=${1:-8080}
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# Detect project location (either current script dir or standard Documents path)
if [ -d "$SCRIPT_DIR/thread-safety-analysis" ]; then
    PROJECT_DIR="$SCRIPT_DIR"
elif [ -d "$HOME/Documents/ThreadSafetyPBL/thread-safety-analysis" ]; then
    PROJECT_DIR="$HOME/Documents/ThreadSafetyPBL"
else
    echo "Error: Cannot locate ThreadSafetyPBL project directory."
    exit 1
fi

ANALYSIS_DIR="$PROJECT_DIR/thread-safety-analysis"

echo "========================================================================"
echo " Starting ThreadGuard: OS Thread Safety & Resource Pool Analysis"
echo " Project Directory: $PROJECT_DIR"
echo " Target Library:    Apache Commons Pool 2.13.1"
echo " Web UI Dashboard:  http://localhost:$PORT"
echo "========================================================================"

cd "$ANALYSIS_DIR"

# Build classes if needed
mvn compile -DskipTests=true -q

CP="target/classes:$HOME/.m2/repository/org/apache/commons/commons-pool2/2.13.1/commons-pool2-2.13.1.jar:$HOME/.m2/repository/com/google/code/gson/gson/2.11.0/gson-2.11.0.jar"

java -cp "$CP" com.threadguard.App "$PORT"
