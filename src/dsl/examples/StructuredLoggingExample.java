/**
 * Examples of Using StructuredLogger in POMPP DSL v2.0
 *
 * This file demonstrates how to use structured logging for better
 * observability and debugging in production environments.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import logging.StructuredLogger;
import interpreter.*;
import bridge.PythonBridge;

import java.util.*;

public class StructuredLoggingExample {

    /**
     * Example 1: Basic Structured Logging
     *
     * Shows how to log with structured fields for better searchability
     * and analysis in log aggregation systems.
     */
    public static void example1_BasicStructuredLogging() {
        StructuredLogger logger = StructuredLogger.getLogger(StructuredLoggingExample.class);

        // Log with structured fields
        logger.info("Job submitted", StructuredLogger.fields(
            "jobName", "simulation_001",
            "scheduler", "SLURM",
            "nodes", 16,
            "walltime", "02:00:00"
        ));

        // Logs: "Job submitted {jobName="simulation_001", scheduler="SLURM", nodes=16, walltime="02:00:00"}"
    }

    /**
     * Example 2: Using Thread-Local Context
     *
     * Demonstrates how to add context that automatically appears in all
     * subsequent log messages within the same thread. Useful for tracking
     * request IDs, session IDs, or user IDs.
     */
    public static void example2_ThreadLocalContext() {
        StructuredLogger logger = StructuredLogger.getLogger(StructuredLoggingExample.class);

        // Add context for this thread
        logger.addContext("requestId", "REQ-12345");
        logger.addContext("user", "alice");

        // All subsequent logs will include this context
        logger.info("Processing started");
        // Logs: "Processing started [requestId=REQ-12345, user=alice]"

        logger.info("Validation passed", StructuredLogger.fields("duration", "23ms"));
        // Logs: "Validation passed [requestId=REQ-12345, user=alice] {duration="23ms"}"

        logger.info("Processing completed");
        // Logs: "Processing completed [requestId=REQ-12345, user=alice]"

        // Clean up context when done
        logger.clearContext();
    }

    /**
     * Example 3: Job Submission with Structured Logging
     *
     * Shows how to enhance job submission logging for better tracking
     * and debugging of job lifecycle events.
     */
    public static void example3_JobSubmissionLogging(Interpreter interpreter) {
        StructuredLogger logger = StructuredLogger.getLogger("JobSubmission");

        String jobName = "test_job";

        // Add job context
        logger.addContext("jobName", jobName);

        try {
            // Log job creation
            logger.info("Creating job", StructuredLogger.fields(
                "type", "JOB",
                "timestamp", System.currentTimeMillis()
            ));
            interpreter.executeCreate("JOB", jobName);

            // Log property configuration
            logger.info("Configuring job properties", StructuredLogger.fields(
                "numNodes", 4,
                "walltime", "01:00:00",
                "execPath", "/path/to/executable"
            ));
            interpreter.executeSet(jobName, "NUM_NODES", 4);
            interpreter.executeSet(jobName, "WALLTIME", "01:00:00");
            interpreter.executeSet(jobName, "EXEC_PATH", "/path/to/executable");

            // Log job submission
            logger.info("Submitting job to scheduler", StructuredLogger.fields(
                "scheduler", "SLURM"
            ));
            interpreter.executeSubmit(jobName);

            logger.info("Job submitted successfully");

        } catch (Exception e) {
            // Log errors with full context
            logger.severe("Job submission failed", e, StructuredLogger.fields(
                "errorType", e.getClass().getSimpleName(),
                "phase", "submission"
            ));
        } finally {
            logger.clearContext();
        }
    }

    /**
     * Example 4: Python Bridge Operations Logging
     *
     * Demonstrates logging for Python integration operations with
     * performance metrics and debugging information.
     */
    public static void example4_PythonBridgeLogging(PythonBridge bridge) {
        StructuredLogger logger = StructuredLogger.getLogger("PythonBridge");

        String modelName = "performance_predictor";
        String modelType = "LINEAR";

        // Add operation context
        logger.addContext("operation", "model_training");
        logger.addContext("modelName", modelName);

        try {
            long startTime = System.currentTimeMillis();

            logger.info("Starting model training", StructuredLogger.fields(
                "modelType", modelType,
                "features", 100,
                "samples", 1000
            ));

            // Train model
            double[][] features = new double[1000][100];
            double[] target = new double[1000];
            Map<String, Object> options = new HashMap<>();
            options.put("max_iter", 1000);

            String result = bridge.trainModel(modelName, modelType, features, target, options);

            long duration = System.currentTimeMillis() - startTime;

            logger.info("Model training completed", StructuredLogger.fields(
                "duration", duration + "ms",
                "result", result
            ));

        } catch (Exception e) {
            logger.severe("Model training failed", e, StructuredLogger.fields(
                "modelType", modelType,
                "errorMessage", e.getMessage()
            ));
        } finally {
            logger.clearContext();
        }
    }

    /**
     * Example 5: Performance Monitoring with Structured Logging
     *
     * Shows how to log performance metrics for analysis and optimization.
     */
    public static void example5_PerformanceMonitoring() {
        StructuredLogger logger = StructuredLogger.getLogger("Performance");

        // Monitor operation performance
        long startTime = System.currentTimeMillis();

        // ... perform operation ...
        try {
            Thread.sleep(100); // Simulate work
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;

        // Log with performance metrics
        logger.info("Operation completed", StructuredLogger.fields(
            "operationType", "data_processing",
            "duration", duration,
            "recordsProcessed", 5000,
            "throughput", (5000.0 / duration * 1000) + " records/sec"
        ));

        // Log slow operations as warnings
        if (duration > 200) {
            logger.warning("Slow operation detected", StructuredLogger.fields(
                "operationType", "data_processing",
                "duration", duration,
                "threshold", 200
            ));
        }
    }

    /**
     * Example 6: Error Handling with Context
     *
     * Demonstrates best practices for error logging with full context
     * for debugging.
     */
    public static void example6_ErrorHandlingWithContext() {
        StructuredLogger logger = StructuredLogger.getLogger("ErrorHandling");

        String variableName = "invalid_var";

        // Add context before operations
        logger.addContext("component", "VariableStore");
        logger.addContext("operation", "getValue");

        try {
            VariableStore store = new VariableStore();

            logger.debug("Attempting to retrieve variable", StructuredLogger.fields(
                "variableName", variableName
            ));

            Object value = store.getValue(variableName);

            logger.debug("Variable retrieved successfully", StructuredLogger.fields(
                "variableName", variableName,
                "value", value
            ));

        } catch (RuntimeException e) {
            // Log error with full context
            logger.severe("Variable retrieval failed", e, StructuredLogger.fields(
                "variableName", variableName,
                "errorType", e.getClass().getSimpleName(),
                "errorMessage", e.getMessage()
            ));

            // Context is preserved for subsequent error handling
            logger.warning("Attempting fallback strategy");

        } finally {
            logger.clearContext();
        }
    }

    /**
     * Example 7: Multi-threaded Logging
     *
     * Shows how context is isolated per thread for safe concurrent logging.
     */
    public static void example7_MultithreadedLogging() {
        StructuredLogger logger = StructuredLogger.getLogger("Concurrent");

        // Create multiple threads with different contexts
        for (int i = 0; i < 5; i++) {
            final int threadId = i;

            new Thread(() -> {
                // Each thread has its own context
                logger.addContext("threadId", threadId);
                logger.addContext("jobId", "JOB-" + threadId);

                logger.info("Thread started");

                // Simulate work
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }

                logger.info("Thread processing", StructuredLogger.fields(
                    "progress", "50%"
                ));

                logger.info("Thread completed");

                // Clean up thread-local context
                logger.clearContext();

            }).start();
        }

        // Each thread's logs will have its own context
        // Thread 0: "Thread started [threadId=0, jobId=JOB-0]"
        // Thread 1: "Thread started [threadId=1, jobId=JOB-1]"
        // etc.
    }

    /**
     * Example 8: Integration with Existing Code
     *
     * Shows how to update existing logging calls to use structured logging.
     */
    public static void example8_MigratingExistingCode() {
        // OLD WAY (unstructured):
        // Logger logger = Logger.getLogger(MyClass.class.getName());
        // logger.info("Job submitted: " + jobName + " to " + scheduler + " with " + nodes + " nodes");

        // NEW WAY (structured):
        StructuredLogger logger = StructuredLogger.getLogger(StructuredLoggingExample.class);
        logger.info("Job submitted", StructuredLogger.fields(
            "jobName", "simulation_001",
            "scheduler", "SLURM",
            "nodes", 16
        ));

        // Benefits:
        // 1. Fields are easily parseable by log aggregation tools
        // 2. No string concatenation overhead
        // 3. Consistent format across all logs
        // 4. Easy to search/filter: scheduler="SLURM"
    }

    /**
     * Example 9: Conditional Logging for Performance
     *
     * Shows how to avoid expensive operations when logging is disabled.
     */
    public static void example9_ConditionalLogging() {
        StructuredLogger logger = StructuredLogger.getLogger("Performance");

        // Check if level is enabled before expensive operations
        if (logger.isLoggable(java.util.logging.Level.FINE)) {
            // Only compute expensive data if debug logging is enabled
            Map<String, Object> expensiveData = computeExpensiveDebugInfo();
            logger.debug("Detailed debug info", expensiveData);
        }

        // For simple logs, no need to check
        logger.info("Operation started");
    }

    private static Map<String, Object> computeExpensiveDebugInfo() {
        // Simulate expensive computation
        Map<String, Object> data = new HashMap<>();
        data.put("memoryUsage", Runtime.getRuntime().totalMemory());
        data.put("threadCount", Thread.activeCount());
        return data;
    }

    /**
     * Example 10: Structured Logging Best Practices
     */
    public static void example10_BestPractices() {
        StructuredLogger logger = StructuredLogger.getLogger("BestPractices");

        // 1. Use consistent field names across your application
        //    Good: "jobName", "scheduler", "nodes"
        //    Bad:  "job_name", "JobName", "job"

        // 2. Add context early in request processing
        logger.addContext("requestId", UUID.randomUUID().toString());

        // 3. Log at appropriate levels
        logger.debug("Detailed debug information");   // Development only
        logger.info("Normal operation events");       // Production
        logger.warning("Unexpected but handled");     // Production
        logger.severe("Critical errors");             // Production + alerts

        // 4. Include timing information
        long start = System.currentTimeMillis();
        // ... operation ...
        long duration = System.currentTimeMillis() - start;
        logger.info("Operation completed", StructuredLogger.fields(
            "duration", duration,
            "durationMs", duration + "ms"
        ));

        // 5. Always clear context when done
        logger.clearContext();

        // 6. Use structured fields for searchable data
        //    Good: logger.info("Job submitted", fields("jobId", jobId))
        //    Bad:  logger.info("Job " + jobId + " submitted")

        // 7. Include error context in exception logs
        try {
            throw new RuntimeException("Example error");
        } catch (Exception e) {
            logger.severe("Operation failed", e, StructuredLogger.fields(
                "operation", "example",
                "retryable", true
            ));
        }
    }

    public static void main(String[] args) {
        System.out.println("See method implementations for structured logging examples");
        System.out.println("Examples cover:");
        System.out.println("  1. Basic structured logging");
        System.out.println("  2. Thread-local context");
        System.out.println("  3. Job submission logging");
        System.out.println("  4. Python bridge logging");
        System.out.println("  5. Performance monitoring");
        System.out.println("  6. Error handling");
        System.out.println("  7. Multi-threaded logging");
        System.out.println("  8. Migration guide");
        System.out.println("  9. Conditional logging");
        System.out.println(" 10. Best practices");
    }
}
