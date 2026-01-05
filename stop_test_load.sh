#!/bin/bash

echo "Stopping load test on remote instances..."

# Stop load on both test instances
aws ssm send-command \
    --document-name "AWS-RunShellScript" \
    --instance-ids "i-02cde607290f6341a" "i-070738409f6098678" \
    --parameters 'commands=["pkill -f ConfigurableLoad","pkill -f HikariQPSLoad","pkill -f java","echo Load stopped"]' \
    --region us-east-1

echo "Stop command sent to both test instances."
