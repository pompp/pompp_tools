# PomPP DSL v2.0 Enhancements

**Version:** 2.0
**Date:** November 17, 2024
**Status:** Alpha

## Overview

PomPP DSL v2.0 introduces major enhancements to the Domain-Specific Language for HPC power management. This version maintains backward compatibility with v0.83 while adding modern programming features.

## What's New in v2.0

### 1. Variables and Expressions

Variables allow you to store and reuse values throughout your scripts.

**Syntax:**
- Variables start with `$` (e.g., `$nodeCount`, `$powerLimit`)
- Assignment: `$variable = expression`

**Examples:**

```pompp
# Basic variable assignment
$nodeCount = 16
$threadsPerNode = 24
$totalThreads = $nodeCount * $threadsPerNode

# Using variables in commands
CREATE JOB myJob
SET myJob NUM_OF_THREADS $totalThreads
SET myJob POMPP_TOTAL_NODES $nodeCount

# String variables
$jobName = 'power_opt_job'
$execPath = '/home/user/apps/myapp'
SET myJob EXEC_PATH $execPath
```

### 2. Expressions and Operators

Full expression support with arithmetic, relational, and logical operators.

**Arithmetic Operators:**
- `+` : Addition
- `-` : Subtraction
- `*` : Multiplication
- `/` : Division
- `%` : Modulo

**Relational Operators:**
- `==` : Equal to
- `!=` : Not equal to
- `<`  : Less than
- `>`  : Greater than
- `<=` : Less than or equal
- `>=` : Greater than or equal

**Logical Operators:**
- `&&` : Logical AND
- `||` : Logical OR
- `!`  : Logical NOT

**Examples:**

```pompp
# Arithmetic expressions
$cores = 24
$nodes = 8
$totalCores = $cores * $nodes

# Complex calculations
$pkgPower = 150.0
$dramPower = 50.0
$totalPower = ($pkgPower + $dramPower) * $nodes

# Relational expressions (used in conditionals)
$hasEnoughNodes = $nodes >= 8
$isPowerOptimal = $totalPower < 2000.0
```

### 3. Conditional Statements (IF/ELSE)

Make decisions based on conditions.

**Syntax:**

```pompp
IF (condition) THEN
    statements...
ELSE
    statements...
END IF
```

**Examples:**

```pompp
# Example 1: Power limit adjustment
$measuredPower = 1800.0
$powerLimit = 2000.0

IF ($measuredPower > $powerLimit) THEN
    PRINT 'Power exceeds limit, reducing...'
    $newLimit = $powerLimit * 0.9
    SET myMachine POMPP_PKG_TDP $newLimit
ELSE
    PRINT 'Power within limits'
END IF

# Example 2: Node count validation
$requestedNodes = 16
$availableNodes = 32

IF ($requestedNodes > $availableNodes) THEN
    PRINT 'Not enough nodes available'
    $requestedNodes = $availableNodes
END IF

CREATE JOB myJob
SET myJob POMPP_TOTAL_NODES $requestedNodes

# Example 3: Nested conditionals
$jobType = 'compute'
$nodeCount = 8

IF ($jobType == 'compute') THEN
    IF ($nodeCount > 16) THEN
        SET myJob CONTROL_MODE 'RAPL'
    ELSE
        SET myJob CONTROL_MODE 'FREQ'
    END IF
ELSE
    SET myJob CONTROL_MODE 'NONE'
END IF
```

### 4. Enhanced Loop Syntax

More powerful and flexible loop constructs.

**Range Loops (with named variable):**

```pompp
# Old syntax (v0.83)
LOOP (IN 0 -> 10) DO
    # Cannot reference loop counter
END LOOP

# New syntax (v2.0)
LOOP $i IN 0 -> 10 DO
    PRINT $i
    CREATE JOB job_$i
    SET job_$i POMPP_TOTAL_NODES $i
END LOOP
```

**Count Loops:**

```pompp
# Repeat N times
$iterations = 5
LOOP $i IN $iterations DO
    PRINT 'Iteration: '
    PRINT $i
END LOOP
```

**Array/List Iteration:**

```pompp
# Iterate over a list (future feature)
$nodeList = ['node01', 'node02', 'node03']
LOOP $node OVER $nodeList DO
    PRINT $node
END LOOP
```

**Nested Loops:**

```pompp
# Create a grid of jobs
$rows = 4
$cols = 8

LOOP $r IN 0 -> $rows DO
    LOOP $c IN 0 -> $cols DO
        $jobId = $r * $cols + $c
        CREATE JOB job_$jobId
        SET job_$jobId NUM_OF_THREADS 24
    END LOOP
END LOOP
```

### 5. Print Statement for Debugging

Output values and debug information.

**Syntax:**

```pompp
PRINT expression
```

**Examples:**

```pompp
# Print literals
PRINT 'Starting power optimization...'

# Print variables
$nodeCount = 16
PRINT 'Node count: '
PRINT $nodeCount

# Print expressions
$cores = 24
$nodes = 8
PRINT $cores * $nodes

# Debug information
$powerLimit = 150.0
PRINT 'Power limit set to: '
PRINT $powerLimit
PRINT ' Watts'
```

### 6. Function Definitions (Future)

Define reusable procedures (planned for v2.1).

**Proposed Syntax:**

```pompp
FUNCTION calculatePower($nodes, $pkgPower, $dramPower)
    $totalPower = ($pkgPower + $dramPower) * $nodes
    RETURN $totalPower
END FUNCTION

# Usage
$power = calculatePower(8, 150.0, 50.0)
PRINT $power
```

## Complete Examples

### Example 1: Adaptive Power Management

```pompp
# Configuration
$targetPower = 2000.0
$nodeCount = 16
$pkgTDP = 150.0
$dramTDP = 50.0

# Calculate current power consumption
$currentPower = ($pkgTDP + $dramTDP) * $nodeCount
PRINT 'Current power: '
PRINT $currentPower

# Adjust if exceeding target
IF ($currentPower > $targetPower) THEN
    PRINT 'Exceeds target, reducing TDP...'

    # Calculate new TDP
    $totalTDP = $pkgTDP + $dramTDP
    $targetTDP = $targetPower / $nodeCount
    $scaleFactor = $targetTDP / $totalTDP

    $newPkgTDP = $pkgTDP * $scaleFactor
    $newDramTDP = $dramTDP * $scaleFactor

    # Apply new limits
    CREATE MACHINE myCluster
    SET myCluster POMPP_PKG_TDP $newPkgTDP
    SET myCluster POMPP_DRAM_TDP $newDramTDP

    PRINT 'New PKG TDP: '
    PRINT $newPkgTDP
    PRINT 'New DRAM TDP: '
    PRINT $newDramTDP
ELSE
    PRINT 'Power within target'
END IF
```

### Example 2: Job Parameter Sweep

```pompp
# Parameter sweep for different node counts
$minNodes = 4
$maxNodes = 32
$step = 4

LOOP $nodes IN $minNodes -> $maxNodes DO
    # Skip if not a multiple of step
    $remainder = $nodes % $step
    IF ($remainder == 0) THEN
        # Create job for this configuration
        CREATE JOB sweep_job_$nodes
        SET sweep_job_$nodes POMPP_TOTAL_NODES $nodes
        SET sweep_job_$nodes NUM_OF_THREADS 24
        SET sweep_job_$nodes EXEC_PATH '/home/user/apps/benchmark'

        # Power limit based on node count
        $basePower = 150.0
        $powerLimit = $basePower * $nodes
        SET sweep_job_$nodes POMPP_PKG_TDP $powerLimit

        # Submit job
        SUBMIT sweep_job_$nodes

        PRINT 'Submitted job with '
        PRINT $nodes
        PRINT ' nodes'
    END IF
END LOOP
```

### Example 3: Multi-Stage Workflow

```pompp
# Stage 1: Calibration
$calibNodes = 4
CREATE JOB calibration
SET calibration POMPP_TOTAL_NODES $calibNodes
SET calibration NUM_OF_THREADS 24
SET calibration EXEC_PATH '/home/user/pompp/calibrate'
SUBMIT calibration

# Stage 2: Profiling (only if enough nodes)
$profileNodes = 16
$availableNodes = 32

IF ($profileNodes <= $availableNodes) THEN
    CREATE JOB profiling
    SET profiling POMPP_TOTAL_NODES $profileNodes
    SET profiling NUM_OF_THREADS 48
    SET profiling EXEC_PATH '/home/user/pompp/profile'
    SUBMIT profiling
ELSE
    PRINT 'Insufficient nodes for profiling'
END IF

# Stage 3: Production runs with different power limits
$powerLimits = [120.0, 140.0, 160.0, 180.0]
$runNodes = 32

LOOP $limit OVER $powerLimits DO
    CREATE JOB production_$limit
    SET production_$limit POMPP_TOTAL_NODES $runNodes
    SET production_$limit NUM_OF_THREADS 96
    SET production_$limit POMPP_PKG_TDP $limit
    SET production_$limit EXEC_PATH '/home/user/apps/production'
    SUBMIT production_$limit
END LOOP
```

## Backward Compatibility

All v0.83 scripts remain valid in v2.0:

**v0.83 Script:**
```pompp
CREATE MACHINE cluster1
SET cluster1 POMPP_TOTAL_NODES 16
CREATE JOB myJob
SET myJob NUM_OF_THREADS 384
SUBMIT myJob
```

**Still works in v2.0**, but can be enhanced:

```pompp
# Enhanced version with v2.0 features
$nodeCount = 16
$coresPerNode = 24
$totalThreads = $nodeCount * $coresPerNode

CREATE MACHINE cluster1
SET cluster1 POMPP_TOTAL_NODES $nodeCount

CREATE JOB myJob
SET myJob NUM_OF_THREADS $totalThreads

IF ($totalThreads > 256) THEN
    PRINT 'Large job, enabling RAPL control'
    SET myJob CONTROL_MODE 'RAPL'
END IF

SUBMIT myJob
```

## Migration Guide

### From v0.83 to v2.0

1. **Update Grammar File:**
   - Use `pompp_dsl_v2.g4` instead of `pompp_dsl.g4`
   - Regenerate parser with ANTLR4

2. **Update Scripts (Optional):**
   - Existing scripts work as-is
   - Gradually add variables and conditionals for better maintainability

3. **New Loop Syntax:**
   - Old: `LOOP (IN 0 -> 10) DO`
   - New: `LOOP $i IN 0 -> 10 DO` (with named variable)
   - Old syntax still supported for backward compatibility

4. **Test Thoroughly:**
   - Test existing scripts with v2.0 parser
   - Add unit tests for new features

## Implementation Status

### ✅ Completed (Grammar)
- [x] Variable syntax
- [x] Expression parsing
- [x] Conditional statements (IF/ELSE)
- [x] Enhanced loop syntax
- [x] Print statement
- [x] Arithmetic operators
- [x] Relational operators
- [x] Logical operators

### 🚧 In Progress (Implementation)
- [ ] Variable storage and retrieval
- [ ] Expression evaluation
- [ ] Conditional execution
- [ ] Loop variable binding
- [ ] Type checking
- [ ] Error messages

### 📋 Planned (v2.1+)
- [ ] Function definitions
- [ ] Arrays/Lists
- [ ] String interpolation
- [ ] Break/Continue in loops
- [ ] Try/Catch error handling
- [ ] Import/Include statements
- [ ] JSON/XML data import

## Development Roadmap

### Phase 1: Core Features (Current)
- Variables and expressions
- Conditionals
- Enhanced loops
- Basic type system

### Phase 2: Advanced Features (v2.1)
- Functions/procedures
- Arrays and lists
- String manipulation
- File I/O

### Phase 3: Integration (v2.2)
- Scheduler integration
- Real-time monitoring
- Adaptive control
- Machine learning integration

### Phase 4: Ecosystem (v2.3)
- Package management
- Library system
- IDE support
- Debugging tools

## See Also

- [DSL_LANGUAGE_REFERENCE.md](DSL_LANGUAGE_REFERENCE.md) - Complete language reference
- [DSL_IMPROVEMENT_PLAN.md](DSL_IMPROVEMENT_PLAN.md) - Original improvement plan
- [MODERNIZATION_PLAN.md](MODERNIZATION_PLAN.md) - Overall modernization roadmap

## Contributing

To contribute to DSL v2.0 development:

1. Review the grammar file: `src/dsl/pompp_dsl_v2.g4`
2. Implement interpreter features in Java
3. Add test cases for new features
4. Update documentation
5. Submit pull requests

## License

Copyright (c) 2024, The PomPP research team.

This software is part of the PomPP project supported by JST CREST.
