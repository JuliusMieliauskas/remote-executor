#!/bin/bash

# --- CONFIGURATION ---
#API_URL="http://localhost:8080/api/tasks"
API_URL="http://34.254.249.19:8080/api/tasks"

# --- HELPER FUNCTIONS ---

function parse_json() {
    local RESPONSE=$1
    local KEY=$2
    echo "$RESPONSE" | jq -r --arg key "$KEY" '.[$key] // ""'
}

function submit_task() {
    local SCRIPT=$1
    local DESC=$2

    echo "Submitting: $DESC" >&2
    # Using multipart form upload
    # We create a temp file for the script
    echo "$SCRIPT" > temp_script.sh

    RESPONSE=$(curl -s -X POST -H "Content-Type: multipart/form-data" \
        -F "file=@temp_script.sh" \
        -F "cpuCount=0.5" \
        "$API_URL")

#    echo "Response: $RESPONSE" >&2

    TASK_ID=$(parse_json "$RESPONSE" "taskId")
    rm temp_script.sh
    echo "$TASK_ID"
}

function poll_task_once() {
    local TASK_ID=$1
    local WITH_LOGS=$2

    RESPONSE=$(curl -s -X GET "$API_URL/$TASK_ID")
    STATUS=$(parse_json "$RESPONSE" "status")

    echo "Task $TASK_ID Status: $STATUS"

    if [[ "$WITH_LOGS" == "true" ]]; then
        OUTPUT=$(parse_json "$RESPONSE" "outputLog")
        if [[ -n "$OUTPUT" ]]; then
            echo "Output Logs for $TASK_ID:"
            echo "---------------------------------------------------"
            echo -e "$OUTPUT"
            echo "---------------------------------------------------"
        else
            echo "Output Logs for $TASK_ID: <none>"
        fi
    fi
}

# --- THE DEMO EXECUTION ---

echo "=========================================="
echo "      REMOTE EXECUTOR LIVE DEMO"
echo "=========================================="
echo ""

echo "Starting three tasks with different runtimes (one will fail)..."
TASK_ID1=$(submit_task "sleep 7; echo 'Hello World! Task 1 Done'" "Task 1 (7s run)")
TASK_ID2=$(submit_task "sleep 10; echo 'Hello World! Task 2 Done'" "Task 2 (10s run)")
TASK_ID3=$(submit_task "echo '[fail_task] Starting failing script'; echo '[fail_task] This is a stdout log line'; echo '[fail_task] Simulated error: something went wrong' 1>&2; echo '[fail_task] Exiting with code 42' 1>&2; exit 42" "Task 3 (intentional failure, exit 42)")

echo "Received Task IDs: $TASK_ID1, $TASK_ID2, $TASK_ID3"

echo ""
echo "Waiting 8 seconds before first status poll..."
sleep 8
echo "First status poll (status only):"
poll_task_once "$TASK_ID1" "false"
poll_task_once "$TASK_ID2" "false"
poll_task_once "$TASK_ID3" "false"

echo ""
echo "Waiting 3 seconds before second status poll..."
sleep 3
echo "Second status poll (with logs):"
poll_task_once "$TASK_ID1" "true"
poll_task_once "$TASK_ID2" "true"
poll_task_once "$TASK_ID3" "true"

echo ""
echo "=========================================="
echo "      DEMO COMPLETE"
echo "=========================================="
