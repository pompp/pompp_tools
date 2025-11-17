# PomPP DSL Improvement Plan

## Executive Summary

This document outlines critical improvements needed for the PomPP DSL to function effectively as a modern HPC power tuning/modeling framework. The current implementation (v0.83, 2017) has significant gaps in functionality, robustness, and usability.

## Current State Assessment

### Strengths
- Clean ANTLR-based grammar foundation
- Clear separation of concerns (lexer/parser/listener)
- Support for multiple job types (CALIBRATION, PROFILING, OPTIMIZATION, GENERAL)
- Source code instrumentation capabilities (INSERT/COMMENTOUT)
- Integration with existing PomPP library and scripts

### Critical Weaknesses

#### 1. DSL Language Design

**Grammar Limitations** (`src/dsl/pompp_dsl.g4`)
- No variables or expressions
- No conditionals (IF/ELSE/SWITCH-CASE)
- Limited loop functionality (counter not accessible in body)
- No error handling constructs (TRY/CATCH)
- Restrictive type system (no negatives, limited float format)
- No comments in DSL code (only LINE_COMMENT)
- No string escaping or multi-line strings

**Missing HPC-Specific Features**
- No batch job arrays
- No job dependencies (DAG workflow)
- No parameter sweeps
- No result collection/aggregation
- No comparison operators
- No mathematical expressions

#### 2. Implementation Quality

**Robustness Issues** (`src/dsl/src/statementsListener.java`)
- Environment variable dependency (`POMPP_TOOLS_HOME`) without validation
- No atomic operations (partial failures possible)
- Commented-out job submission (lines 551, 570, 585, 601)
- Generic exception handling loses error details
- No logging infrastructure
- No undo/rollback capability

**Scalability Concerns**
- Flat XML file storage in single directory
- No database backend option
- Linear search for objects
- No caching mechanism
- Inefficient file I/O patterns

**Code Quality**
- Extensive code duplication across statement handlers
- Hardcoded defaults scattered throughout
- Magic numbers and strings
- No configuration file
- Limited test coverage

#### 3. Documentation

**README Issues** (`doc/README_en`)
- Typos: "Supoercomputers", "Syetem"
- Outdated hardware requirements (Sandy Bridge/Ivy Bridge only)
- No DSL language reference
- Limited examples (only 4 test files)
- No troubleshooting guide
- No API documentation

**Missing Documentation**
- DSL tutorial (PDF not accessible)
- Best practices guide
- Performance tuning guidelines
- Error message catalog
- Migration guide
- Architecture overview

## Improvement Roadmap

### Phase 1: Critical Fixes (Immediate)

#### 1.1 Grammar Enhancements

**Add Variables and Expressions**
```antlr
// Variable declaration and assignment
varDeclaration : 'VAR' Identifier '=' expression ;
assignment : Identifier '=' expression ;

// Expressions
expression : Integer | Floating | String | Identifier
           | expression ('+' | '-' | '*' | '/') expression
           | '(' expression ')' ;
```

**Add Conditionals**
```antlr
ifStatement : 'IF' condition 'THEN' statements
              ('ELSE' statements)?
              'END' 'IF' ;

condition : expression ('==' | '!=' | '<' | '>' | '<=' | '>=') expression
          | condition ('AND' | 'OR') condition
          | 'NOT' condition ;
```

**Improve Loop**
```antlr
// Access loop counter
loopStatement : 'LOOP' Identifier 'IN' Integer '->' Integer 'DO'
                statements
                'END' 'LOOP' ;

// Use counter in body
statements : ... | expression | ... ;
```

**Add Error Handling**
```antlr
tryStatement : 'TRY' statements
               'CATCH' Identifier statements
               'END' 'TRY' ;
```

#### 1.2 Implementation Fixes

**Environment Variable Validation**
```java
public class statementsListener extends pompp_dslBaseListener {
    private static final String POMPP_HOME;

    static {
        POMPP_HOME = System.getenv("POMPP_TOOLS_HOME");
        if (POMPP_HOME == null || POMPP_HOME.isEmpty()) {
            throw new RuntimeException(
                "POMPP_TOOLS_HOME environment variable not set");
        }
    }
}
```

**Transaction Support**
```java
// Backup before modification
private void backupObject(String objectName) throws IOException {
    Path original = Paths.get(POMPP_HOME, "etc", objectName + ".xml");
    Path backup = Paths.get(POMPP_HOME, "etc", ".backup",
                            objectName + ".xml." + System.currentTimeMillis());
    Files.copy(original, backup);
}

// Rollback on failure
private void rollbackObject(String objectName, long timestamp) throws IOException {
    Path backup = Paths.get(POMPP_HOME, "etc", ".backup",
                           objectName + ".xml." + timestamp);
    Path target = Paths.get(POMPP_HOME, "etc", objectName + ".xml");
    Files.copy(backup, target, StandardCopyOption.REPLACE_EXISTING);
}
```

**Proper Logging**
```java
import java.util.logging.*;

public class statementsListener extends pompp_dslBaseListener {
    private static final Logger logger =
        Logger.getLogger(statementsListener.class.getName());

    @Override public void enterCreateStatement(...) {
        logger.info("Creating object: " + ctx.getChild(2).getText());
        try {
            // ... implementation
            logger.fine("Object created successfully");
        } catch (Exception e) {
            logger.severe("Failed to create object: " + e.getMessage());
            throw e;
        }
    }
}
```

#### 1.3 Documentation Updates

**Fix README Typos**
- Line 3: "Supoercomputers" → "Supercomputers"
- Line 23: "Syetem" → "System"

**Add Quick Start Guide**
```markdown
## Quick Start

### 1. Set Environment
export POMPP_TOOLS_HOME=/path/to/pompp_tools
export CLASSPATH=$CLASSPATH:$POMPP_TOOLS_HOME/lib/pompp_dsl.jar

### 2. Create Machine Configuration
cat > my_machine.pd << EOF
CREATE MACHINE my_cluster
ADD my_cluster POMPP_NPKGS_PER_NODE 2
ADD my_cluster POMPP_NCORES_PER_PKG 24
ADD my_cluster POMPP_TOTAL_NODES 100
ADD my_cluster POMPP_MAX_FREQ 28
ADD my_cluster POMPP_MIN_FREQ 12
ADD my_cluster POMPP_PKG_TDP 150.0
ADD my_cluster POMPP_DRAM_TDP 68.0
SWITCH my_cluster
EOF

### 3. Run DSL
java -jar $POMPP_TOOLS_HOME/lib/pompp_dsl.jar my_machine.pd
```

### Phase 2: HPC-Specific Features (Short-term)

#### 2.1 Batch Job Arrays

**Grammar Addition**
```antlr
// Job array syntax
createJobArray : 'CREATE' 'JOBARRAY' Identifier '[' Integer ']' ;
submitJobArray : 'SUBMIT' 'JOBARRAY' Identifier ;

// Parameter sweep
sweepStatement : 'SWEEP' Identifier 'IN' range
                 'FOR' Property 'ON' object
                 'DO' statements
                 'END' 'SWEEP' ;

range : Integer '->' Integer (':' Integer)? ;  // start -> end : step
```

**Usage Example**
```
# Create job array for parameter sweep
CREATE JOBARRAY power_sweep[10]
SWEEP i IN 70 -> 160 : 10
    CREATE JOB job_$i
    ADD job_$i JOB_TYPE OPTIMIZATION
    ADD job_$i MODULE_POWER $i
    ADD job_$i EXEC_PATH /path/to/app
    ADD job_$i NUM_OF_THREADS 256
END SWEEP

SUBMIT JOBARRAY power_sweep
```

#### 2.2 Job Dependencies

**Grammar Addition**
```antlr
// Dependency specification
dependsStatement : 'DEPENDS' object 'ON' objectList ;
objectList : object (',' object)* ;

// Wait for completion
waitStatement : 'WAIT' 'FOR' object ;
```

**Usage Example**
```
# Workflow with dependencies
CREATE JOB calibrate
ADD calibrate JOB_TYPE CALIBRATION
ADD calibrate EXEC_PATH /path/to/microbench

CREATE JOB profile
ADD profile JOB_TYPE PROFILING
DEPENDS profile ON calibrate

CREATE JOB optimize
ADD optimize JOB_TYPE OPTIMIZATION
DEPENDS optimize ON profile

SUBMIT calibrate
SUBMIT profile
SUBMIT optimize
```

#### 2.3 Result Analysis

**Grammar Addition**
```antlr
// Result collection
analyzeStatement : 'ANALYZE' object 'OUTPUT' Absolute_Path ;
compareStatement : 'COMPARE' objectList 'METRIC' Property 'OUTPUT' Absolute_Path ;
reportStatement : 'REPORT' object ('TEMPLATE' Absolute_Path)? ;
```

**Usage Example**
```
# Analyze results
ANALYZE optimize_job OUTPUT /results/optimization_report.txt

# Compare multiple runs
COMPARE job1,job2,job3 METRIC ELAPSED_TIME OUTPUT /results/comparison.csv

# Generate comprehensive report
REPORT optimize_job TEMPLATE /templates/power_report.html
```

### Phase 3: Advanced Features (Mid-term)

#### 3.1 Database Backend

**Replace XML with SQLite**
```java
// Object storage interface
public interface ObjectStore {
    void create(String name, String type);
    void delete(String name);
    void addProperty(String name, String property, String value);
    void setProperty(String name, String property, String value);
    String getProperty(String name, String property);
    List<String> listObjects(String type);
}

// SQLite implementation
public class SQLiteObjectStore implements ObjectStore {
    private Connection conn;

    public SQLiteObjectStore(String dbPath) throws SQLException {
        conn = DriverManager.getConnection("jdbc:sqlite:" + dbPath);
        initSchema();
    }

    private void initSchema() throws SQLException {
        conn.createStatement().execute(
            "CREATE TABLE IF NOT EXISTS objects (" +
            "  name TEXT PRIMARY KEY," +
            "  type TEXT NOT NULL" +
            ")");
        conn.createStatement().execute(
            "CREATE TABLE IF NOT EXISTS properties (" +
            "  object_name TEXT," +
            "  property_name TEXT," +
            "  property_value TEXT," +
            "  PRIMARY KEY (object_name, property_name)," +
            "  FOREIGN KEY (object_name) REFERENCES objects(name)" +
            ")");
    }
}
```

#### 3.2 Scheduler Integration

**Generic Scheduler Interface**
```java
public interface JobScheduler {
    String submit(JobSpecification job);
    JobStatus getStatus(String jobId);
    void cancel(String jobId);
    List<String> listJobs();
}

// Implementations for different schedulers
public class SlurmScheduler implements JobScheduler { ... }
public class PBSScheduler implements JobScheduler { ... }
public class LSFScheduler implements JobScheduler { ... }
```

#### 3.3 Plugin System

**Custom Model Plugins**
```java
public interface PowerModel {
    String getName();
    double predict(JobProfile profile, double powerCap);
    void train(List<JobProfile> trainingData);
}

// DSL support
LOAD PLUGIN /path/to/custom_model.jar
CREATE MODEL my_model PLUGIN CustomModelClass
```

### Phase 4: Modern Enhancements (Long-term)

#### 4.1 Web Interface
- REST API for DSL operations
- Web-based job submission
- Real-time monitoring dashboard
- Interactive result visualization

#### 4.2 Machine Learning Integration
- Auto-tuning based on historical data
- Predictive modeling improvements
- Anomaly detection
- Workload characterization

#### 4.3 Cloud Support
- Container integration (Docker/Singularity)
- Kubernetes orchestration
- Multi-cloud deployment
- Hybrid HPC/Cloud workflows

## Implementation Priorities

### Must Have (Critical)
1. Fix environment variable validation
2. Add transaction support
3. Implement proper error handling
4. Fix README typos
5. Add DSL language reference

### Should Have (Important)
1. Add variables and expressions
2. Add conditionals
3. Improve loop functionality
4. Add batch job arrays
5. Add job dependencies
6. Implement logging framework

### Nice to Have (Beneficial)
1. Database backend
2. Scheduler abstraction
3. Plugin system
4. Result analysis commands
5. Web interface
6. ML integration

## Testing Strategy

### Unit Tests
```java
@Test
public void testCreateStatement() {
    // Test object creation
    String dsl = "CREATE MACHINE test_machine\n";
    parseDSL(dsl);
    assertTrue(objectExists("test_machine"));
    assertEquals("MACHINE", getObjectType("test_machine"));
}

@Test
public void testTransactionRollback() {
    createObject("test_obj");
    try {
        // Simulate failure during modification
        modifyObjectWithError("test_obj");
    } catch (Exception e) {
        // Verify object is unchanged
        assertEquals(originalState, getObject("test_obj"));
    }
}
```

### Integration Tests
```bash
#!/bin/bash
# Test complete workflow
java -jar pompp_dsl.jar test_calibration.pd
java -jar pompp_dsl.jar test_profiling.pd
java -jar pompp_dsl.jar test_optimization.pd

# Verify results
if [ -f results/optimization.out ]; then
    echo "PASS: Workflow completed"
else
    echo "FAIL: Missing output"
    exit 1
fi
```

### Performance Tests
```java
@Test
public void testScalability() {
    // Create 1000 objects
    long start = System.currentTimeMillis();
    for (int i = 0; i < 1000; i++) {
        createObject("obj_" + i);
    }
    long duration = System.currentTimeMillis() - start;

    // Should complete in reasonable time
    assertTrue(duration < 10000); // 10 seconds
}
```

## Migration Path

### For Existing Users

**Step 1: Backup Current Setup**
```bash
cp -r $POMPP_TOOLS_HOME/etc $POMPP_TOOLS_HOME/etc.backup
```

**Step 2: Update DSL Scripts**
```bash
# Use migration tool
pompp_dsl_migrate --input old_script.pd --output new_script.pd

# Review changes
diff old_script.pd new_script.pd
```

**Step 3: Test New Version**
```bash
# Run in test mode
pompp_dsl --test new_script.pd

# If successful, run for real
pompp_dsl new_script.pd
```

## Conclusion

The PomPP DSL has a solid foundation but needs significant enhancements to serve as an effective HPC power tuning framework. The proposed improvements follow a phased approach:

1. **Phase 1 (Immediate)**: Fix critical bugs and add essential language features
2. **Phase 2 (Short-term)**: Add HPC-specific functionality
3. **Phase 3 (Mid-term)**: Improve scalability and extensibility
4. **Phase 4 (Long-term)**: Modernize with web UI and ML capabilities

Priority should be given to Phase 1 fixes to ensure robustness and usability, followed by Phase 2 HPC features to meet the core use case requirements.

## Next Steps

1. Review and approve this improvement plan
2. Prioritize specific features based on user needs
3. Set up development environment and testing infrastructure
4. Begin implementation starting with Phase 1 critical fixes
5. Establish documentation standards and begin comprehensive docs
6. Create user forum/mailing list for feedback

## References

- Current grammar: `src/dsl/pompp_dsl.g4`
- Implementation: `src/dsl/src/statementsListener.java`
- Documentation: `doc/README_en`
- Test examples: `test/dsl/*.pd`
