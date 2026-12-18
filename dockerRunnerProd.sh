#!/bin/bash
set -e

mkdir -p logs
echo "Starting application in production mode..."
exec java -Dtest-ehr.load-fixtures=true -jar test-ehr.war > >(tee logs/runner.log) 2>&1
