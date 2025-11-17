# Critical Issues Remediation Plan

**Date:** November 17, 2024
**Priority:** IMMEDIATE
**Issues:** 8 Critical, 15 Major, 12 Moderate, 6 Minor

---

## Summary

The third-round audit identified **41 issues** that need to be addressed before production deployment. This document provides a detailed remediation plan for the **8 CRITICAL** issues that pose immediate security and stability risks.

---

## Critical Issues Remediation

### CRITICAL-1: Command Injection via scriptsPath ⚠️🔴

**Severity:** CRITICAL - Remote Code Execution Risk
**File:** `src/dsl/src/bridge/PythonBridge.java`
**Lines:** 172-420 (multiple locations)

**Problem:**
```java
String script = String.format(
    "sys.path.insert(0, '%s')\n",  // Directly interpolated
    scriptsPath  // User-controllable
);
```

**Attack Scenario:**
```python
# If scriptsPath = "'); import os; os.system('rm -rf /'); #"
# Resulting code:
sys.path.insert(0, ''); import os; os.system('rm -rf /'); #')
```

**Fix Required:**
1. Validate scriptsPath in constructor
2. Use canonical paths
3. Restrict to allowed directories
4. Never interpolate into Python code strings

**Implementation:**
```java
public PythonBridge(String scriptsPath) {
    if (scriptsPath == null || scriptsPath.trim().isEmpty()) {
        throw new IllegalArgumentException("Scripts path cannot be null or empty");
    }

    try {
        File scriptsDir = new File(scriptsPath);
        if (!scriptsDir.exists()) {
            throw new SecurityException("Scripts directory does not exist: " + scriptsPath);
        }
        if (!scriptsDir.isDirectory()) {
            throw new SecurityException("Scripts path is not a directory: " + scriptsPath);
        }

        // Get canonical path to resolve symlinks
        String canonicalPath = scriptsDir.getCanonicalPath();

        // Whitelist allowed directories
        boolean allowed = false;
        String[] allowedPrefixes = {
            "/opt/pompp/",
            "/usr/local/pompp/",
            System.getProperty("user.home") + "/.pompp/"
        };

        for (String prefix : allowedPrefixes) {
            if (canonicalPath.startsWith(prefix)) {
                allowed = true;
                break;
            }
        }

        if (!allowed) {
            throw new SecurityException(
                "Scripts path must be in allowed directory. Path: " + canonicalPath);
        }

        this.scriptsPath = canonicalPath;
        logger.info("Initialized PythonBridge with scripts path: " + canonicalPath);

    } catch (IOException e) {
        throw new SecurityException("Failed to validate scripts path: " + scriptsPath, e);
    }
}
```

**Alternative Fix (if we must pass path to Python):**
Use JSON to pass scriptsPath instead of string interpolation:
```java
// Instead of string formatting, pass via params
Map<String, Object> params = new HashMap<>();
params.put("scripts_path", scriptsPath);
params.put(/* other params */);

// Python side uses json.loads(os.environ['POMPP_PARAMS'])
// and safely accesses params['scripts_path']
```

**Testing:**
```java
@Test(expected = SecurityException.class)
public void testCommandInjectionPrevention() {
    new PythonBridge("'); import os; os.system('ls'); #");
}

@Test(expected = SecurityException.class)
public void testPathTraversalPrevention() {
    new PythonBridge("../../../../etc/passwd");
}
```

---

### CRITICAL-2: Path Traversal via /tmp ⚠️🔴

**Severity:** CRITICAL - Information Disclosure, Pickle Attacks
**File:** `src/dsl/src/bridge/PythonBridge.java`
**Lines:** 199, 237

**Problem:**
```java
params.put("model_path", "/tmp/" + modelName + ".pkl");
```

**Attack Scenarios:**
1. **Symlink Attack:** Attacker creates `/tmp/model.pkl` symlink to `/etc/shadow`
2. **Race Condition:** TOCTOU between file creation and use
3. **Pickle Deserialization:** Malicious pickle file could execute arbitrary code

**Fix Required:**
1. Use `Files.createTempDirectory()` with secure permissions
2. Generate unpredictable file names
3. Set restrictive file permissions (600)
4. Delete files after use

**Implementation:**
```java
import java.nio.file.*;
import java.nio.file.attribute.*;

public class PythonBridge {
    private final Path secureModelDir;

    public PythonBridge(String scriptsPath) throws IOException {
        // ... scriptsPath validation ...

        // Create secure temporary directory
        this.secureModelDir = Files.createTempDirectory("pompp_models_");

        // Set permissions to owner-only (rwx------)
        Set<PosixFilePermission> perms = PosixFilePermissions.fromString("rwx------");
        Files.setPosixFilePermissions(secureModelDir, perms);

        // Register shutdown hook to clean up
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                deleteDirectory(secureModelDir);
            } catch (IOException e) {
                logger.log(Level.WARNING, "Failed to clean up temp directory", e);
            }
        }));

        logger.info("Created secure model directory: " + secureModelDir);
    }

    /**
     * Get secure path for model file.
     * Returns unpredictable path with restricted permissions.
     */
    private Path getSecureModelPath(String modelName) throws IOException {
        // Sanitize model name
        String safeName = modelName.replaceAll("[^a-zA-Z0-9_-]", "_");
        if (safeName.length() > 200) {
            safeName = safeName.substring(0, 200);
        }

        // Add random component for unpredictability
        String fileName = safeName + "_" + UUID.randomUUID().toString() + ".pkl";
        Path modelPath = secureModelDir.resolve(fileName);

        // Create file with restricted permissions
        Files.createFile(modelPath);
        Set<PosixFilePermission> filePerms = PosixFilePermissions.fromString("rw-------");
        Files.setPosixFilePermissions(modelPath, filePerms);

        return modelPath;
    }

    /**
     * Recursively delete directory.
     */
    private void deleteDirectory(Path dir) throws IOException {
        if (Files.exists(dir)) {
            Files.walk(dir)
                .sorted(Comparator.reverseOrder())
                .forEach(path -> {
                    try {
                        Files.delete(path);
                    } catch (IOException e) {
                        logger.log(Level.WARNING, "Failed to delete: " + path, e);
                    }
                });
        }
    }

    // Update trainModel method:
    public String trainModel(String modelName, String modelType,
                           double[][] features, double[] target,
                           Map<String, Object> options) throws IOException {
        // ... validation ...

        Path modelPath = getSecureModelPath(modelName);
        params.put("model_path", modelPath.toString());

        try {
            String result = executePython(script, params);
            return result;
        } finally {
            // Clean up model file after use (if needed)
            // Files.deleteIfExists(modelPath);
        }
    }
}
```

**Testing:**
```java
@Test
public void testSecureModelPaths() throws IOException {
    PythonBridge bridge = new PythonBridge("/opt/pompp/scripts");
    Path path1 = bridge.getSecureModelPath("model1");
    Path path2 = bridge.getSecureModelPath("model1");

    // Paths should be different (unpredictable)
    assertNotEquals(path1, path2);

    // Should not be in /tmp root
    assertFalse(path1.startsWith("/tmp/model"));

    // Permissions should be restrictive
    Set<PosixFilePermission> perms = Files.getPosixFilePermissions(path1);
    assertEquals(PosixFilePermissions.fromString("rw-------"), perms);
}
```

---

### CRITICAL-3: Division by Zero ⚠️🔴

**Severity:** CRITICAL - Application Crash
**File:** `src/dsl/src/interpreter/Interpreter.java`
**Lines:** 793-796, 808-824

**Problem:**
```java
case "MEAN":
    double sum = 0;
    for (Object obj : list) {
        sum += ((Number) obj).doubleValue();
    }
    result = sum / list.size();  // Division by zero if empty!
```

**Fix Required:**
Add empty list validation for all aggregate functions.

**Implementation:**
```java
private Object evaluateAggregate(String function, List<?> list) {
    // CRITICAL: Check for empty list FIRST
    if (list == null) {
        throw new IllegalArgumentException("Aggregate function " + function +
                                         " requires non-null list");
    }
    if (list.isEmpty()) {
        throw new IllegalArgumentException("Aggregate function " + function +
                                         " requires non-empty list");
    }

    Object result = null;

    switch (function.toUpperCase()) {
        case "MEAN":
        case "AVG":
        case "AVERAGE":
            double sum = 0;
            for (Object obj : list) {
                if (!(obj instanceof Number)) {
                    throw new IllegalArgumentException(
                        "Aggregate function " + function +
                        " requires numeric values, got: " + obj.getClass().getSimpleName());
                }
                sum += ((Number) obj).doubleValue();
            }
            result = sum / list.size();  // Now safe
            break;

        case "MIN":
            result = Double.MAX_VALUE;
            for (Object obj : list) {
                if (!(obj instanceof Number)) {
                    throw new IllegalArgumentException(
                        "MIN requires numeric values, got: " + obj.getClass().getSimpleName());
                }
                double val = ((Number) obj).doubleValue();
                if (val < (Double) result) {
                    result = val;
                }
            }
            break;

        case "MAX":
            result = Double.MIN_VALUE;
            for (Object obj : list) {
                if (!(obj instanceof Number)) {
                    throw new IllegalArgumentException(
                        "MAX requires numeric values, got: " + obj.getClass().getSimpleName());
                }
                double val = ((Number) obj).doubleValue();
                if (val > (Double) result) {
                    result = val;
                }
            }
            break;

        case "SUM":
            sum = 0;
            for (Object obj : list) {
                if (!(obj instanceof Number)) {
                    throw new IllegalArgumentException(
                        "SUM requires numeric values, got: " + obj.getClass().getSimpleName());
                }
                sum += ((Number) obj).doubleValue();
            }
            result = sum;
            break;

        case "COUNT":
            result = list.size();
            break;

        default:
            throw new IllegalArgumentException("Unknown aggregate function: " + function);
    }

    return result;
}
```

**Testing:**
```java
@Test(expected = IllegalArgumentException.class)
public void testAggregateEmptyList() {
    evaluator.evaluate("MEAN([])");
}

@Test(expected = IllegalArgumentException.class)
public void testAggregateNonNumeric() {
    evaluator.evaluate("MEAN(['a', 'b'])");
}

@Test
public void testAggregateValid() {
    assertEquals(2.0, evaluator.evaluate("MEAN([1, 2, 3])"));
    assertEquals(1.0, evaluator.evaluate("MIN([3, 1, 2])"));
    assertEquals(3.0, evaluator.evaluate("MAX([3, 1, 2])"));
}
```

---

### CRITICAL-4: Race Condition in DslConfig ⚠️🔴

**Severity:** CRITICAL - Configuration Corruption, NullPointerException
**File:** `src/dsl/src/config/DslConfig.java`
**Lines:** 107-125, 202-330

**Problem:**
```java
public synchronized void reload() {
    properties.clear();  // Readers can see empty properties!
    configSources.clear();
    loadDefaults();
    // ...
}

public String getString(String key) {  // NOT synchronized!
    return properties.getProperty(key);  // Race condition!
}
```

**Fix Required:**
Use ReadWriteLock for safe concurrent access.

**Implementation:**
```java
import java.util.concurrent.locks.*;

public class DslConfig {
    private final Properties properties;
    private final Map<String, String> configSources;
    private final ReadWriteLock lock;  // Add ReadWriteLock

    private DslConfig() {
        this.properties = new Properties();
        this.configSources = new HashMap<>();
        this.lock = new ReentrantReadWriteLock();  // Initialize lock

        // Initial load
        loadAllConfiguration();
    }

    public void reload() {
        lock.writeLock().lock();  // Write lock for reload
        try {
            properties.clear();
            configSources.clear();
            loadAllConfiguration();
            logger.info("Configuration reloaded");
        } finally {
            lock.writeLock().unlock();
        }
    }

    private void loadAllConfiguration() {
        // Called under write lock
        loadDefaults();
        loadFromClasspath();
        loadFromSystemConfig();
        loadFromUserConfig();
        loadFromSystemProperties();
        loadFromEnvironment();
    }

    public String getString(String key) {
        lock.readLock().lock();  // Read lock for getter
        try {
            return properties.getProperty(key);
        } finally {
            lock.readLock().unlock();
        }
    }

    public String getString(String key, String defaultValue) {
        lock.readLock().lock();
        try {
            return properties.getProperty(key, defaultValue);
        } finally {
            lock.readLock().unlock();
        }
    }

    public int getInt(String key) {
        lock.readLock().lock();
        try {
            String value = properties.getProperty(key);
            if (value == null) {
                throw new IllegalArgumentException("Configuration key not found: " + key);
            }
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid integer value for " + key, e);
        } finally {
            lock.readLock().unlock();
        }
    }

    public int getInt(String key, int defaultValue) {
        lock.readLock().lock();
        try {
            String value = properties.getProperty(key);
            if (value == null) {
                return defaultValue;
            }
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException e) {
                logger.warning("Invalid integer value for " + key + ": " + value +
                             ", using default: " + defaultValue);
                return defaultValue;
            }
        } finally {
            lock.readLock().unlock();
        }
    }

    public boolean getBoolean(String key) {
        lock.readLock().lock();
        try {
            String value = properties.getProperty(key);
            if (value == null) {
                throw new IllegalArgumentException("Configuration key not found: " + key);
            }
            return Boolean.parseBoolean(value);
        } finally {
            lock.readLock().unlock();
        }
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        lock.readLock().lock();
        try {
            String value = properties.getProperty(key);
            return value == null ? defaultValue : Boolean.parseBoolean(value);
        } finally {
            lock.readLock().unlock();
        }
    }

    public void set(String key, String value) {
        lock.writeLock().lock();  // Write lock for setter
        try {
            properties.setProperty(key, value);
            configSources.put(key, "programmatic");
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean has(String key) {
        lock.readLock().lock();
        try {
            return properties.containsKey(key);
        } finally {
            lock.readLock().unlock();
        }
    }

    public Set<String> getKeys() {
        lock.readLock().lock();
        try {
            return new HashSet<>(properties.stringPropertyNames());
        } finally {
            lock.readLock().unlock();
        }
    }

    public String getSource(String key) {
        lock.readLock().lock();
        try {
            return configSources.getOrDefault(key, "unknown");
        } finally {
            lock.readLock().unlock();
        }
    }

    public Properties getAll() {
        lock.readLock().lock();
        try {
            Properties copy = new Properties();
            copy.putAll(properties);
            return copy;
        } finally {
            lock.readLock().unlock();
        }
    }
}
```

**Testing:**
```java
@Test
public void testConcurrentReloadAndRead() throws InterruptedException {
    DslConfig config = DslConfig.getInstance();

    // Thread that constantly reloads
    Thread reloader = new Thread(() -> {
        for (int i = 0; i < 100; i++) {
            config.reload();
            try { Thread.sleep(10); } catch (InterruptedException e) {}
        }
    });

    // Thread that constantly reads
    AtomicInteger successCount = new AtomicInteger(0);
    Thread reader = new Thread(() -> {
        for (int i = 0; i < 1000; i++) {
            try {
                String value = config.getString(DslConfig.PYTHON_TIMEOUT_SECONDS);
                if (value != null) {
                    successCount.incrementAndGet();
                }
            } catch (Exception e) {
                // Should NEVER throw exception
                fail("Reader thread got exception: " + e.getMessage());
            }
        }
    });

    reloader.start();
    reader.start();
    reloader.join();
    reader.join();

    // All reads should succeed
    assertEquals(1000, successCount.get());
}
```

---

### CRITICAL-5: Thread Leak in PythonBridge ⚠️🔴

**Severity:** CRITICAL - Resource Exhaustion
**File:** `src/dsl/src/bridge/PythonBridge.java`
**Lines:** 81-128

**Problem:**
Threads created but not properly managed:
```java
Thread stdoutReader = new Thread(() -> { /* ... */ });
stdoutReader.start();
stdoutReader.join(5000);  // May timeout, thread continues running!
```

**Fix Required:**
Use ExecutorService with proper shutdown and daemon threads.

**Implementation:**
```java
import java.util.concurrent.*;

public class PythonBridge {
    private final ExecutorService readerExecutor;

    public PythonBridge(String scriptsPath) {
        // ... validation ...

        // Create thread pool for readers with daemon threads
        this.readerExecutor = Executors.newFixedThreadPool(4, new ThreadFactory() {
            private final AtomicInteger counter = new AtomicInteger(0);

            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "python-reader-" + counter.incrementAndGet());
                t.setDaemon(true);  // Daemon thread won't prevent JVM shutdown
                return t;
            }
        });

        // Shutdown hook to clean up executor
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            shutdownExecutor();
        }));
    }

    private void shutdownExecutor() {
        if (readerExecutor != null && !readerExecutor.isShutdown()) {
            logger.info("Shutting down Python reader executor");
            readerExecutor.shutdownNow();
            try {
                if (!readerExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    logger.warning("Reader executor did not terminate in time");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.warning("Interrupted while shutting down executor");
            }
        }
    }

    private synchronized String executePython(String script, Map<String, Object> params)
            throws IOException {
        // ... validation ...

        Process process = null;
        Future<?> stdoutFuture = null;
        Future<?> stderrFuture = null;

        try {
            ProcessBuilder pb = new ProcessBuilder(command);
            // ... setup ...

            process = pb.start();
            final Process finalProcess = process;

            // Stdout reader
            final StringBuilder output = new StringBuilder();
            stdoutFuture = readerExecutor.submit(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(finalProcess.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null && !Thread.currentThread().isInterrupted()) {
                        synchronized (output) {
                            if (output.length() + line.length() > MAX_OUTPUT_SIZE) {
                                logger.warning("Process output exceeded maximum size, stopping");
                                finalProcess.destroyForcibly();
                                break;
                            }
                            output.append(line).append("\n");
                        }
                    }
                } catch (IOException e) {
                    if (!Thread.currentThread().isInterrupted()) {
                        logger.log(Level.SEVERE, "Error reading stdout", e);
                    }
                }
            });

            // Stderr reader
            final StringBuilder errorOutput = new StringBuilder();
            stderrFuture = readerExecutor.submit(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(finalProcess.getErrorStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null && !Thread.currentThread().isInterrupted()) {
                        synchronized (errorOutput) {
                            if (errorOutput.length() + line.length() > MAX_OUTPUT_SIZE) {
                                break;
                            }
                            errorOutput.append(line).append("\n");
                        }
                    }
                } catch (IOException e) {
                    if (!Thread.currentThread().isInterrupted()) {
                        logger.log(Level.WARNING, "Error reading stderr", e);
                    }
                }
            });

            // Wait for process with timeout
            boolean finished = process.waitFor(PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            if (!finished) {
                logger.severe("Python process timed out after " + PROCESS_TIMEOUT_SECONDS + " seconds");

                // Cancel futures BEFORE destroying process
                if (stdoutFuture != null) stdoutFuture.cancel(true);
                if (stderrFuture != null) stderrFuture.cancel(true);

                process.destroyForcibly();
                process.waitFor(5, TimeUnit.SECONDS);

                throw new RuntimeException("Python execution timed out after " +
                                         PROCESS_TIMEOUT_SECONDS + " seconds");
            }

            // Wait for readers to finish (with timeout)
            try {
                if (stdoutFuture != null) {
                    stdoutFuture.get(5, TimeUnit.SECONDS);
                }
                if (stderrFuture != null) {
                    stderrFuture.get(5, TimeUnit.SECONDS);
                }
            } catch (TimeoutException e) {
                logger.warning("Reader threads did not complete in time");
                if (stdoutFuture != null) stdoutFuture.cancel(true);
                if (stderrFuture != null) stderrFuture.cancel(true);
            } catch (ExecutionException e) {
                logger.log(Level.WARNING, "Reader thread threw exception", e.getCause());
            }

            // Check exit code
            int exitCode = process.exitValue();
            if (exitCode != 0) {
                String error = errorOutput.toString();
                logger.severe("Python script failed with exit code " + exitCode + ": " + error);
                throw new RuntimeException("Python script failed: " + error);
            }

            return output.toString().trim();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.log(Level.SEVERE, "Python execution interrupted", e);
            throw new RuntimeException("Python execution interrupted", e);

        } finally {
            // Clean up process
            if (process != null && process.isAlive()) {
                try {
                    // Cancel futures
                    if (stdoutFuture != null) stdoutFuture.cancel(true);
                    if (stderrFuture != null) stderrFuture.cancel(true);

                    // Destroy process
                    process.destroyForcibly();
                    process.waitFor(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    logger.warning("Interrupted during cleanup");
                }
            }
        }
    }
}
```

**Testing:**
```java
@Test
public void testNoThreadLeak() throws Exception {
    int initialThreadCount = Thread.activeCount();

    PythonBridge bridge = new PythonBridge("/opt/pompp/scripts");

    // Execute many Python calls
    for (int i = 0; i < 100; i++) {
        try {
            bridge.executePython("print('test')", new HashMap<>());
        } catch (Exception e) {
            // Ignore failures
        }
    }

    // Wait for threads to finish
    Thread.sleep(2000);

    int finalThreadCount = Thread.activeCount();

    // Thread count should not increase significantly
    assertTrue("Thread leak detected", finalThreadCount <= initialThreadCount + 5);
}
```

---

### CRITICAL-6: Stack Overflow in JSON Parser ⚠️🔴

**Severity:** CRITICAL - Denial of Service
**File:** `src/dsl/src/bridge/FastJson.java`
**Lines:** 255-277

**Problem:**
```java
private static Object parseValue(String json, int[] pos) {
    // ...
    if (c == '{') {
        return parseObject(json, pos);  // Recursive, no depth limit!
    } else if (c == '[') {
        return parseArray(json, pos);   // Recursive, no depth limit!
    }
}
```

**Attack:** Send deeply nested JSON like `[[[[[[...]]]]]]` to cause stack overflow.

**Fix Required:**
Add depth limit to recursive parsing.

**Implementation:**
```java
public class FastJson {
    private static final int MAX_DEPTH = 100;  // Maximum nesting depth

    public static Object fromJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        String trimmed = json.trim();
        return parseValue(trimmed, new int[]{0}, 0);  // Pass depth=0
    }

    private static Object parseValue(String json, int[] pos, int depth) {
        // Check depth limit
        if (depth > MAX_DEPTH) {
            throw new RuntimeException(
                "JSON nesting too deep (max " + MAX_DEPTH + " levels). " +
                "Possible DoS attack or corrupted data.");
        }

        skipWhitespace(json, pos);

        if (pos[0] >= json.length()) {
            return null;
        }

        char c = json.charAt(pos[0]);

        if (c == '{') {
            return parseObject(json, pos, depth + 1);  // Increment depth
        } else if (c == '[') {
            return parseArray(json, pos, depth + 1);   // Increment depth
        } else if (c == '"') {
            return parseString(json, pos);
        } else if (c == 't' || c == 'f') {
            return parseBoolean(json, pos);
        } else if (c == 'n') {
            return parseNull(json, pos);
        } else {
            return parseNumber(json, pos);
        }
    }

    private static Map<String, Object> parseObject(String json, int[] pos, int depth) {
        Map<String, Object> map = new LinkedHashMap<>();
        pos[0]++; // Skip '{'

        skipWhitespace(json, pos);

        if (pos[0] < json.length() && json.charAt(pos[0]) == '}') {
            pos[0]++;
            return map;
        }

        while (pos[0] < json.length()) {
            skipWhitespace(json, pos);

            // Parse key
            String key = parseString(json, pos);

            skipWhitespace(json, pos);
            pos[0]++; // Skip ':'

            // Parse value (passing depth)
            Object value = parseValue(json, pos, depth);  // Pass depth
            map.put(key, value);

            skipWhitespace(json, pos);

            if (pos[0] < json.length() && json.charAt(pos[0]) == ',') {
                pos[0]++;
            } else {
                break;
            }
        }

        skipWhitespace(json, pos);
        if (pos[0] < json.length()) {
            pos[0]++; // Skip '}'
        }

        return map;
    }

    private static List<Object> parseArray(String json, int[] pos, int depth) {
        List<Object> list = new ArrayList<>();
        pos[0]++; // Skip '['

        skipWhitespace(json, pos);

        if (pos[0] < json.length() && json.charAt(pos[0]) == ']') {
            pos[0]++;
            return list;
        }

        while (pos[0] < json.length()) {
            // Parse value (passing depth)
            Object value = parseValue(json, pos, depth);  // Pass depth
            list.add(value);

            skipWhitespace(json, pos);

            if (pos[0] < json.length() && json.charAt(pos[0]) == ',') {
                pos[0]++;
            } else {
                break;
            }
        }

        skipWhitespace(json, pos);
        if (pos[0] < json.length()) {
            pos[0]++; // Skip ']'
        }

        return list;
    }
}
```

**Testing:**
```java
@Test(expected = RuntimeException.class)
public void testMaxDepthEnforcement() {
    // Create deeply nested JSON (101 levels)
    StringBuilder deeply = new StringBuilder();
    for (int i = 0; i < 101; i++) {
        deeply.append("[");
    }
    deeply.append("\"value\"");
    for (int i = 0; i < 101; i++) {
        deeply.append("]");
    }

    // Should throw exception
    FastJson.fromJson(deeply.toString());
}

@Test
public void testMaxDepthValid() {
    // Create JSON at exactly max depth (should work)
    StringBuilder deeply = new StringBuilder();
    for (int i = 0; i < 100; i++) {
        deeply.append("[");
    }
    deeply.append("\"value\"");
    for (int i = 0; i < 100; i++) {
        deeply.append("]");
    }

    // Should succeed
    Object result = FastJson.fromJson(deeply.toString());
    assertNotNull(result);
}
```

---

### CRITICAL-7: ThreadLocal Memory Leak ⚠️🔴

**Severity:** CRITICAL - Memory Leak in Thread Pools
**File:** `src/dsl/src/logging/StructuredLogger.java`
**Lines:** 17-21

**Problem:**
```java
private final ThreadLocal<Map<String, Object>> context;

private StructuredLogger(Logger logger) {
    this.context = ThreadLocal.withInitial(HashMap::new);  // Never removed!
}
```

In application servers with thread pools, ThreadLocal values are retained for thread's lifetime, causing memory leak.

**Fix Required:**
1. Add cleanup method
2. Implement try-with-resources pattern
3. Document cleanup requirements

**Implementation:**
```java
public class StructuredLogger {
    private final Logger logger;
    private final ThreadLocal<Map<String, Object>> context;

    private StructuredLogger(Logger logger) {
        this.logger = logger;
        this.context = ThreadLocal.withInitial(HashMap::new);
    }

    /**
     * Clear and remove ThreadLocal context for current thread.
     *
     * IMPORTANT: Must be called when done with logger in thread-pooled environments
     * (application servers, executors, etc.) to prevent memory leaks.
     *
     * Recommended usage with try-finally:
     * <pre>
     * StructuredLogger logger = StructuredLogger.getLogger(MyClass.class);
     * try {
     *     logger.addContext("requestId", requestId);
     *     // ... logging operations ...
     * } finally {
     *     logger.cleanup();  // Clean up ThreadLocal
     * }
     * </pre>
     */
    public void cleanup() {
        context.get().clear();
        context.remove();  // Critical: remove ThreadLocal value
    }

    /**
     * Clear context without removing ThreadLocal (for reuse in same thread).
     */
    public void clearContext() {
        context.get().clear();
    }

    /**
     * Create a scoped logging context that auto-cleans up.
     * Recommended for use in thread-pooled environments.
     *
     * Usage with try-with-resources:
     * <pre>
     * try (LogContext ctx = logger.withContext()) {
     *     ctx.add("requestId", "REQ-123");
     *     ctx.add("user", "alice");
     *     logger.info("Processing request");
     * }  // Auto-cleanup
     * </pre>
     */
    public LogContext withContext() {
        return new LogContext(this);
    }

    /**
     * Auto-closeable context for safe ThreadLocal management.
     */
    public static class LogContext implements AutoCloseable {
        private final StructuredLogger logger;

        private LogContext(StructuredLogger logger) {
            this.logger = logger;
        }

        public LogContext add(String key, Object value) {
            logger.addContext(key, value);
            return this;
        }

        @Override
        public void close() {
            logger.cleanup();  // Clean up ThreadLocal
        }
    }

    // ... existing methods ...
}
```

**Best Practices Documentation:**
```java
/**
 * THREAD POOL SAFETY GUIDELINES:
 *
 * 1. Servlet/Web Applications:
 * <pre>
 * @WebServlet
 * public class MyServlet extends HttpServlet {
 *     private static final StructuredLogger logger = StructuredLogger.getLogger(MyServlet.class);
 *
 *     protected void doGet(HttpServletRequest req, HttpServletResponse resp) {
 *         try (LogContext ctx = logger.withContext()) {
 *             ctx.add("requestId", req.getHeader("X-Request-ID"));
 *             logger.info("Handling request");
 *             // ... process request ...
 *         }  // Auto-cleanup
 *     }
 * }
 * </pre>
 *
 * 2. ExecutorService:
 * <pre>
 * ExecutorService executor = Executors.newFixedThreadPool(10);
 * executor.submit(() -> {
 *     StructuredLogger logger = StructuredLogger.getLogger(MyTask.class);
 *     try {
 *         logger.addContext("taskId", taskId);
 *         // ... perform task ...
 *     } finally {
 *         logger.cleanup();  // Critical!
 *     }
 * });
 * </pre>
 *
 * 3. Spring/CDI Framework:
 * Consider using request-scoped beans instead of ThreadLocal.
 */
```

**Testing:**
```java
@Test
public void testThreadLocalCleanup() throws InterruptedException {
    ExecutorService executor = Executors.newFixedThreadPool(1);

    // First task adds context
    executor.submit(() -> {
        StructuredLogger logger = StructuredLogger.getLogger(TestClass.class);
        logger.addContext("key1", "value1");
        // Simulate forgetting to call cleanup()
    }).get();

    // Second task checks if context is still there (memory leak!)
    String result = executor.submit(() -> {
        StructuredLogger logger = StructuredLogger.getLogger(TestClass.class);
        Map<String, Object> ctx = logger.context.get();
        return ctx.containsKey("key1") ? "LEAK" : "CLEAN";
    }).get();

    // Without cleanup(), this would be "LEAK"
    // With cleanup(), this should be "CLEAN"

    executor.shutdown();
}

@Test
public void testAutoCloseable() {
    StructuredLogger logger = StructuredLogger.getLogger(TestClass.class);

    try (LogContext ctx = logger.withContext()) {
        ctx.add("key", "value");
        logger.info("Test");
    }

    // After try-with-resources, ThreadLocal should be cleaned
    Map<String, Object> ctx = logger.context.get();
    // Should be empty (new HashMap created by withInitial)
    assertTrue("Context should be empty after cleanup", ctx.isEmpty());
}
```

---

### CRITICAL-8: Cache Version Visibility Issue ⚠️🔴

**Severity:** CRITICAL - Cache Corruption
**File:** `src/dsl/src/interpreter/VariableStoreWithCache.java`
**Line:** 26

**Problem:**
```java
private long cacheVersion;  // NOT volatile!

public void pushScope() {
    lock.writeLock().lock();
    try {
        cacheVersion++;  // Written under lock
    } finally {
        lock.writeLock().unlock();
    }
}

public Variable getVariable(String name) {
    // Cached check happens OUTSIDE lock
    if (cached != null && cached.cacheVersion == cacheVersion) {  // May see stale value!
        return cached.variable;
    }
}
```

Without `volatile`, threads may see stale `cacheVersion` values, leading to cache corruption.

**Fix Required:**
Make `cacheVersion` volatile for cross-thread visibility.

**Implementation:**
```java
public class VariableStoreWithCache {
    private final Deque<Map<String, Variable>> scopes;
    private final ReadWriteLock lock;
    private final Map<String, WeakReference<ScopedVariable>> lookupCache;
    private volatile long cacheVersion;  // NOW VOLATILE!

    // ... rest of implementation unchanged ...

    /**
     * Cached variable with its scope level for quick invalidation.
     */
    private static class ScopedVariable {
        final Variable variable;
        final int scopeLevel;
        final long cacheVersion;  // Captured at cache time

        ScopedVariable(Variable variable, int scopeLevel, long cacheVersion) {
            this.variable = variable;
            this.scopeLevel = scopeLevel;
            this.cacheVersion = cacheVersion;
        }
    }

    public void pushScope() {
        lock.writeLock().lock();
        try {
            scopes.push(new ConcurrentHashMap<>());
            cacheVersion++;  // Now visible to all threads immediately
            lookupCache.clear();
        } finally {
            lock.writeLock().unlock();
        }
    }

    public Variable getVariable(String name) {
        // ... validation ...

        // Optimistic cache check (reads volatile cacheVersion)
        WeakReference<ScopedVariable> cachedRef = lookupCache.get(name);
        if (cachedRef != null) {
            ScopedVariable cached = cachedRef.get();
            if (cached != null && cached.cacheVersion == cacheVersion) {  // Safe now!
                if (cached.scopeLevel < scopes.size()) {
                    return cached.variable;
                }
            }
        }

        // Cache miss - do full lookup under lock
        lock.readLock().lock();
        try {
            // ... full lookup ...
        } finally {
            lock.readLock().unlock();
        }
    }
}
```

**Testing:**
```java
@Test
public void testCacheVersionVisibility() throws InterruptedException {
    VariableStoreWithCache store = new VariableStoreWithCache();
    store.setVariable("test", "value");

    AtomicBoolean passed = new AtomicBoolean(true);

    // Thread 1: Constantly pushes/pops scopes
    Thread modifier = new Thread(() -> {
        for (int i = 0; i < 1000; i++) {
            store.pushScope();
            store.setVariable("test", "value" + i);
            try { Thread.sleep(1); } catch (InterruptedException e) {}
            store.popScope();
        }
    });

    // Thread 2: Constantly reads variable
    Thread reader = new Thread(() -> {
        for (int i = 0; i < 1000; i++) {
            try {
                Variable var = store.getVariable("test");
                if (var == null) {
                    passed.set(false);
                }
            } catch (Exception e) {
                passed.set(false);
            }
        }
    });

    modifier.start();
    reader.start();
    modifier.join();
    reader.join();

    assertTrue("Cache corruption detected", passed.get());
}
```

---

## Implementation Order

1. **CRITICAL-8** (easiest): Add `volatile` keyword (1 line change)
2. **CRITICAL-3** (easy): Add empty list validation (30 lines)
3. **CRITICAL-6** (moderate): Add depth limit to JSON parser (50 lines)
4. **CRITICAL-7** (moderate): Add ThreadLocal cleanup (100 lines)
5. **CRITICAL-4** (moderate): Add ReadWriteLock to DslConfig (200 lines)
6. **CRITICAL-1** (complex): Validate scriptsPath (150 lines)
7. **CRITICAL-2** (complex): Secure temporary files (200 lines)
8. **CRITICAL-5** (complex): Fix thread management (300 lines)

---

## Testing Strategy

1. **Unit Tests:** Add tests for each fix
2. **Integration Tests:** Test fixes together
3. **Security Tests:** Test with malicious inputs
4. **Stress Tests:** Test under high load
5. **Memory Tests:** Verify no leaks

---

## Timeline Estimate

- **Critical Issues (8):** 3-4 days
- **Major Issues (15):** 5-7 days
- **Moderate Issues (12):** 3-4 days
- **Total:** 11-15 days

---

## Deployment Risk Assessment

**Current State:** ❌ NOT production-ready

After fixing:
- **Critical Issues:** ✅ Production-ready (with monitoring)
- **+ Major Issues:** ✅ Fully production-ready
- **+ Moderate Issues:** ✅ Enterprise-ready

---

**Document Version:** 1.0
**Created:** November 17, 2024
**Status:** Remediation Plan Ready
