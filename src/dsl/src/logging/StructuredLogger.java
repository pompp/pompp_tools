package logging;

/**
 * Structured Logging Utility for DSL v2.0
 *
 * Provides enhanced logging with contextual information using key-value pairs.
 * Wraps java.util.logging.Logger with structured logging capabilities.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import java.util.*;
import java.util.logging.*;

public class StructuredLogger {
    private final Logger logger;
    private final ThreadLocal<Map<String, Object>> context;

    private StructuredLogger(Logger logger) {
        this.logger = logger;
        this.context = ThreadLocal.withInitial(HashMap::new);
    }

    /**
     * Get a structured logger for the specified class.
     *
     * @param clazz The class for which to create the logger
     * @return StructuredLogger instance
     */
    public static StructuredLogger getLogger(Class<?> clazz) {
        return new StructuredLogger(Logger.getLogger(clazz.getName()));
    }

    /**
     * Get a structured logger with the specified name.
     *
     * @param name Logger name
     * @return StructuredLogger instance
     */
    public static StructuredLogger getLogger(String name) {
        return new StructuredLogger(Logger.getLogger(name));
    }

    /**
     * Add context to the current thread's logging context.
     * Context is automatically included in all subsequent log messages.
     *
     * @param key Context key
     * @param value Context value
     * @return this for chaining
     */
    public StructuredLogger addContext(String key, Object value) {
        context.get().put(key, value);
        return this;
    }

    /**
     * Clear all context for the current thread.
     */
    public void clearContext() {
        context.get().clear();
    }

    /**
     * CRITICAL FIX: Clear and remove ThreadLocal context for current thread.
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
     * Remove a specific context key for the current thread.
     *
     * @param key Key to remove
     */
    public void removeContext(String key) {
        context.get().remove(key);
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
     *
     * @return AutoCloseable LogContext for safe ThreadLocal management
     */
    public LogContext withContext() {
        return new LogContext(this);
    }

    /**
     * Auto-closeable context for safe ThreadLocal management.
     * Automatically cleans up ThreadLocal when closed.
     */
    public static class LogContext implements AutoCloseable {
        private final StructuredLogger logger;

        private LogContext(StructuredLogger logger) {
            this.logger = logger;
        }

        /**
         * Add a key-value pair to the context.
         *
         * @param key Context key
         * @param value Context value
         * @return this for chaining
         */
        public LogContext add(String key, Object value) {
            logger.addContext(key, value);
            return this;
        }

        /**
         * Auto-cleanup when context is closed.
         */
        @Override
        public void close() {
            logger.cleanup();  // Clean up ThreadLocal
        }
    }

    /**
     * Format a log message with structured context.
     *
     * @param message Base message
     * @param fields Additional fields for this log entry
     * @return Formatted message with context
     */
    private String formatMessage(String message, Map<String, Object> fields) {
        StringBuilder sb = new StringBuilder(message);

        // Add thread-local context
        Map<String, Object> threadContext = context.get();
        if (!threadContext.isEmpty()) {
            sb.append(" [");
            boolean first = true;
            for (Map.Entry<String, Object> entry : threadContext.entrySet()) {
                if (!first) sb.append(", ");
                sb.append(entry.getKey()).append("=").append(entry.getValue());
                first = false;
            }
            sb.append("]");
        }

        // Add fields specific to this log entry
        if (fields != null && !fields.isEmpty()) {
            sb.append(" {");
            boolean first = true;
            for (Map.Entry<String, Object> entry : fields.entrySet()) {
                if (!first) sb.append(", ");
                sb.append(entry.getKey()).append("=").append(formatValue(entry.getValue()));
                first = false;
            }
            sb.append("}");
        }

        return sb.toString();
    }

    /**
     * Format a value for logging.
     *
     * @param value Value to format
     * @return Formatted string representation
     */
    private String formatValue(Object value) {
        if (value == null) {
            return "null";
        } else if (value instanceof String) {
            return "\"" + value + "\"";
        } else if (value instanceof Collection) {
            return "[" + ((Collection<?>) value).size() + " items]";
        } else if (value instanceof Map) {
            return "{" + ((Map<?, ?>) value).size() + " entries}";
        } else {
            return value.toString();
        }
    }

    /**
     * Log a message at INFO level with structured fields.
     *
     * @param message Log message
     * @param fields Structured fields
     */
    public void info(String message, Map<String, Object> fields) {
        if (logger.isLoggable(Level.INFO)) {
            logger.info(formatMessage(message, fields));
        }
    }

    /**
     * Log a message at INFO level.
     *
     * @param message Log message
     */
    public void info(String message) {
        info(message, null);
    }

    /**
     * Log a message at WARNING level with structured fields.
     *
     * @param message Log message
     * @param fields Structured fields
     */
    public void warning(String message, Map<String, Object> fields) {
        if (logger.isLoggable(Level.WARNING)) {
            logger.warning(formatMessage(message, fields));
        }
    }

    /**
     * Log a message at WARNING level.
     *
     * @param message Log message
     */
    public void warning(String message) {
        warning(message, null);
    }

    /**
     * Log a message at SEVERE level with structured fields.
     *
     * @param message Log message
     * @param fields Structured fields
     */
    public void severe(String message, Map<String, Object> fields) {
        if (logger.isLoggable(Level.SEVERE)) {
            logger.severe(formatMessage(message, fields));
        }
    }

    /**
     * Log a message at SEVERE level.
     *
     * @param message Log message
     */
    public void severe(String message) {
        severe(message, null);
    }

    /**
     * Log a message at SEVERE level with exception and structured fields.
     *
     * @param message Log message
     * @param thrown Exception to log
     * @param fields Structured fields
     */
    public void severe(String message, Throwable thrown, Map<String, Object> fields) {
        if (logger.isLoggable(Level.SEVERE)) {
            logger.log(Level.SEVERE, formatMessage(message, fields), thrown);
        }
    }

    /**
     * Log a message at SEVERE level with exception.
     *
     * @param message Log message
     * @param thrown Exception to log
     */
    public void severe(String message, Throwable thrown) {
        severe(message, thrown, null);
    }

    /**
     * Log a message at FINE level with structured fields (debug level).
     *
     * @param message Log message
     * @param fields Structured fields
     */
    public void debug(String message, Map<String, Object> fields) {
        if (logger.isLoggable(Level.FINE)) {
            logger.fine(formatMessage(message, fields));
        }
    }

    /**
     * Log a message at FINE level (debug level).
     *
     * @param message Log message
     */
    public void debug(String message) {
        debug(message, null);
    }

    /**
     * Log a message at FINER level with structured fields (trace level).
     *
     * @param message Log message
     * @param fields Structured fields
     */
    public void trace(String message, Map<String, Object> fields) {
        if (logger.isLoggable(Level.FINER)) {
            logger.finer(formatMessage(message, fields));
        }
    }

    /**
     * Log a message at FINER level (trace level).
     *
     * @param message Log message
     */
    public void trace(String message) {
        trace(message, null);
    }

    /**
     * Log a message at the specified level with structured fields.
     *
     * @param level Log level
     * @param message Log message
     * @param fields Structured fields
     */
    public void log(Level level, String message, Map<String, Object> fields) {
        if (logger.isLoggable(level)) {
            logger.log(level, formatMessage(message, fields));
        }
    }

    /**
     * Log a message at the specified level with exception and structured fields.
     *
     * @param level Log level
     * @param message Log message
     * @param thrown Exception to log
     * @param fields Structured fields
     */
    public void log(Level level, String message, Throwable thrown, Map<String, Object> fields) {
        if (logger.isLoggable(level)) {
            logger.log(level, formatMessage(message, fields), thrown);
        }
    }

    /**
     * Check if a message at the specified level would be logged.
     *
     * @param level Log level to check
     * @return true if the level is enabled
     */
    public boolean isLoggable(Level level) {
        return logger.isLoggable(level);
    }

    /**
     * Get the underlying java.util.logging.Logger.
     *
     * @return The wrapped Logger instance
     */
    public Logger getUnderlyingLogger() {
        return logger;
    }

    /**
     * Helper method to create a Map of fields for structured logging.
     *
     * @param keyValues Alternating key-value pairs
     * @return Map of fields
     * @throws IllegalArgumentException if odd number of arguments
     */
    public static Map<String, Object> fields(Object... keyValues) {
        if (keyValues.length % 2 != 0) {
            throw new IllegalArgumentException("Must provide even number of arguments (key-value pairs)");
        }

        Map<String, Object> fields = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            String key = keyValues[i].toString();
            Object value = keyValues[i + 1];
            fields.put(key, value);
        }

        return fields;
    }
}
