#!/bin/bash

# Usage: ./start_test_load.sh [config_file]
# If config_file is relative path, it will be relative to current directory
# If config_file is absolute path, it will be used as-is
CONFIG_FILE=${1:-"load_config.conf"}

# If relative path, make it relative to script directory
if [[ "$CONFIG_FILE" != /* ]]; then
    SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
    CONFIG_FILE="$SCRIPT_DIR/$CONFIG_FILE"
fi

# Default values
DEFAULT_TOTAL_QPS=4000
DEFAULT_CONNECTIONS=400
DEFAULT_SELECT_PER_SEC=400
DEFAULT_INSERT_PER_SEC=200
DEFAULT_UPDATE_2K_PER_SEC=3000
DEFAULT_UPDATE_60K_PER_SEC=400

# Number of test instances
TEST_INSTANCES=2

if [[ ! -f "$CONFIG_FILE" ]]; then
    echo "Error: Configuration file '$CONFIG_FILE' not found!"
    echo "Usage: $0 [config_file]"
    echo "Default config file: load_config.conf (in script directory)"
    echo "You can use absolute path: /path/to/config.conf"
    echo "Or relative path: ./my_config.conf"
    exit 1
fi

echo "=== Configurable Load Test ==="
echo "Using configuration file: $CONFIG_FILE"
echo ""

# Load configuration from file and apply defaults
source "$CONFIG_FILE"

TOTAL_QPS=${TOTAL_QPS:-$DEFAULT_TOTAL_QPS}
CONNECTIONS=${CONNECTIONS:-$DEFAULT_CONNECTIONS}
SELECT_PER_SEC=${SELECT_PER_SEC:-$DEFAULT_SELECT_PER_SEC}
INSERT_PER_SEC=${INSERT_PER_SEC:-$DEFAULT_INSERT_PER_SEC}
UPDATE_2K_PER_SEC=${UPDATE_2K_PER_SEC:-$DEFAULT_UPDATE_2K_PER_SEC}
UPDATE_60K_PER_SEC=${UPDATE_60K_PER_SEC:-$DEFAULT_UPDATE_60K_PER_SEC}

echo "Configuration loaded:"
echo "Total QPS: $TOTAL_QPS"
echo "Total Connections: $CONNECTIONS"
echo "SELECT/sec: $SELECT_PER_SEC"
echo "INSERT/sec: $INSERT_PER_SEC"
echo "UPDATE 2K/sec: $UPDATE_2K_PER_SEC"
echo "UPDATE 60K/sec: $UPDATE_60K_PER_SEC"

# Calculate per-instance values
PER_INSTANCE_QPS=$((TOTAL_QPS / TEST_INSTANCES))
PER_INSTANCE_CONNECTIONS=$((CONNECTIONS / TEST_INSTANCES))
PER_INSTANCE_SELECT=$((SELECT_PER_SEC / TEST_INSTANCES))
PER_INSTANCE_INSERT=$((INSERT_PER_SEC / TEST_INSTANCES))
PER_INSTANCE_UPDATE_2K=$((UPDATE_2K_PER_SEC / TEST_INSTANCES))
PER_INSTANCE_UPDATE_60K=$((UPDATE_60K_PER_SEC / TEST_INSTANCES))

echo ""
echo "=== Load Distribution ==="
echo "Per instance QPS: $PER_INSTANCE_QPS"
echo "Per instance Connections: $PER_INSTANCE_CONNECTIONS"
echo "Per instance SELECT/sec: $PER_INSTANCE_SELECT"
echo "Per instance INSERT/sec: $PER_INSTANCE_INSERT"
echo "Per instance UPDATE 2K/sec: $PER_INSTANCE_UPDATE_2K"
echo "Per instance UPDATE 60K/sec: $PER_INSTANCE_UPDATE_60K"
echo ""

echo "Starting load test on remote instances..."

# Start load on ProxySQL-Test-1 (i-02cde607290f6341a)
echo "Starting load on Test-1..."
aws ssm send-command \
    --document-name "AWS-RunShellScript" \
    --instance-ids "i-02cde607290f6341a" \
    --parameters "commands=[\"cd /home/ubuntu\",\"nohup java -cp .:HikariCP-6.2.1.jar:mysql-connector-j-8.0.33.jar:slf4j-api-1.7.36.jar:slf4j-simple-1.7.36.jar ConfigurableLoad $PER_INSTANCE_QPS $PER_INSTANCE_CONNECTIONS $PER_INSTANCE_SELECT $PER_INSTANCE_INSERT $PER_INSTANCE_UPDATE_2K $PER_INSTANCE_UPDATE_60K > configload.log 2>&1 &\",\"echo Load started on Test-1\"]" \
    --region us-east-1

# Start load on ProxySQL-Test-2 (i-070738409f6098678)  
echo "Starting load on Test-2..."
aws ssm send-command \
    --document-name "AWS-RunShellScript" \
    --instance-ids "i-070738409f6098678" \
    --parameters "commands=[\"cd /home/ubuntu\",\"nohup java -cp .:HikariCP-6.2.1.jar:mysql-connector-j-8.0.33.jar:slf4j-api-1.7.36.jar:slf4j-simple-1.7.36.jar ConfigurableLoad $PER_INSTANCE_QPS $PER_INSTANCE_CONNECTIONS $PER_INSTANCE_SELECT $PER_INSTANCE_INSERT $PER_INSTANCE_UPDATE_2K $PER_INSTANCE_UPDATE_60K > configload.log 2>&1 &\",\"echo Load started on Test-2\"]" \
    --region us-east-1

echo ""
echo "=== Load Test Started ==="
echo "Total QPS: $TOTAL_QPS"
echo "Total Connections: $CONNECTIONS"
echo "SELECT/sec: $SELECT_PER_SEC"
echo "INSERT/sec: $INSERT_PER_SEC"
echo "UPDATE 2K/sec: $UPDATE_2K_PER_SEC"
echo "UPDATE 60K/sec: $UPDATE_60K_PER_SEC"
echo ""
echo "Use stop_test_load.sh to stop the load."
