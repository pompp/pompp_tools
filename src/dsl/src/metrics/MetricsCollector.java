package metrics;

/**
 * Metrics Collector for POMPP DSL v2.0
 *
 * Collects and exports metrics for monitoring and observability.
 * Compatible with Prometheus and other monitoring systems.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.logging.*;

public class MetricsCollector {
    private static final Logger logger = Logger.getLogger(MetricsCollector.class.getName());
    private static final MetricsCollector INSTANCE = new MetricsCollector();

    // Counters
    private final AtomicLong jobsSubmitted = new AtomicLong(0);
    private final AtomicLong jobsSucceeded = new AtomicLong(0);
    private final AtomicLong jobsFailed = new AtomicLong(0);
    private final AtomicLong pythonCallsTotal = new AtomicLong(0);
    private final AtomicLong pythonCallsFailed = new AtomicLong(0);
    private final AtomicLong variableOperations = new AtomicLong(0);
    private final AtomicLong expressionEvaluations = new AtomicLong(0);

    // Gauges
    private final AtomicInteger activePythonProcesses = new AtomicInteger(0);
    private final AtomicInteger currentScopeDepth = new AtomicInteger(1);
    private final AtomicInteger activeObjects = new AtomicInteger(0);

    // Histograms (simplified - track min/max/avg)
    private final ConcurrentHashMap<String, TimingStats> timingStats = new ConcurrentHashMap<>();

    // Health status
    private volatile boolean healthy = true;
    private volatile String healthMessage = "OK";

    private MetricsCollector() {
        // Initialize timing stats
        timingStats.put("job_submission_ms", new TimingStats());
        timingStats.put("python_execution_ms", new TimingStats());
        timingStats.put("expression_eval_us", new TimingStats());
    }

    public static MetricsCollector getInstance() {
        return INSTANCE;
    }

    // Counter operations
    public void incrementJobsSubmitted() {
        jobsSubmitted.incrementAndGet();
    }

    public void incrementJobsSucceeded() {
        jobsSucceeded.incrementAndGet();
    }

    public void incrementJobsFailed() {
        jobsFailed.incrementAndGet();
    }

    public void incrementPythonCalls() {
        pythonCallsTotal.incrementAndGet();
    }

    public void incrementPythonCallsFailed() {
        pythonCallsFailed.incrementAndGet();
    }

    public void incrementVariableOperations() {
        variableOperations.incrementAndGet();
    }

    public void incrementExpressionEvaluations() {
        expressionEvaluations.incrementAndGet();
    }

    // Gauge operations
    public void setActivePythonProcesses(int count) {
        activePythonProcesses.set(count);
    }

    public void incrementActivePythonProcesses() {
        activePythonProcesses.incrementAndGet();
    }

    public void decrementActivePythonProcesses() {
        activePythonProcesses.decrementAndGet();
    }

    public void setCurrentScopeDepth(int depth) {
        currentScopeDepth.set(depth);
    }

    public void setActiveObjects(int count) {
        activeObjects.set(count);
    }

    // Timing operations
    public void recordJobSubmissionTime(long milliseconds) {
        timingStats.get("job_submission_ms").record(milliseconds);
    }

    public void recordPythonExecutionTime(long milliseconds) {
        timingStats.get("python_execution_ms").record(milliseconds);
    }

    public void recordExpressionEvalTime(long microseconds) {
        timingStats.get("expression_eval_us").record(microseconds);
    }

    // Health status
    public void setHealthy(boolean healthy, String message) {
        this.healthy = healthy;
        this.healthMessage = message;
        if (!healthy) {
            logger.warning("Health check failed: " + message);
        }
    }

    public boolean isHealthy() {
        return healthy;
    }

    public String getHealthMessage() {
        return healthMessage;
    }

    // Export metrics in Prometheus format
    public String exportPrometheusFormat() {
        StringBuilder sb = new StringBuilder();

        // Counters
        sb.append("# HELP pompp_jobs_submitted_total Total number of jobs submitted\n");
        sb.append("# TYPE pompp_jobs_submitted_total counter\n");
        sb.append("pompp_jobs_submitted_total ").append(jobsSubmitted.get()).append("\n");

        sb.append("# HELP pompp_jobs_succeeded_total Total number of jobs that succeeded\n");
        sb.append("# TYPE pompp_jobs_succeeded_total counter\n");
        sb.append("pompp_jobs_succeeded_total ").append(jobsSucceeded.get()).append("\n");

        sb.append("# HELP pompp_jobs_failed_total Total number of jobs that failed\n");
        sb.append("# TYPE pompp_jobs_failed_total counter\n");
        sb.append("pompp_jobs_failed_total ").append(jobsFailed.get()).append("\n");

        sb.append("# HELP pompp_python_calls_total Total number of Python calls\n");
        sb.append("# TYPE pompp_python_calls_total counter\n");
        sb.append("pompp_python_calls_total ").append(pythonCallsTotal.get()).append("\n");

        sb.append("# HELP pompp_python_calls_failed_total Total number of failed Python calls\n");
        sb.append("# TYPE pompp_python_calls_failed_total counter\n");
        sb.append("pompp_python_calls_failed_total ").append(pythonCallsFailed.get()).append("\n");

        sb.append("# HELP pompp_variable_operations_total Total number of variable operations\n");
        sb.append("# TYPE pompp_variable_operations_total counter\n");
        sb.append("pompp_variable_operations_total ").append(variableOperations.get()).append("\n");

        sb.append("# HELP pompp_expression_evaluations_total Total number of expression evaluations\n");
        sb.append("# TYPE pompp_expression_evaluations_total counter\n");
        sb.append("pompp_expression_evaluations_total ").append(expressionEvaluations.get()).append("\n");

        // Gauges
        sb.append("# HELP pompp_active_python_processes Current number of active Python processes\n");
        sb.append("# TYPE pompp_active_python_processes gauge\n");
        sb.append("pompp_active_python_processes ").append(activePythonProcesses.get()).append("\n");

        sb.append("# HELP pompp_current_scope_depth Current variable scope depth\n");
        sb.append("# TYPE pompp_current_scope_depth gauge\n");
        sb.append("pompp_current_scope_depth ").append(currentScopeDepth.get()).append("\n");

        sb.append("# HELP pompp_active_objects Current number of active DSL objects\n");
        sb.append("# TYPE pompp_active_objects gauge\n");
        sb.append("pompp_active_objects ").append(activeObjects.get()).append("\n");

        // Timing statistics
        for (Map.Entry<String, TimingStats> entry : timingStats.entrySet()) {
            String name = entry.getKey().replace("_", "_");
            TimingStats stats = entry.getValue();

            sb.append("# HELP pompp_").append(name).append("_min Minimum ").append(name).append("\n");
            sb.append("# TYPE pompp_").append(name).append("_min gauge\n");
            sb.append("pompp_").append(name).append("_min ").append(stats.getMin()).append("\n");

            sb.append("# HELP pompp_").append(name).append("_max Maximum ").append(name).append("\n");
            sb.append("# TYPE pompp_").append(name).append("_max gauge\n");
            sb.append("pompp_").append(name).append("_max ").append(stats.getMax()).append("\n");

            sb.append("# HELP pompp_").append(name).append("_avg Average ").append(name).append("\n");
            sb.append("# TYPE pompp_").append(name).append("_avg gauge\n");
            sb.append("pompp_").append(name).append("_avg ").append(stats.getAverage()).append("\n");

            sb.append("# HELP pompp_").append(name).append("_count Count of ").append(name).append("\n");
            sb.append("# TYPE pompp_").append(name).append("_count counter\n");
            sb.append("pompp_").append(name).append("_count ").append(stats.getCount()).append("\n");
        }

        // Health status
        sb.append("# HELP pompp_health Health status (1=healthy, 0=unhealthy)\n");
        sb.append("# TYPE pompp_health gauge\n");
        sb.append("pompp_health ").append(healthy ? 1 : 0).append("\n");

        return sb.toString();
    }

    // Export metrics in JSON format
    public String exportJsonFormat() {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"counters\": {\n");
        sb.append("    \"jobs_submitted\": ").append(jobsSubmitted.get()).append(",\n");
        sb.append("    \"jobs_succeeded\": ").append(jobsSucceeded.get()).append(",\n");
        sb.append("    \"jobs_failed\": ").append(jobsFailed.get()).append(",\n");
        sb.append("    \"python_calls_total\": ").append(pythonCallsTotal.get()).append(",\n");
        sb.append("    \"python_calls_failed\": ").append(pythonCallsFailed.get()).append(",\n");
        sb.append("    \"variable_operations\": ").append(variableOperations.get()).append(",\n");
        sb.append("    \"expression_evaluations\": ").append(expressionEvaluations.get()).append("\n");
        sb.append("  },\n");
        sb.append("  \"gauges\": {\n");
        sb.append("    \"active_python_processes\": ").append(activePythonProcesses.get()).append(",\n");
        sb.append("    \"current_scope_depth\": ").append(currentScopeDepth.get()).append(",\n");
        sb.append("    \"active_objects\": ").append(activeObjects.get()).append("\n");
        sb.append("  },\n");
        sb.append("  \"timings\": {\n");
        boolean first = true;
        for (Map.Entry<String, TimingStats> entry : timingStats.entrySet()) {
            if (!first) sb.append(",\n");
            first = false;
            sb.append("    \"").append(entry.getKey()).append("\": {\n");
            sb.append("      \"min\": ").append(entry.getValue().getMin()).append(",\n");
            sb.append("      \"max\": ").append(entry.getValue().getMax()).append(",\n");
            sb.append("      \"avg\": ").append(entry.getValue().getAverage()).append(",\n");
            sb.append("      \"count\": ").append(entry.getValue().getCount()).append("\n");
            sb.append("    }");
        }
        sb.append("\n  },\n");
        sb.append("  \"health\": {\n");
        sb.append("    \"healthy\": ").append(healthy).append(",\n");
        sb.append("    \"message\": \"").append(healthMessage).append("\"\n");
        sb.append("  }\n");
        sb.append("}\n");
        return sb.toString();
    }

    // Reset all metrics (for testing)
    public void reset() {
        jobsSubmitted.set(0);
        jobsSucceeded.set(0);
        jobsFailed.set(0);
        pythonCallsTotal.set(0);
        pythonCallsFailed.set(0);
        variableOperations.set(0);
        expressionEvaluations.set(0);
        activePythonProcesses.set(0);
        currentScopeDepth.set(1);
        activeObjects.set(0);
        timingStats.values().forEach(TimingStats::reset);
        healthy = true;
        healthMessage = "OK";
    }

    // Inner class for timing statistics
    private static class TimingStats {
        private final AtomicLong min = new AtomicLong(Long.MAX_VALUE);
        private final AtomicLong max = new AtomicLong(0);
        private final AtomicLong sum = new AtomicLong(0);
        private final AtomicLong count = new AtomicLong(0);

        public void record(long value) {
            // Update min
            long currentMin = min.get();
            while (value < currentMin && !min.compareAndSet(currentMin, value)) {
                currentMin = min.get();
            }

            // Update max
            long currentMax = max.get();
            while (value > currentMax && !max.compareAndSet(currentMax, value)) {
                currentMax = max.get();
            }

            // Update sum and count
            sum.addAndGet(value);
            count.incrementAndGet();
        }

        public long getMin() {
            long m = min.get();
            return m == Long.MAX_VALUE ? 0 : m;
        }

        public long getMax() {
            return max.get();
        }

        public double getAverage() {
            long c = count.get();
            return c == 0 ? 0.0 : (double) sum.get() / c;
        }

        public long getCount() {
            return count.get();
        }

        public void reset() {
            min.set(Long.MAX_VALUE);
            max.set(0);
            sum.set(0);
            count.set(0);
        }
    }
}
