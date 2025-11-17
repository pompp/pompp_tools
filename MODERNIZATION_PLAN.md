# PomPP Tools Modernization Plan

**Version:** 2.0
**Target Date:** 2024-2025
**Status:** In Progress
**Last Updated:** 2024-11-17

---

## Executive Summary

This document outlines the complete modernization of PomPP Tools from a 2017 research prototype to a production-ready HPC power management framework for 2024 and beyond.

**Goals:**
- Support modern HPC hardware (Intel 2024, AMD, ARM)
- Fix all critical bugs and missing features
- Modernize all dependencies and tooling
- Add production-grade features (testing, CI/CD, monitoring)
- Maintain backward compatibility where possible

**Timeline:** 6-9 months
**Effort:** 2-3 developers

---

## Phase 1: Critical Fixes (Weeks 1-4)

### 1.1 Fix DSL Implementation

**Priority:** 🔴 CRITICAL

**Issues:**
- Job submission code commented out
- No environment validation
- No logging
- No error handling
- No transaction support

**Changes:**
- ✅ Uncomment and fix job submission
- ✅ Add environment validation
- ✅ Add SLF4J logging
- ✅ Add proper exception handling
- ✅ Add transaction/rollback support
- ✅ Replace XML with SQLite storage

**Files to modify:**
- `src/dsl/src/statementsListener.java`
- `src/dsl/src/pompp_dsl.java`
- Add: `src/dsl/src/ObjectStore.java`
- Add: `src/dsl/src/TransactionManager.java`

### 1.2 Migrate Python 2 to Python 3

**Priority:** 🔴 CRITICAL

**Changes:**
- Update all print statements: `print "x"` → `print("x")`
- Fix string formatting: `%` → f-strings or `.format()`
- Update imports: `ConfigParser` → `configparser`
- Update exception syntax: `except Exception, e` → `except Exception as e`
- Add type hints
- Update shebang: `#!/usr/bin/env python3`

**Files to modify:**
- `scripts/var-rapl-est.py`
- `scripts/var-freq-est.py`
- `scripts/mk-ubmt-table.py`
- `scripts/mk-app-data.py`
- `scripts/read.py`
- `scripts/ric.py`
- `scripts/machine.base.py`

### 1.3 Fix Documentation

**Priority:** 🟡 HIGH

**Changes:**
- Fix typos: "Supoercomputers" → "Supercomputers"
- Fix typos: "Syetem" → "System"
- Update hardware requirements
- Add troubleshooting section
- Add migration guide

**Files to modify:**
- `doc/README_en`
- `doc/README_ja`

---

## Phase 2: Hardware Support (Weeks 5-10)

### 2.1 Modern Intel CPU Support

**Priority:** 🔴 CRITICAL

**CPUs to support:**
- Haswell (2013)
- Broadwell (2014-2015)
- Skylake (2015-2017)
- Cascade Lake (2019)
- Ice Lake (2019-2021)
- Sapphire Rapids (2023)
- Emerald Rapids (2024)

**Changes:**
- Update RAPL MSR addresses for each generation
- Add RAPL domain detection (PP0, PP1, DRAM, PSYS)
- Update power limits and constraints
- Add CPU model detection
- Test on each generation

**Files to modify:**
- `lib/src/rapl.c`
- `lib/include/rapl.h`
- `lib/src/msr_base.c`
- Add: `lib/src/cpu_detect.c`

### 2.2 AMD CPU Support

**Priority:** 🟠 MEDIUM

**CPUs to support:**
- AMD EPYC (Naples, Rome, Milan, Genoa)
- AMD Ryzen (Zen 2, 3, 4)

**Changes:**
- Add AMD RAPL support (available in Zen 2+)
- Add AMD-specific MSR addresses
- Add AMD CPU detection
- Handle differences in power domains

**Files to add:**
- `lib/src/amd_rapl.c`
- `lib/include/amd_rapl.h`

### 2.3 ARM Support (Optional)

**Priority:** 🟢 LOW

**CPUs to support:**
- ARM Neoverse (N1, V1, V2)
- Fujitsu A64FX
- AWS Graviton

**Changes:**
- Add ARM power monitoring interface
- Use hwmon/SCMI for power measurement
- Adapt frequency control for ARM

**Files to add:**
- `lib/src/arm_power.c`
- `lib/include/arm_power.h`

### 2.4 Kernel Updates

**Priority:** 🟡 HIGH

**Changes:**
- Support Linux kernel 5.x and 6.x
- Use modern MSR interface
- Add perf_event support as alternative
- Use powercap sysfs interface where available

**Files to modify:**
- `lib/src/msr_base.c`
- Add: `lib/src/powercap.c`
- Add: `lib/src/perf_power.c`

---

## Phase 3: Modern Scheduler Integration (Weeks 11-14)

### 3.1 Slurm Support

**Priority:** 🔴 CRITICAL

**Features:**
- Job submission via `sbatch`
- Job monitoring via `squeue`, `sacct`
- Job cancellation via `scancel`
- Resource allocation parsing
- Power budget integration

**Files to add:**
- `scripts/scheduler/slurm_adapter.py`
- `scripts/scheduler/base_scheduler.py`

### 3.2 PBS Professional Support

**Priority:** 🟠 MEDIUM

**Features:**
- Job submission via `qsub`
- Job monitoring via `qstat`
- Job cancellation via `qdel`

**Files to add:**
- `scripts/scheduler/pbs_adapter.py`

### 3.3 Generic Scheduler Interface

**Priority:** 🟡 HIGH

**Design:**
```python
class SchedulerInterface:
    def submit_job(self, script_path, dependencies=None)
    def get_job_status(self, job_id)
    def cancel_job(self, job_id)
    def get_allocation(self)
```

**Files to add:**
- `scripts/scheduler/__init__.py`
- `scripts/scheduler/factory.py`

---

## Phase 4: Enhanced DSL (Weeks 15-18)

### 4.1 Variables and Expressions

**Priority:** 🟡 HIGH

**Features:**
- Variable declaration: `VAR x = 10`
- Arithmetic expressions: `VAR total = x * 2 + 5`
- String interpolation: `CREATE JOB job_$x`

**Grammar changes:**
```antlr
varDeclaration : 'VAR' Identifier '=' expression ;
expression : Integer | Floating | String | Identifier
           | expression ('+' | '-' | '*' | '/') expression ;
```

### 4.2 Conditionals

**Priority:** 🟡 HIGH

**Features:**
```
IF condition THEN
    statements
ELIF condition THEN
    statements
ELSE
    statements
END IF
```

**Grammar changes:**
```antlr
ifStatement : 'IF' condition 'THEN' NL
              statements
              ('ELIF' condition 'THEN' NL statements)*
              ('ELSE' NL statements)?
              'END' 'IF' NL ;
```

### 4.3 Enhanced Loops

**Priority:** 🟡 HIGH

**Features:**
```
LOOP i IN 1 -> 10 DO
    CREATE JOB job_$i
END LOOP

FOREACH item IN list DO
    SUBMIT $item
END FOREACH
```

### 4.4 Job Dependencies

**Priority:** 🟠 MEDIUM

**Features:**
```
DEPENDS job2 ON job1
WAIT FOR job1,job2 TIMEOUT 3600
```

### 4.5 Result Analysis

**Priority:** 🟠 MEDIUM

**Features:**
```
ANALYZE job1 OUTPUT results.txt
COMPARE job1,job2,job3 METRIC ENERGY_CONSUMED OUTPUT comparison.csv
REPORT job1 FORMAT HTML OUTPUT report.html
```

**Files to modify:**
- `src/dsl/pompp_dsl.g4` → Use v2 grammar
- `src/dsl/src/statementsListener.java` → Add new handlers
- Add: `src/dsl/src/ExpressionEvaluator.java`
- Add: `src/dsl/src/VariableContext.java`

---

## Phase 5: Testing Framework (Weeks 19-22)

### 5.1 Unit Tests

**Priority:** 🔴 CRITICAL

**Coverage:**
- Library functions (RAPL, MSR, frequency control)
- DSL parser and interpreter
- Python scripts
- Scheduler adapters

**Framework:** JUnit (Java), pytest (Python), Check (C)

**Files to add:**
```
test/unit/
├── java/
│   ├── DSLParserTest.java
│   ├── ExpressionEvaluatorTest.java
│   └── ObjectStoreTest.java
├── python/
│   ├── test_var_rapl_est.py
│   ├── test_scheduler_slurm.py
│   └── test_machine.py
└── c/
    ├── test_rapl.c
    ├── test_msr.c
    └── test_freq.c
```

### 5.2 Integration Tests

**Priority:** 🟡 HIGH

**Tests:**
- Complete workflow (calibration → profiling → optimization)
- Multi-node execution
- Different scheduler backends
- Error handling and recovery

**Files to add:**
```
test/integration/
├── test_workflow.sh
├── test_multinode.sh
└── test_error_handling.sh
```

### 5.3 Performance Tests

**Priority:** 🟢 LOW

**Tests:**
- Overhead measurement
- Scalability testing
- Memory usage
- Response time

**Files to add:**
```
test/performance/
├── benchmark_overhead.py
└── benchmark_scalability.py
```

---

## Phase 6: Container Support (Weeks 23-24)

### 6.1 Docker Support

**Priority:** 🟠 MEDIUM

**Features:**
- Dockerfile for build environment
- Runtime container with capabilities
- Multi-stage builds for optimization
- Base images for different distros

**Files to add:**
```
docker/
├── Dockerfile
├── Dockerfile.runtime
├── docker-compose.yml
└── README.md
```

**Example Dockerfile:**
```dockerfile
FROM ubuntu:22.04 as builder
RUN apt-get update && apt-get install -y \
    build-essential mpi-default-dev \
    openjdk-17-jdk maven \
    python3 python3-pip

COPY . /build
WORKDIR /build
RUN ./configure --prefix=/opt/pompp && make && make install

FROM ubuntu:22.04
RUN apt-get update && apt-get install -y \
    libmpi3 python3 openjdk-17-jre-headless

COPY --from=builder /opt/pompp /opt/pompp
ENV POMPP_TOOLS_HOME=/opt/pompp

# Capability for MSR access
RUN setcap cap_sys_rawio=ep /opt/pompp/bin/*
```

### 6.2 Singularity Support

**Priority:** 🟡 HIGH (for HPC)

**Features:**
- Singularity definition file
- Bind mounts for /dev/cpu
- Capability handling

**Files to add:**
```
singularity/
├── pompp.def
└── README.md
```

---

## Phase 7: CI/CD Pipeline (Week 25)

### 7.1 GitHub Actions

**Priority:** 🟡 HIGH

**Workflows:**
- Build and test on push
- Multi-platform testing (Ubuntu 20.04, 22.04, RHEL 8, 9)
- Code coverage reporting
- Documentation building
- Release automation

**Files to add:**
```
.github/workflows/
├── ci.yml
├── release.yml
└── docs.yml
```

### 7.2 Code Quality

**Priority:** 🟠 MEDIUM

**Tools:**
- SonarQube for code analysis
- Coverity for security scanning
- Valgrind for memory leaks
- AddressSanitizer for runtime errors

**Files to add:**
```
.github/workflows/code-quality.yml
sonar-project.properties
```

---

## Phase 8: Advanced Features (Weeks 26-30)

### 8.1 Web Interface

**Priority:** 🟢 LOW

**Features:**
- Job submission portal
- Real-time monitoring
- Result visualization
- Configuration management

**Tech Stack:**
- Backend: Flask/FastAPI (Python)
- Frontend: React
- Database: PostgreSQL
- WebSocket for real-time updates

**Files to add:**
```
web/
├── backend/
│   ├── app.py
│   ├── api/
│   └── models/
├── frontend/
│   ├── src/
│   └── package.json
└── docker-compose.yml
```

### 8.2 Machine Learning Integration

**Priority:** 🟢 LOW

**Features:**
- Better power models (LSTM, Random Forest)
- Auto-tuning based on historical data
- Anomaly detection
- Workload prediction

**Files to add:**
```
ml/
├── models/
│   ├── lstm_power_model.py
│   ├── rf_power_model.py
│   └── autotuner.py
├── training/
│   └── train.py
└── inference/
    └── predict.py
```

### 8.3 Cloud Integration

**Priority:** 🟢 LOW

**Features:**
- AWS integration (EC2, ParallelCluster)
- Azure integration (HPC)
- GCP integration
- Hybrid cloud/on-prem

---

## Implementation Priority Matrix

| Feature | Priority | Effort | Impact | Week |
|---------|----------|--------|--------|------|
| Fix DSL job submission | 🔴 Critical | Low | High | 1 |
| Python 3 migration | 🔴 Critical | Low | High | 1-2 |
| Environment validation | 🔴 Critical | Low | High | 1 |
| Logging framework | 🔴 Critical | Low | High | 2 |
| Fix documentation typos | 🟡 High | Low | Low | 2 |
| Modern Intel support | 🔴 Critical | High | High | 5-7 |
| Slurm integration | 🔴 Critical | Medium | High | 11-12 |
| Unit testing | 🔴 Critical | High | High | 19-21 |
| AMD support | 🟠 Medium | High | Medium | 8-9 |
| PBS integration | 🟠 Medium | Medium | Medium | 13 |
| DSL variables | 🟡 High | Medium | Medium | 15-16 |
| DSL conditionals | 🟡 High | Medium | Medium | 16-17 |
| Job dependencies | 🟠 Medium | Medium | Medium | 17-18 |
| Integration tests | 🟡 High | Medium | High | 21-22 |
| Docker support | 🟠 Medium | Low | Medium | 23 |
| Singularity support | 🟡 High | Low | High | 23-24 |
| CI/CD | 🟡 High | Medium | High | 25 |
| ARM support | 🟢 Low | High | Low | 10 |
| Web interface | 🟢 Low | High | Low | 26-28 |
| ML integration | 🟢 Low | High | Low | 29-30 |

---

## Resource Requirements

### Team

**Core Team:**
- 1 Senior HPC Systems Developer (lead)
- 1 Software Engineer (DSL, Python, testing)
- 1 DevOps Engineer (part-time, CI/CD, containers)

**Optional:**
- 1 Frontend Developer (web interface)
- 1 ML Engineer (ML features)

### Infrastructure

**Required:**
- Modern HPC test cluster (Skylake+ or AMD EPYC)
- Multiple CPU generations for testing
- CI/CD runners (GitHub Actions or self-hosted)
- Development workstations

**Budget Estimate:**
- Personnel: $300K-$450K (6-9 months)
- Infrastructure: $20K-$50K
- Tools/licenses: $5K-$10K
- **Total: $325K-$510K**

---

## Risk Mitigation

| Risk | Mitigation |
|------|------------|
| RAPL interface changes | Use kernel powercap interface as fallback |
| CPU compatibility issues | Extensive testing matrix, graceful fallback |
| Breaking changes | Comprehensive test suite, versioning |
| Performance regression | Benchmark suite, continuous monitoring |
| Security vulnerabilities | Regular audits, sanitizers, fuzzing |
| Dependency conflicts | Pin versions, containerization |

---

## Success Metrics

### Technical Metrics
- [ ] Support Intel CPUs 2013-2024
- [ ] Support AMD EPYC (Zen 2+)
- [ ] Python 3.8+ compatible
- [ ] 80%+ code coverage
- [ ] <5% runtime overhead
- [ ] Pass all integration tests

### Usability Metrics
- [ ] One-command installation
- [ ] Works with Slurm out-of-box
- [ ] Clear error messages
- [ ] Complete documentation
- [ ] Tutorial videos

### Community Metrics
- [ ] 10+ GitHub stars
- [ ] 3+ external contributors
- [ ] 5+ production deployments
- [ ] Active user forum

---

## Migration Guide for Users

### For Existing Users

**Step 1: Backup**
```bash
tar czf pompp_backup.tar.gz $POMPP_TOOLS_HOME
```

**Step 2: Update**
```bash
git pull origin main
./configure --prefix=$POMPP_TOOLS_HOME
make clean && make && make install
```

**Step 3: Migrate Scripts**
```bash
# Auto-migrate DSL scripts
pompp_migrate_dsl old_script.pd > new_script.pd

# Update Python to 3
2to3 -w custom_scripts/
```

**Step 4: Test**
```bash
make test
pompp_verify_installation
```

### Breaking Changes

**v2.0 Breaking Changes:**
- Python 2 no longer supported
- Old XML storage migrated to SQLite
- Some DSL syntax changes (backward compatible mode available)
- Requires kernel 4.x+ (dropped 2.6 support)

---

## Timeline

```
Month 1: Critical Fixes
├── Week 1: DSL fixes, Python 3 migration starts
├── Week 2: Python 3 migration complete, logging added
├── Week 3: Documentation updates, environment validation
└── Week 4: Testing critical fixes

Month 2: Hardware Support - Intel
├── Week 5-6: Haswell, Broadwell, Skylake support
├── Week 7: Cascade Lake, Ice Lake support
├── Week 8: Sapphire Rapids support
└── Testing on real hardware

Month 3: Hardware Support - AMD & Schedulers
├── Week 9: AMD EPYC support
├── Week 10: ARM support (optional)
├── Week 11-12: Slurm integration
├── Week 13: PBS Pro integration
└── Week 14: Scheduler testing

Month 4: DSL Enhancements
├── Week 15-16: Variables, expressions
├── Week 17: Conditionals, enhanced loops
└── Week 18: Job dependencies, result analysis

Month 5: Testing & Containers
├── Week 19-20: Unit tests
├── Week 21-22: Integration tests
├── Week 23: Docker support
├── Week 24: Singularity support
└── Week 25: CI/CD pipeline

Month 6+: Advanced Features (Optional)
├── Week 26-28: Web interface
├── Week 29-30: ML integration
└── Ongoing: Maintenance, community building
```

---

## Deliverables

### Code
- [ ] Modernized C library with multi-arch support
- [ ] Python 3 scripts
- [ ] Enhanced DSL with v2.0 features
- [ ] Scheduler adapters (Slurm, PBS)
- [ ] Comprehensive test suite
- [ ] Container images (Docker, Singularity)

### Documentation
- [ ] Updated README
- [ ] API reference
- [ ] User guide
- [ ] Developer guide
- [ ] Migration guide
- [ ] Tutorial videos

### Infrastructure
- [ ] CI/CD pipeline
- [ ] Automated releases
- [ ] Package repositories (apt, yum)
- [ ] Container registry

---

**Next Steps:** Begin Phase 1 implementation

**Status:** Ready to proceed
