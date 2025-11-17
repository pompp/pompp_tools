# PomPP DSL Language Reference

**Version:** 0.83
**Last Updated:** October 3, 2017
**Status:** Current implementation (with identified issues)

## Table of Contents

1. [Introduction](#introduction)
2. [Syntax Overview](#syntax-overview)
3. [Data Types](#data-types)
4. [Object Types](#object-types)
5. [Statements](#statements)
6. [Properties](#properties)
7. [Control Flow](#control-flow)
8. [Code Instrumentation](#code-instrumentation)
9. [Examples](#examples)
10. [Error Messages](#error-messages)
11. [Known Limitations](#known-limitations)

## Introduction

The PomPP DSL (Domain Specific Language) provides a high-level interface for configuring and managing power optimization jobs on HPC systems. It allows users to:

- Define machine configurations
- Create and manage optimization jobs
- Submit calibration, profiling, and optimization tasks
- Instrument source code with power measurement calls

## Syntax Overview

### Basic Structure

```
statements : statement+
statement  : command NL
```

### Comments

```
# This is a comment
CREATE MACHINE my_machine  # Comments can appear at end of line
```

### Case Sensitivity

All keywords are CASE-SENSITIVE and must be in UPPERCASE:
- Correct: `CREATE MACHINE test`
- Wrong: `create machine test`

### Line Endings

Each statement must be on its own line. Multi-line statements are not supported.

## Data Types

### Integer

Whole numbers (positive only).

**Syntax:**
```antlr
Integer : '0'..'9' | '1'..'9'('0'..'9')+ ;
```

**Examples:**
```
0
42
1000
```

**Limitations:**
- No negative numbers supported
- No underscores for readability (e.g., cannot write `1_000_000`)

### Floating

Decimal numbers (positive only).

**Syntax:**
```antlr
Floating : '0'..'9''.'('0'..'9')+
         | '1'..'9'('0'..'9')+'.'('0'..'9')+ ;
```

**Examples:**
```
0.5
130.0
62.5
```

**Limitations:**
- Must have digits before decimal point (`.5` is invalid)
- No negative numbers
- No scientific notation (e.g., `1.5e10` is invalid)

### String

Alphanumeric identifiers.

**Syntax:**
```antlr
String : [-.:a-zA-Z0-9_]+ ;
```

**Examples:**
```
my_machine
HA8000K
job_1
test.machine
```

**Limitations:**
- No spaces allowed
- No special characters except `-`, `.`, `:`, `_`
- No quotes needed (unless using Options type)

### Absolute_Path

File system paths (must be absolute).

**Syntax:**
```antlr
Absolute_Path : ( '/' String )+ ;
```

**Examples:**
```
/home/user/app.exe
/usr/local/bin/microbench
/path/to/model.py
```

**Limitations:**
- Must start with `/`
- Relative paths not supported
- No space in path components

### Options

Quoted string for command-line options.

**Syntax:**
```antlr
Options : '"' ~('\r' | '\n')* '"' ;
```

**Examples:**
```
""
"-np 256 --bind-to core"
"--whatever -flag value"
```

**Note:** This is the only way to include spaces in values.

## Object Types

### MACHINE

Represents an HPC cluster/machine configuration.

**Required Properties:**
- `POMPP_NPKGS_PER_NODE` - Number of CPU packages per node
- `POMPP_NCORES_PER_PKG` - Number of cores per package
- `POMPP_TOTAL_NODES` - Total nodes in system
- `POMPP_MAX_FREQ` - Maximum CPU frequency (unit: 100MHz)
- `POMPP_MIN_FREQ` - Minimum CPU frequency (unit: 100MHz)
- `POMPP_PKG_TDP` - CPU TDP (watts)
- `POMPP_DRAM_TDP` - DRAM TDP (watts)
- `POMPP_PKG_MIN` - Minimum CPU power (watts)
- `POMPP_DRAM_MIN` - Minimum DRAM power (watts)
- `POMPP_MODULE_MIN` - Minimum module power (watts)

**Example:**
```
CREATE MACHINE my_cluster
ADD my_cluster POMPP_NPKGS_PER_NODE 2
ADD my_cluster POMPP_NCORES_PER_PKG 24
ADD my_cluster POMPP_TOTAL_NODES 100
ADD my_cluster POMPP_MAX_FREQ 28
ADD my_cluster POMPP_MIN_FREQ 12
ADD my_cluster POMPP_PKG_TDP 150.0
ADD my_cluster POMPP_DRAM_TDP 68.0
ADD my_cluster POMPP_PKG_MIN 64.0
ADD my_cluster POMPP_DRAM_MIN 30.0
ADD my_cluster POMPP_MODULE_MIN 94.0
```

### JOB

Represents a task to execute.

**Required Properties:**
- `JOB_TYPE` - Type of job (GENERAL, CALIBRATION, PROFILING, OPTIMIZATION)
- `EXEC_PATH` - Path to executable
- `NUM_OF_THREADS` - Number of threads/processes

**Optional Properties:**
- `ITERATIONS` - Number of iterations (default: 10 for CALIBRATION, 1 for others)
- `ELAPSED_TIME` - Wall time limit (default: 00:01:00)
- `PVT_PATH` - Power variation table path
- `OPTIONS` - Command-line options for executable
- `MODULE_POWER` - Power cap in watts (required for OPTIMIZATION)
- `CONTROL_MODE` - Control mode: "rapl" or "freq" (default: rapl)
- `PROFILE_NAME` - Profile name (required for PROFILING and OPTIMIZATION)
- `MODEL_TO_USE` - Model object name (optional for OPTIMIZATION)

**Job Types:**

1. **GENERAL**: Regular job execution without power management
2. **CALIBRATION**: Generate power variation table (PVT)
3. **PROFILING**: Measure power parameters
4. **OPTIMIZATION**: Run with power optimization

**Example:**
```
CREATE JOB my_job
ADD my_job JOB_TYPE OPTIMIZATION
ADD my_job EXEC_PATH /home/user/app.exe
ADD my_job NUM_OF_THREADS 256
ADD my_job MODULE_POWER 85.0
ADD my_job PROFILE_NAME my_app_profile
ADD my_job OPTIONS "-n 1000 --verbose"
```

### MODEL

Represents a custom power model.

**Required Properties:**
- `MODEL_PATH` - Path to model implementation (Python script)

**Example:**
```
CREATE MODEL custom_model
ADD custom_model MODEL_PATH /path/to/my_model.py
```

## Statements

### CREATE

Create a new object.

**Syntax:**
```
CREATE Type object_name
```

**Parameters:**
- `Type`: MACHINE, JOB, or MODEL
- `object_name`: Unique identifier

**Example:**
```
CREATE MACHINE cluster1
CREATE JOB benchmark
CREATE MODEL linear_model
```

**Errors:**
- Object already exists

### DELETE

Delete an existing object.

**Syntax:**
```
DELETE object_name
```

**Example:**
```
DELETE old_job
```

**Errors:**
- Object does not exist

### ADD

Add a property to an object.

**Syntax:**
```
ADD object_name Property value
```

**Value Types:**
- Integer
- Floating
- Absolute_Path
- String
- Options (quoted string)

**Example:**
```
ADD machine1 POMPP_NPKGS_PER_NODE 2
ADD job1 MODULE_POWER 90.5
ADD job1 EXEC_PATH /path/to/app
ADD job1 OPTIONS "-np 256 --verbose"
```

**Errors:**
- Object does not exist
- Property already added

### REMOVE

Remove a property from an object.

**Syntax:**
```
REMOVE object_name Property
```

**Example:**
```
REMOVE job1 MODULE_POWER
```

**Errors:**
- Object does not exist
- Property does not exist

### SET

Modify an existing property value.

**Syntax:**
```
SET object_name Property new_value
```

**Example:**
```
SET job1 MODULE_POWER 85.0
SET job1 JOB_TYPE OPTIMIZATION
```

**Errors:**
- Object does not exist
- Property does not exist

### GET

Display property value(s).

**Syntax:**
```
GET object_name Property
GET object_name ALL
```

**Example:**
```
GET job1 MODULE_POWER
# Output: MODULE_POWER = 85.0

GET job1 ALL
# Output:
# OBJECT_TYPE = JOB
# JOB_TYPE = OPTIMIZATION
# EXEC_PATH = /path/to/app
# NUM_OF_THREADS = 256
# MODULE_POWER = 85.0
```

**Errors:**
- Object does not exist
- Property does not exist (unless using ALL)

### LIST

List all objects of a given type.

**Syntax:**
```
LIST Type
LIST ALL
```

**Example:**
```
LIST MACHINE
# Output: [ cluster1, MACHINE ]
#         [ cluster2, MACHINE ]

LIST ALL
# Output: [ cluster1, MACHINE ]
#         [ job1, JOB ]
#         [ model1, MODEL ]
```

**Errors:**
- None (empty output if no objects)

### SWITCH

Activate a MACHINE configuration.

**Syntax:**
```
SWITCH machine_name
```

**Effect:**
- Writes machine configuration to `$POMPP_TOOLS_HOME/etc/machine.conf`
- Backs up existing configuration with timestamp

**Example:**
```
SWITCH production_cluster
```

**Errors:**
- Object does not exist
- Object is not a MACHINE type

### SUBMIT

Submit a JOB for execution.

**Syntax:**
```
SUBMIT job_name
```

**Effect:**
Generates and executes a shell script based on JOB_TYPE:
- **CALIBRATION**: Runs `mpirun-ubmt.sh`
- **PROFILING**: Runs `mpirun-prof.sh`
- **OPTIMIZATION**: Runs `mpirun-opt.sh`
- **GENERAL**: Generates batch script (for PJM scheduler)

**Example:**
```
SUBMIT my_optimization_job
```

**Errors:**
- Object does not exist
- Object is not a JOB type
- Missing required properties

**Note:** In current implementation, scripts are generated but not automatically executed (execution is commented out in code).

### INSERT

Insert PomPP library call into source code.

**Syntax:**
```
INSERT file_path line_number language library_call [section_name]
```

**Parameters:**
- `file_path`: Absolute path to source file
- `line_number`: Line number to insert (1-indexed)
- `language`: C or Fortran
- `library_call`: POMPP_Init, POMPP_Finalize, POMPP_Start_Sec, POMPP_Stop_Sec
- `section_name`: Required for POMPP_Start_Sec and POMPP_Stop_Sec

**Example:**
```
INSERT /path/to/app.c 10 C POMPP_Init
INSERT /path/to/app.c 100 C POMPP_Finalize
INSERT /path/to/app.c 50 C POMPP_Start_Sec main_loop
INSERT /path/to/app.c 80 C POMPP_Stop_Sec main_loop
```

**Generated Code (C):**
```c
POMPP_Init(argc, argv);
POMPP_Finalize();
POMPP_Start_section("main_loop");
POMPP_Stop_section("main_loop");
```

**Generated Code (Fortran):**
```fortran
      call POMPP_Init()
      call POMPP_Finalize()
      call POMPP_Start_section("main_loop")
      call POMPP_Stop_section("main_loop")
```

**Errors:**
- File not found
- Invalid line number

### COMMENTOUT

Comment out a line in source code.

**Syntax:**
```
COMMENTOUT file_path line_number language
```

**Parameters:**
- `file_path`: Absolute path to source file
- `line_number`: Line number to comment (1-indexed)
- `language`: C or Fortran

**Example:**
```
COMMENTOUT /path/to/app.c 42 C
COMMENTOUT /path/to/app.f90 15 Fortran
```

**Effect:**
- C: Prepends `// ` to line
- Fortran: Prepends `! ` to line

**Errors:**
- File not found
- Invalid line number

## Properties

### Complete Property List

#### Machine Properties
| Property | Type | Unit | Description |
|----------|------|------|-------------|
| POMPP_NPKGS_PER_NODE | Integer | count | CPUs per node |
| POMPP_NCORES_PER_PKG | Integer | count | Cores per CPU |
| POMPP_TOTAL_NODES | Integer | count | Total nodes in system |
| POMPP_MAX_FREQ | Integer | 100MHz | Maximum CPU frequency |
| POMPP_MIN_FREQ | Integer | 100MHz | Minimum CPU frequency |
| POMPP_PKG_TDP | Floating | watts | CPU TDP |
| POMPP_DRAM_TDP | Floating | watts | DRAM TDP |
| POMPP_PKG_MIN | Floating | watts | Minimum CPU power |
| POMPP_DRAM_MIN | Floating | watts | Minimum DRAM power |
| POMPP_MODULE_MIN | Floating | watts | Minimum module power |

#### Job Properties
| Property | Type | Values | Description |
|----------|------|--------|-------------|
| OBJECT_TYPE | String | JOB | Auto-set on creation |
| JOB_TYPE | String | GENERAL, CALIBRATION, PROFILING, OPTIMIZATION | Job execution mode |
| EXEC_PATH | Absolute_Path | - | Path to executable |
| NUM_OF_THREADS | Integer | - | Number of MPI processes |
| ITERATIONS | Integer | - | Number of iterations (default: 10) |
| ELAPSED_TIME | String | HH:MM:SS | Wall time limit (default: 00:01:00) |
| PVT_PATH | Absolute_Path | - | Power variation table path |
| OPTIONS | Options | - | Command-line options |
| MODULE_POWER | Floating | watts | Power cap (required for OPTIMIZATION) |
| CONTROL_MODE | String | rapl, freq | Power control mode (default: rapl) |
| PROFILE_NAME | String | - | Profile identifier |

#### Model Properties
| Property | Type | Description |
|----------|------|-------------|
| MODEL_PATH | Absolute_Path | Path to model script |

## Control Flow

### LOOP

Execute statements multiple times.

**Syntax:**
```
LOOP (IN start -> end) DO
  statements
END LOOP
```

**Parameters:**
- `start`: Starting value (inclusive)
- `end`: Ending value (inclusive)

**Example:**
```
LOOP (IN 1 -> 5) DO
  CREATE JOB job_1
  ADD job_1 JOB_TYPE GENERAL
  DELETE job_1
END LOOP
```

**Limitations:**
- Counter value not accessible in loop body
- Cannot use counter in object names or values
- No break/continue support
- No nested loops (untested)

**Current Workaround:**
Use external shell script to generate DSL code.

## Code Instrumentation

### Workflow

1. **Analyze source code** with PDT:
```bash
cparse myapp.c  # For C
gfparse myapp.f90  # For Fortran
```

2. **Use DSL to insert calls**:
```
# Initialize library
INSERT /path/to/myapp.c 15 C POMPP_Init

# Mark sections
INSERT /path/to/myapp.c 50 C POMPP_Start_Sec compute
INSERT /path/to/myapp.c 200 C POMPP_Stop_Sec compute

# Finalize library
INSERT /path/to/myapp.c 250 C POMPP_Finalize
```

3. **Compile with PomPP library**:
```bash
mpicc myapp.c -I$POMPP_TOOLS_HOME/include -L$POMPP_TOOLS_HOME/lib -lric
```

4. **Set capabilities**:
```bash
sudo setcap cap_sys_rawio=ep myapp
```

## Examples

### Complete Workflow Example

```
# Step 1: Define machine configuration
CREATE MACHINE my_cluster
ADD my_cluster POMPP_NPKGS_PER_NODE 2
ADD my_cluster POMPP_NCORES_PER_PKG 18
ADD my_cluster POMPP_TOTAL_NODES 64
ADD my_cluster POMPP_MAX_FREQ 24
ADD my_cluster POMPP_MIN_FREQ 12
ADD my_cluster POMPP_PKG_TDP 140.0
ADD my_cluster POMPP_DRAM_TDP 60.0
ADD my_cluster POMPP_PKG_MIN 60.0
ADD my_cluster POMPP_DRAM_MIN 28.0
ADD my_cluster POMPP_MODULE_MIN 88.0
SWITCH my_cluster

# Step 2: Calibration job
CREATE JOB calibrate
ADD calibrate JOB_TYPE CALIBRATION
ADD calibrate EXEC_PATH /apps/microbench/ep.exe
ADD calibrate NUM_OF_THREADS 128
ADD calibrate ITERATIONS 20
SUBMIT calibrate

# Step 3: Profile application
CREATE JOB profile_app
ADD profile_app JOB_TYPE PROFILING
ADD profile_app EXEC_PATH /home/user/myapp.exe
ADD profile_app NUM_OF_THREADS 128
ADD profile_app PROFILE_NAME myapp_baseline
ADD profile_app OPTIONS "-n 10000 --iterations 100"
SUBMIT profile_app

# Step 4: Optimize execution
CREATE JOB optimize_app
ADD optimize_app JOB_TYPE OPTIMIZATION
ADD optimize_app EXEC_PATH /home/user/myapp.exe
ADD optimize_app NUM_OF_THREADS 128
ADD optimize_app MODULE_POWER 90.0
ADD optimize_app PROFILE_NAME myapp_baseline
ADD optimize_app CONTROL_MODE rapl
SUBMIT optimize_app

# Step 5: Query results
GET optimize_app ALL
LIST JOB
```

### Custom Model Example

```
# Create custom power model
CREATE MODEL ml_model
ADD ml_model MODEL_PATH /home/user/models/lstm_power_model.py

# Use in optimization job
CREATE JOB optimized_run
ADD optimized_run JOB_TYPE OPTIMIZATION
ADD optimized_run EXEC_PATH /apps/cfd/solver.exe
ADD optimized_run NUM_OF_THREADS 256
ADD optimized_run MODULE_POWER 85.0
ADD optimized_run PROFILE_NAME cfd_profile
ADD optimized_run MODEL_TO_USE ml_model
SUBMIT optimized_run
```

### Source Instrumentation Example

```
# Instrument C application
INSERT /home/user/cfd_solver.c 50 C POMPP_Init
INSERT /home/user/cfd_solver.c 1500 C POMPP_Finalize

# Mark critical sections
INSERT /home/user/cfd_solver.c 200 C POMPP_Start_Sec initialization
INSERT /home/user/cfd_solver.c 350 C POMPP_Stop_Sec initialization

INSERT /home/user/cfd_solver.c 400 C POMPP_Start_Sec main_loop
INSERT /home/user/cfd_solver.c 1400 C POMPP_Stop_Sec main_loop

# Comment out debug code
COMMENTOUT /home/user/cfd_solver.c 750 C
COMMENTOUT /home/user/cfd_solver.c 751 C
```

## Error Messages

### Common Errors

| Error | Cause | Solution |
|-------|-------|----------|
| "Object X already created" | CREATE on existing object | Use different name or DELETE first |
| "Object X does not exist" | Operation on non-existent object | Check spelling, use LIST to verify |
| "Property X already added" | ADD on existing property | Use SET to modify instead |
| "Property X does not exist" | GET/SET/REMOVE on missing property | Use GET ALL to see available properties |
| "Object X is not a MACHINE" | SWITCH on non-MACHINE | Verify object type with GET X OBJECT_TYPE |
| "Object X is not a JOB" | SUBMIT on non-JOB | Create as JOB type |
| "JOB X does not have EXEC_PATH" | SUBMIT without required property | Use ADD to set required properties |
| "Model X is not a MODEL" | Invalid MODEL_TO_USE reference | Check model object type |

### Environment Errors

| Error | Cause | Solution |
|-------|-------|----------|
| NullPointerException | POMPP_TOOLS_HOME not set | `export POMPP_TOOLS_HOME=/path/to/pompp_tools` |
| File not found | Invalid path | Verify paths are absolute and correct |
| Permission denied | Cannot write to etc/ | Check directory permissions |

## Known Limitations

### Language Limitations

1. **No variables**: Cannot store/reuse values
```
# NOT SUPPORTED
VAR power = 85.0
SET job1 MODULE_POWER $power
```

2. **No expressions**: Cannot compute values
```
# NOT SUPPORTED
SET job1 NUM_OF_THREADS (64 * 2)
```

3. **No conditionals**: Cannot branch based on conditions
```
# NOT SUPPORTED
IF power > 100.0 THEN
  SET job1 CONTROL_MODE rapl
ELSE
  SET job1 CONTROL_MODE freq
END IF
```

4. **Limited loops**: Counter not accessible
```
# NOT SUPPORTED
LOOP (IN 1 -> 5) DO
  CREATE JOB job_$COUNTER  # Cannot use counter
END LOOP
```

5. **No functions**: Cannot define reusable code blocks

6. **No arrays**: Cannot group objects

7. **No error handling**: Cannot catch/handle errors
```
# NOT SUPPORTED
TRY
  SUBMIT risky_job
CATCH error
  DELETE risky_job
END TRY
```

### Implementation Limitations

1. **Job submission commented out**: Generated scripts must be manually executed

2. **No transaction support**: Partial failures leave inconsistent state

3. **Limited validation**: Invalid property values not detected until runtime

4. **Flat namespace**: All objects in single global scope

5. **No undo**: Cannot rollback changes

6. **XML storage**: Not scalable for large numbers of objects

7. **Hardcoded scheduler**: Only supports PJM (partially)

### Type System Limitations

1. **No negative numbers**: Cannot express negative values

2. **No booleans**: Cannot use true/false

3. **Restrictive float**: Must have leading digit (`.5` invalid)

4. **No string escaping**: Cannot include quotes in strings

5. **No unicode**: ASCII only

## Best Practices

### Naming Conventions

- Use descriptive names: `cluster_production` not `c1`
- Use underscores for multi-word names: `job_optimize_cfd`
- Include purpose in name: `calibrate_microbench`
- Avoid special characters beyond `_`, `-`, `.`

### Error Prevention

1. **Always check before deleting**:
```
GET my_job ALL
DELETE my_job
```

2. **Use LIST to verify creation**:
```
CREATE JOB test
LIST JOB
```

3. **Set all required properties before SUBMIT**:
```
CREATE JOB my_job
ADD my_job JOB_TYPE OPTIMIZATION
ADD my_job EXEC_PATH /path/to/app
ADD my_job NUM_OF_THREADS 256
ADD my_job MODULE_POWER 85.0
ADD my_job PROFILE_NAME profile1
GET my_job ALL  # Verify
SUBMIT my_job
```

### Organization

1. **Group related operations**:
```
# Machine configuration
CREATE MACHINE cluster1
ADD cluster1 ...
SWITCH cluster1

# Calibration
CREATE JOB cal
ADD cal ...
SUBMIT cal

# Profiling
CREATE JOB prof
ADD prof ...
SUBMIT prof
```

2. **Comment your DSL scripts**:
```
# Production cluster configuration (updated 2024-01-15)
CREATE MACHINE prod_cluster
# ... configuration ...

# Optimization for CFD solver v2.3
CREATE JOB cfd_opt
# ... setup ...
```

3. **Use separate files for different purposes**:
- `machine_config.pd` - Machine definitions
- `calibration.pd` - Calibration jobs
- `profiling.pd` - Profiling jobs
- `optimization.pd` - Optimization jobs

## Future Enhancements

See `DSL_IMPROVEMENT_PLAN.md` for planned improvements including:
- Variables and expressions
- Conditionals and advanced control flow
- Error handling
- Job dependencies
- Result analysis
- And more...

## Appendix: Grammar Summary

```antlr
// Complete ANTLR grammar
grammar pompp_dsl;

statements : ( loopStatement NL | createStatement NL | addStatement NL |
               deleteStatement NL | removeStatement NL | listStatement NL |
               getStatement NL| setStatement NL | switchStatement NL |
               submitStatement NL | insertStatement NL |
               commentOutStatement NL )+;

createStatement : 'CREATE' Type object ;
deleteStatement : 'DELETE' object ;
addStatement : 'ADD' object Property ( Integer | Floating | Absolute_Path | String | Options ) ;
removeStatement : 'REMOVE' object Property ;

listStatement : 'LIST' ( Type | 'ALL' ) ;
getStatement : 'GET' object ( Property | 'ALL' ) ;
setStatement : 'SET' object Property ( Integer | Floating | Absolute_Path | String | Options ) ;

switchStatement : 'SWITCH' object ;
submitStatement : 'SUBMIT' object ;

insertStatement : 'INSERT' Absolute_Path Integer Source_Language
                  ( POMPP_Library_Call_App | POMPP_Library_Call_Sec String ) ;
commentOutStatement : 'COMMENTOUT' Absolute_Path Integer Source_Language ;

loopStatement : 'LOOP' '(' loopCounter ')' 'DO' statements 'END' 'LOOP' ;
loopCounter :  'IN' Integer '->' Integer ;

Type : 'MACHINE' | 'JOB' | 'MODEL' ;
Property : 'OBJECT_TYPE' | 'JOB_TYPE' | 'MODEL_PATH' | ... ;
Source_Language : 'C' | 'Fortran' ;

Integer : '0'..'9' | '1'..'9''0'..'9'+ ;
Floating : '0'..'9''.'('0'..'9')+ | '1'..'9'('0'..'9')+'.'('0'..'9')+ ;
String : [-.:a-zA-Z0-9_]+ ;
Absolute_Path : ( '/' String )+ ;
Options : '"' ~('\r' | '\n')* '"' ;

object : String | arrayAccessor ;
arrayAccessor : String arrayNotation ;
arrayNotation:  '[' Integer ']' ;

NL  : '\r'? '\n' ;
LINE_COMMENT : ('#' ~('\r' | '\n')* '\r'? '\n') -> skip;
WS : (' '|'\t')+ -> skip;
```

---

**Document Version:** 1.0
**For PomPP DSL Version:** 0.83
**Feedback:** Please report issues or suggestions for this documentation
