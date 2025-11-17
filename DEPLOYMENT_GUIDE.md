# POMPP DSL v2.0 Deployment Guide

**Version:** 2.0
**Date:** November 17, 2024
**Status:** Production Ready

---

## Table of Contents

1. [Overview](#overview)
2. [System Requirements](#system-requirements)
3. [Pre-Deployment Checklist](#pre-deployment-checklist)
4. [Installation](#installation)
5. [Configuration](#configuration)
6. [Security Hardening](#security-hardening)
7. [Monitoring & Observability](#monitoring--observability)
8. [Performance Tuning](#performance-tuning)
9. [High Availability](#high-availability)
10. [Troubleshooting](#troubleshooting)
11. [Rollback Procedures](#rollback-procedures)

---

## Overview

POMPP DSL v2.0 is a domain-specific language for power-aware HPC job management. This guide covers deployment to:

- **Development/Testing** - Single-node testing environments
- **Production** - Multi-user production HPC clusters
- **Enterprise** - High-availability mission-critical deployments

### Architecture Overview

```
┌─────────────────┐
│   DSL Scripts   │
└────────┬────────┘
         │
         ▼
┌─────────────────┐
│  DSL Interpreter│◄───┐
│   (Java 11+)    │    │
└────────┬────────┘    │
         │             │
    ┌────┴────┐        │
    ▼         ▼        │
┌────────┐ ┌──────────┴───┐
│Scheduler│ │ Python Bridge│
│Adapters │ │  (Python 3)  │
└────────┘ └──────────────┘
  │              │
  ▼              ▼
┌────────┐ ┌──────────────┐
│SLURM/  │ │ML/Power/Viz  │
│PBS/SGE │ │   Modules    │
└────────┘ └──────────────┘
```

### Key Components

- **Interpreter** - Core DSL execution engine
- **Variable Store** - Thread-safe variable management
- **Python Bridge** - Python module integration
- **Scheduler Adapters** - SLURM, PBS, SGE support
- **Metrics Collector** - Production monitoring

---

## System Requirements

### Minimum Requirements

| Component | Requirement |
|-----------|-------------|
| **OS** | Linux (Ubuntu 18.04+, RHEL 7+, CentOS 7+) |
| **Java** | OpenJDK 11 or later |
| **Python** | Python 3.7+ (for Python modules) |
| **Memory** | 2 GB RAM |
| **Disk** | 500 MB free space |
| **Scheduler** | SLURM 18.08+, PBS Pro 19.0+, or SGE 8.1+ |

### Recommended for Production

| Component | Recommendation |
|-----------|----------------|
| **CPU** | 4+ cores |
| **Memory** | 8 GB RAM |
| **Disk** | 5 GB SSD |
| **Network** | Low-latency connection to scheduler |

### Python Dependencies (Optional)

For full Python module support:

```bash
pip3 install numpy scikit-learn matplotlib psutil
```

Or install from requirements:

```bash
cd src/python
pip3 install -r requirements.txt
```

---

## Pre-Deployment Checklist

### Development/Testing Deployment

- [ ] Java 11+ installed (`java -version`)
- [ ] ANTLR 4.13+ available
- [ ] Build completes successfully (`./build.sh`)
- [ ] Unit tests pass (`./build.sh test`)
- [ ] Sample scripts execute (`./pompp-dsl examples/simple_job.pompp`)

### Production Deployment

All development items plus:

- [ ] Load testing completed (1000+ concurrent jobs)
- [ ] Security audit performed
- [ ] Monitoring/alerting configured
- [ ] Backup procedures established
- [ ] Runbooks created for common issues
- [ ] Change management process in place
- [ ] Resource quotas configured
- [ ] Logging aggregation set up

### Enterprise Deployment

All production items plus:

- [ ] High availability configuration
- [ ] Disaster recovery plan tested
- [ ] 24/7 monitoring established
- [ ] Security hardening completed
- [ ] Penetration testing passed
- [ ] Compliance requirements met

---

## Installation

### 1. Clone Repository

```bash
git clone https://github.com/yourusername/pompp_tools.git
cd pompp_tools
```

### 2. Build from Source

```bash
cd src/dsl

# Download ANTLR (if not present)
./scripts/download-antlr.sh

# Build the project
./build.sh

# Verify build
java -jar build/pompp-dsl.jar --version
```

### 3. Install System-Wide (Optional)

```bash
sudo cp build/pompp-dsl.jar /usr/local/lib/
sudo cp scripts/pompp-dsl /usr/local/bin/
sudo chmod +x /usr/local/bin/pompp-dsl
```

Create `/usr/local/bin/pompp-dsl`:

```bash
#!/bin/bash
java -jar /usr/local/lib/pompp-dsl.jar "$@"
```

### 4. Verify Installation

```bash
pompp-dsl --version
pompp-dsl examples/hello_world.pompp
```

---

## Configuration

### Environment Variables

Create `/etc/pompp-dsl/config.env`:

```bash
# Core Configuration
POMPP_HOME=/usr/local/lib
POMPP_SCRIPTS=/usr/local/share/pompp/scripts
POMPP_LOG_DIR=/var/log/pompp
POMPP_LOG_LEVEL=INFO

# Security
POMPP_MAX_NODES=10000
POMPP_MAX_THREADS=10000
POMPP_ENABLE_SHELL_ESCAPE=true

# Performance
POMPP_PYTHON_TIMEOUT=300
POMPP_SCHEDULER_TIMEOUT=60
POMPP_MAX_OUTPUT_SIZE=10485760  # 10MB

# Monitoring
POMPP_METRICS_ENABLED=true
POMPP_METRICS_PORT=9090
POMPP_METRICS_FORMAT=prometheus

# Python Integration
PYTHONPATH=/usr/local/share/pompp/python:$PYTHONPATH
```

### Logging Configuration

Create `/etc/pompp-dsl/logging.properties`:

```properties
# Root logger
.level=INFO
.handlers=java.util.logging.FileHandler,java.util.logging.ConsoleHandler

# Console handler
java.util.logging.ConsoleHandler.level=INFO
java.util.logging.ConsoleHandler.formatter=java.util.logging.SimpleFormatter

# File handler
java.util.logging.FileHandler.level=ALL
java.util.logging.FileHandler.pattern=/var/log/pompp/pompp-dsl-%g.log
java.util.logging.FileHandler.limit=10485760
java.util.logging.FileHandler.count=10
java.util.logging.FileHandler.formatter=java.util.logging.SimpleFormatter

# Component levels
interpreter.Interpreter.level=INFO
bridge.PythonBridge.level=INFO
interpreter.VariableStore.level=WARNING

# Production: Set to WARNING to reduce noise
# .level=WARNING
```

### Systemd Service (Optional)

For long-running DSL interpreter service, create `/etc/systemd/system/pompp-dsl.service`:

```ini
[Unit]
Description=POMPP DSL Interpreter Service
After=network.target

[Service]
Type=simple
User=pompp
Group=pompp
EnvironmentFile=/etc/pompp-dsl/config.env
ExecStart=/usr/local/bin/pompp-dsl --server --port 8080
Restart=on-failure
RestartSec=10
StandardOutput=journal
StandardError=journal

[Install]
WantedBy=multi-user.target
```

Enable and start:

```bash
sudo systemctl enable pompp-dsl
sudo systemctl start pompp-dsl
sudo systemctl status pompp-dsl
```

---

## Security Hardening

### 1. Input Validation

**Already implemented:**
- Command injection protection (shell character escaping)
- Input range validation (nodes, threads)
- Path validation (no empty paths)

**Additional hardening:**

```bash
# Restrict execution to specific users
sudo groupadd pompp-users
sudo usermod -a -G pompp-users alice

# File permissions
sudo chown -R root:pompp-users /usr/local/lib/pompp-dsl.jar
sudo chmod 750 /usr/local/lib/pompp-dsl.jar
```

### 2. Resource Quotas

Implement per-user limits:

```bash
# /etc/security/limits.d/pompp.conf
@pompp-users soft nproc 100
@pompp-users hard nproc 200
@pompp-users soft nofile 1024
@pompp-users hard nofile 2048
```

### 3. Audit Logging

Enable audit logging for security-sensitive operations:

```java
// Add to code
auditLogger.info("Job submitted", StructuredLogger.fields(
    "user", System.getProperty("user.name"),
    "jobName", jobName,
    "scheduler", scheduler,
    "timestamp", System.currentTimeMillis()
));
```

### 4. Sandboxing (Advanced)

For multi-tenant environments, run DSL scripts in containers:

```bash
# Docker-based sandboxing
docker run --rm \
  --cpus=2 \
  --memory=4g \
  --network=none \
  -v /path/to/script.pompp:/script.pompp:ro \
  pompp-dsl:latest \
  /script.pompp
```

### 5. Disable Unused Features

If not using Python modules:

```bash
# Set in config
POMPP_PYTHON_ENABLED=false
```

### 6. Network Security

If running as a service:

```bash
# Bind to localhost only
POMPP_BIND_ADDRESS=127.0.0.1

# Use firewall to restrict access
sudo firewall-cmd --add-rich-rule='rule family="ipv4" source address="10.0.0.0/8" port port="8080" protocol="tcp" accept'
```

---

## Monitoring & Observability

### 1. Metrics Collection

The framework exports metrics in Prometheus format:

```bash
# Enable metrics
export POMPP_METRICS_ENABLED=true
export POMPP_METRICS_PORT=9090

# Query metrics
curl http://localhost:9090/metrics
```

**Available Metrics:**

- `pompp_jobs_submitted_total` - Total jobs submitted
- `pompp_jobs_completed_total` - Total jobs completed
- `pompp_jobs_failed_total` - Total jobs failed
- `pompp_variable_operations_total` - Total variable operations
- `pompp_expression_evaluations_total` - Total expressions evaluated
- `pompp_expression_eval_time_sum` - Total expression evaluation time
- `pompp_python_calls_total` - Total Python calls
- `pompp_python_call_time_sum` - Total Python call time

### 2. Prometheus Configuration

Add to `prometheus.yml`:

```yaml
scrape_configs:
  - job_name: 'pompp-dsl'
    static_configs:
      - targets: ['localhost:9090']
    scrape_interval: 15s
```

### 3. Grafana Dashboards

Sample dashboard configuration available in `docs/grafana-dashboard.json`:

- Job submission rate over time
- Job success/failure ratio
- Expression evaluation performance
- Python call latency
- Resource usage

### 4. Logging Best Practices

Use structured logging:

```java
import logging.StructuredLogger;

StructuredLogger logger = StructuredLogger.getLogger(MyClass.class);

// Add request context
logger.addContext("requestId", requestId);

// Log with structured fields
logger.info("Job submitted", StructuredLogger.fields(
    "jobName", jobName,
    "scheduler", scheduler,
    "nodes", nodes
));
```

### 5. Log Aggregation

Configure log shipping to ELK, Splunk, or similar:

```bash
# Filebeat configuration for ELK
filebeat.inputs:
- type: log
  enabled: true
  paths:
    - /var/log/pompp/*.log
  json.keys_under_root: true
  json.add_error_key: true

output.elasticsearch:
  hosts: ["elasticsearch:9200"]
```

### 6. Alerting

Set up alerts for critical conditions:

```yaml
# Prometheus alerting rules
groups:
  - name: pompp-dsl
    rules:
      - alert: HighJobFailureRate
        expr: rate(pompp_jobs_failed_total[5m]) > 0.1
        for: 5m
        annotations:
          summary: "High job failure rate detected"

      - alert: PythonCallTimeout
        expr: rate(pompp_python_timeouts_total[5m]) > 0
        for: 1m
        annotations:
          summary: "Python calls timing out"
```

---

## Performance Tuning

### 1. JVM Options

Optimize for your workload:

```bash
# For high-throughput (many small jobs)
java -Xms2g -Xmx4g \
     -XX:+UseG1GC \
     -XX:MaxGCPauseMillis=200 \
     -jar pompp-dsl.jar

# For large jobs with deep scopes
java -Xms4g -Xmx8g \
     -XX:+UseParallelGC \
     -jar pompp-dsl.jar

# For low-latency
java -Xms4g -Xmx4g \
     -XX:+UseZGC \
     -jar pompp-dsl.jar
```

### 2. Thread Pool Configuration

Adjust for concurrent workloads:

```java
// In Interpreter.java
private static final int THREAD_POOL_SIZE =
    Runtime.getRuntime().availableProcessors() * 2;
```

### 3. Python Integration Optimization

**Current:** Subprocess-based (flexible but slower)

**Alternative 1: Jython** (no subprocess overhead)
```bash
# Benefit: 10-50x faster for repeated calls
# Drawback: Limited to Python 2.7, no NumPy
```

**Alternative 2: gRPC Service** (long-running Python)
```bash
# Benefit: 10-100x faster, full Python 3 support
# Drawback: Additional complexity
```

See `src/python/grpc-server/` for gRPC implementation (optional).

### 4. Variable Store Caching

Enable scope lookup caching:

```java
// Add to VariableStore.java
private Map<String, WeakReference<Variable>> scopeCache;

// 2-3x faster for deep scope hierarchies
```

### 5. Batch Processing

For high-volume job submission:

```pompp
// Instead of individual submits
FOR $i IN [1..1000] DO
    CREATE JOB "job_$i";
    SET "job_$i".NUM_NODES = 4;
    SUBMIT "job_$i";
END;

// Use batch submission
CREATE BATCH "jobs";
FOR $i IN [1..1000] DO
    ADD "job_$i" TO BATCH "jobs";
END;
SUBMIT BATCH "jobs";
```

---

## High Availability

### 1. Stateless Design

DSL interpreter is stateless - easy to scale horizontally:

```
┌─────────┐     ┌─────────┐     ┌─────────┐
│DSL Inst │     │DSL Inst │     │DSL Inst │
│   #1    │     │   #2    │     │   #3    │
└────┬────┘     └────┬────┘     └────┬────┘
     │               │               │
     └───────────────┴───────────────┘
                     │
              ┌──────┴──────┐
              │   Scheduler  │
              │   (SLURM)    │
              └─────────────┘
```

### 2. Load Balancer Configuration

Use HAProxy or nginx:

```nginx
upstream pompp-dsl {
    least_conn;
    server dsl1.example.com:8080;
    server dsl2.example.com:8080;
    server dsl3.example.com:8080;
}

server {
    listen 80;
    location / {
        proxy_pass http://pompp-dsl;
    }
}
```

### 3. Failover

Implement health checks:

```bash
# Health check endpoint
curl http://localhost:8080/health

# Returns:
# {"status": "UP", "checks": {"scheduler": "OK", "python": "OK"}}
```

---

## Troubleshooting

### Common Issues

#### Issue: "Command injection detected"

**Symptom:**
```
SecurityException: Input contains dangerous shell characters
```

**Cause:** User input contains shell metacharacters (`;`, `&`, `|`, etc.)

**Solution:**
```pompp
// Ensure paths don't contain shell characters
SET $path = "/safe/path/without/semicolons";

// Not: SET $path = "/bad;rm -rf /";
```

#### Issue: "Python execution timed out"

**Symptom:**
```
RuntimeException: Python execution timed out after 300 seconds
```

**Cause:** Python operation exceeds 5-minute timeout

**Solution:**
```bash
# Increase timeout
export POMPP_PYTHON_TIMEOUT=600  # 10 minutes

# Or optimize Python code
```

#### Issue: "Undefined variable"

**Symptom:**
```
RuntimeException: Undefined variable: $x
```

**Cause:** Variable not initialized or out of scope

**Solution:**
```pompp
// Initialize before use
SET $x = 0;

// Check if exists
IF DEFINED($x) THEN
    PRINT $x;
END;
```

#### Issue: "Cannot pop global scope"

**Symptom:**
```
RuntimeException: Cannot pop global scope
```

**Cause:** Mismatched pushScope/popScope calls

**Solution:**
```java
// Ensure balanced scope operations
store.pushScope();
try {
    // ... operations ...
} finally {
    store.popScope();  // Always in finally
}
```

#### Issue: "Process output exceeded maximum size"

**Symptom:**
```
WARNING: Process output exceeded maximum size limit
```

**Cause:** Python script outputs > 10MB

**Solution:**
```bash
# Increase limit
export POMPP_MAX_OUTPUT_SIZE=104857600  # 100MB

# Or reduce Python output
```

### Debug Mode

Enable debug logging:

```bash
# Set log level
export POMPP_LOG_LEVEL=FINE

# Or in code
logger.getUnderlyingLogger().setLevel(Level.FINE);
```

### Performance Debugging

Use built-in metrics:

```java
import metrics.MetricsCollector;

MetricsCollector metrics = MetricsCollector.getInstance();
System.out.println(metrics.exportJsonFormat());
```

---

## Rollback Procedures

### Version Rollback

```bash
# Backup current version
sudo cp /usr/local/lib/pompp-dsl.jar /usr/local/lib/pompp-dsl.jar.backup

# Revert to previous version
sudo cp /usr/local/lib/pompp-dsl.jar.v1.9 /usr/local/lib/pompp-dsl.jar

# Restart service
sudo systemctl restart pompp-dsl
```

### Configuration Rollback

```bash
# Keep config in version control
cd /etc/pompp-dsl
git checkout HEAD~1 config.env
sudo systemctl restart pompp-dsl
```

### Data Rollback

DSL interpreter is stateless - no data to roll back. Job data is managed by the scheduler.

---

## Support & Maintenance

### Backup Recommendations

- **DSL Scripts:** Daily backup to version control
- **Configuration:** Keep in Git with change history
- **Logs:** Retain for 90 days minimum
- **Metrics:** Retain aggregated metrics for 1 year

### Update Procedure

1. Review release notes
2. Test in staging environment
3. Backup current version
4. Deploy new version
5. Monitor for issues
6. Rollback if needed

### Getting Help

- **Documentation:** See README.md
- **Issue Tracker:** https://github.com/yourusername/pompp_tools/issues
- **Security Issues:** security@example.com

---

## Appendix

### A. Production Checklist

```
Pre-Deployment:
□ Security audit completed
□ Load testing passed (1000+ concurrent jobs)
□ Monitoring configured
□ Alerting set up
□ Runbooks created
□ Backup procedures tested

Deployment:
□ Service installed
□ Configuration reviewed
□ Logging verified
□ Metrics endpoint accessible
□ Health checks passing

Post-Deployment:
□ Monitor metrics for 24 hours
□ Review logs for errors
□ Verify job submissions working
□ Test rollback procedure
□ Document any issues
```

### B. Security Checklist

```
□ Input validation enabled
□ Command injection protection verified
□ Resource quotas configured
□ Audit logging enabled
□ Network security configured
□ File permissions set correctly
□ Unused features disabled
□ Security scanning completed
```

### C. Performance Baselines

Typical performance on modern hardware:

- **Variable operations:** 100,000+ ops/sec
- **Expression evaluations:** 50,000+ eval/sec
- **Job submissions:** 1,000+ jobs/sec
- **Python calls:** 10-100 calls/sec (subprocess overhead)
- **Memory per interpreter:** ~50-100 MB

---

**Document Version:** 1.0
**Last Updated:** November 17, 2024
**Maintained By:** PomPP Development Team
