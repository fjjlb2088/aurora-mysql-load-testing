# Aurora MySQL Load Testing Framework

A distributed load testing framework for Aurora MySQL databases using configurable workload patterns.

## Architecture

```
Control Machine (EC2)
├── start_test_load.sh          # Load test orchestrator
├── stop_test_load.sh           # Load test terminator
├── load_config.conf            # Configuration file
└── ConfigurableLoad.java       # Java load generator

Test Instances (2x EC2)
├── ConfigurableLoad.class      # Compiled Java program
├── HikariCP connection pool    # Database connections
└── configload.log              # Runtime logs

Aurora MySQL Cluster
├── Writer Instance             # Primary database
└── Reader Instance(s)          # Read replicas
```

## Components

### Control Scripts
- **start_test_load.sh**: Orchestrates load test deployment across multiple EC2 instances
- **stop_test_load.sh**: Terminates all running load tests
- **load_config.conf**: Configurable parameters for load testing

### Load Generator
- **ConfigurableLoad.java**: Multi-threaded Java application using HikariCP
- Supports mixed workloads: SELECT, INSERT, UPDATE operations
- Variable payload sizes (2KB and 60KB updates)
- Configurable QPS and connection pooling

## Dependencies

### Java Libraries
- **HikariCP 6.2.1**: High-performance JDBC connection pool
- **MySQL Connector/J 8.0.33**: MySQL JDBC driver
- **SLF4J 1.7.36**: Logging framework

### AWS Services
- **EC2**: Test instances and control machine
- **Systems Manager (SSM)**: Remote command execution
- **S3**: Deployment artifact storage
- **Aurora MySQL**: Target database cluster

### System Requirements
- Java 8+ on all instances
- AWS CLI configured with appropriate permissions
- Network connectivity between test instances and Aurora

## Deployment

### 1. Initial Setup
```bash
# On control machine
wget https://repo1.maven.org/maven2/com/zaxxer/HikariCP/6.2.1/HikariCP-6.2.1.jar
wget https://repo1.maven.org/maven2/mysql/mysql-connector-java/8.0.33/mysql-connector-j-8.0.33.jar
wget https://repo1.maven.org/maven2/org/slf4j/slf4j-api/1.7.36/slf4j-api-1.7.36.jar
wget https://repo1.maven.org/maven2/org/slf4j/slf4j-simple/1.7.36/slf4j-simple-1.7.36.jar
```

### 2. Compile Load Generator
```bash
javac -cp .:HikariCP-6.2.1.jar:mysql-connector-j-8.0.33.jar ConfigurableLoad.java
```

### 3. Deploy to Test Instances
```bash
# Package and upload to S3
tar -czf configurable-load-deployment.tar.gz ConfigurableLoad.* *.jar
aws s3 cp configurable-load-deployment.tar.gz s3://your-bucket/

# Deploy via SSM
aws ssm send-command \
    --document-name "AWS-RunShellScript" \
    --instance-ids "i-instance1" "i-instance2" \
    --parameters 'commands=["cd /home/ubuntu","aws s3 cp s3://your-bucket/configurable-load-deployment.tar.gz .","tar -xzf configurable-load-deployment.tar.gz"]'
```

## Configuration

### load_config.conf Format
```bash
# Total QPS across all test instances (default: 4000)
TOTAL_QPS=5000

# Total connections across all test instances (default: 400)
CONNECTIONS=500

# SELECT operations per second across all instances (default: 400)
SELECT_PER_SEC=500

# INSERT operations per second across all instances (default: 200)
INSERT_PER_SEC=250

# UPDATE with 2K data per second across all instances (default: 3000)
UPDATE_2K_PER_SEC=4200

# UPDATE with 60K data per second across all instances (default: 400)
UPDATE_60K_PER_SEC=50
```

### Database Schema
```sql
CREATE TABLE user_profiles (
    profile_id INT AUTO_INCREMENT PRIMARY KEY,
    user_level INT,
    experience_points INT,
    total_score INT,
    login_count INT,
    description_long TEXT,
    full_name VARCHAR(100),
    phone_number VARCHAR(20),
    country_code VARCHAR(10),
    gender CHAR(1),
    additional_info LONGTEXT
);
```

## Usage Examples

### Basic Load Test
```bash
# Use default configuration
./start_test_load.sh

# Use custom configuration
./start_test_load.sh /path/to/custom_config.conf

# Stop load test
./stop_test_load.sh
```

### High-Throughput Test
```bash
# Create high-load configuration
cat > high_load.conf << EOF
TOTAL_QPS=10000
CONNECTIONS=1000
SELECT_PER_SEC=1000
INSERT_PER_SEC=500
UPDATE_2K_PER_SEC=7500
UPDATE_60K_PER_SEC=1000
EOF

# Run high-load test
./start_test_load.sh high_load.conf
```

### Read-Heavy Workload
```bash
# Create read-heavy configuration
cat > read_heavy.conf << EOF
TOTAL_QPS=8000
CONNECTIONS=800
SELECT_PER_SEC=6000
INSERT_PER_SEC=100
UPDATE_2K_PER_SEC=1500
UPDATE_60K_PER_SEC=400
EOF

./start_test_load.sh read_heavy.conf
```

### Write-Heavy Workload
```bash
# Create write-heavy configuration
cat > write_heavy.conf << EOF
TOTAL_QPS=6000
CONNECTIONS=600
SELECT_PER_SEC=500
INSERT_PER_SEC=1000
UPDATE_2K_PER_SEC=4000
UPDATE_60K_PER_SEC=500
EOF

./start_test_load.sh write_heavy.conf
```

## Monitoring

### Real-time Logs
```bash
# Check load generator logs on test instances
aws ssm send-command \
    --document-name "AWS-RunShellScript" \
    --instance-ids "i-instance1" "i-instance2" \
    --parameters 'commands=["tail -f /home/ubuntu/configload.log"]'
```

### Process Status
```bash
# Check running processes
aws ssm send-command \
    --document-name "AWS-RunShellScript" \
    --instance-ids "i-instance1" "i-instance2" \
    --parameters 'commands=["ps aux | grep ConfigurableLoad"]'
```

### Aurora Metrics
Monitor through AWS Console:
- Database connections
- CPU utilization
- Read/Write IOPS
- Query throughput
- Replication lag

## Load Distribution

The framework automatically distributes load across test instances:
- **2 Test Instances**: Each gets 50% of configured load
- **QPS Distribution**: Evenly split across instances
- **Connection Pool**: Proportionally allocated
- **Operation Mix**: Maintained across all instances

## Troubleshooting

### Common Issues
1. **No Load Generated**: Check if ConfigurableLoad.class exists on test instances
2. **Connection Errors**: Verify Aurora endpoint and security groups
3. **High CPU**: Reduce connection count or QPS
4. **Memory Issues**: Adjust JVM heap size with `-Xmx` parameter

### Debug Commands
```bash
# Check deployment status
aws ssm list-command-invocations --command-id <command-id>

# Verify Java classpath
java -cp .:*.jar ConfigurableLoad 100 10 50 25 20 5

# Test database connectivity
mysql -h aurora-endpoint -u admin -p -e "SELECT 1"
```

## Performance Characteristics

### Typical Throughput
- **4000 QPS**: Baseline performance with 400 connections
- **8000+ QPS**: High-load scenarios with optimized configuration
- **Mixed Workload**: 10% SELECT, 5% INSERT, 75% UPDATE 2K, 10% UPDATE 60K

### Resource Usage
- **Memory**: ~200MB per test instance
- **CPU**: Scales with QPS and connection count
- **Network**: Proportional to payload size and frequency

## License

This framework is designed for Aurora MySQL performance testing and benchmarking purposes.
