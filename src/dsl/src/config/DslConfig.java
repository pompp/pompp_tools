package config;

/**
 * Configuration System for POMPP DSL v2.0
 *
 * Provides centralized configuration management with support for:
 * - Property files
 * - Environment variables
 * - System properties
 * - Default values
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import java.io.*;
import java.util.*;
import java.util.logging.*;
import java.util.concurrent.locks.*;

public class DslConfig {
    private static final Logger logger = Logger.getLogger(DslConfig.class.getName());
    private static DslConfig instance;

    private final Properties properties;
    private final Map<String, String> configSources;
    private final ReadWriteLock lock;  // CRITICAL FIX: Add ReadWriteLock for thread safety

    // Configuration keys
    public static final String PYTHON_TIMEOUT_SECONDS = "python.timeout.seconds";
    public static final String PYTHON_COMMAND = "python.command";
    public static final String PYTHON_ENABLED = "python.enabled";

    public static final String SCHEDULER_TIMEOUT_SECONDS = "scheduler.timeout.seconds";

    public static final String JOB_MAX_NODES = "job.validation.max_nodes";
    public static final String JOB_MAX_THREADS = "job.validation.max_threads";

    public static final String OUTPUT_MAX_SIZE_MB = "output.max_size_mb";

    public static final String METRICS_ENABLED = "metrics.enabled";
    public static final String METRICS_PORT = "metrics.port";
    public static final String METRICS_FORMAT = "metrics.format";

    public static final String LOG_LEVEL = "log.level";
    public static final String LOG_DIR = "log.dir";

    public static final String CACHE_ENABLED = "cache.enabled";
    public static final String CACHE_SIZE = "cache.size";

    // Default values
    private static final Map<String, String> DEFAULTS = new HashMap<>();
    static {
        DEFAULTS.put(PYTHON_TIMEOUT_SECONDS, "300");
        DEFAULTS.put(PYTHON_COMMAND, "python3");
        DEFAULTS.put(PYTHON_ENABLED, "true");

        DEFAULTS.put(SCHEDULER_TIMEOUT_SECONDS, "60");

        DEFAULTS.put(JOB_MAX_NODES, "10000");
        DEFAULTS.put(JOB_MAX_THREADS, "10000");

        DEFAULTS.put(OUTPUT_MAX_SIZE_MB, "10");

        DEFAULTS.put(METRICS_ENABLED, "false");
        DEFAULTS.put(METRICS_PORT, "9090");
        DEFAULTS.put(METRICS_FORMAT, "prometheus");

        DEFAULTS.put(LOG_LEVEL, "INFO");
        DEFAULTS.put(LOG_DIR, "/var/log/pompp");

        DEFAULTS.put(CACHE_ENABLED, "true");
        DEFAULTS.put(CACHE_SIZE, "1000");
    }

    private DslConfig() {
        this.properties = new Properties();
        this.configSources = new HashMap<>();
        this.lock = new ReentrantReadWriteLock();  // Initialize lock

        // Load configuration in order of precedence (lowest to highest):
        // 1. Default values
        // 2. Config file in classpath
        // 3. Config file in /etc/pompp-dsl/
        // 4. Config file in home directory
        // 5. System properties
        // 6. Environment variables

        loadDefaults();
        loadFromClasspath();
        loadFromSystemConfig();
        loadFromUserConfig();
        loadFromSystemProperties();
        loadFromEnvironment();
    }

    /**
     * Get singleton instance.
     *
     * @return DslConfig instance
     */
    public static synchronized DslConfig getInstance() {
        if (instance == null) {
            instance = new DslConfig();
        }
        return instance;
    }

    /**
     * Reload configuration from all sources.
     * CRITICAL FIX: Use write lock for thread-safe reload.
     */
    public void reload() {
        lock.writeLock().lock();
        try {
            properties.clear();
            configSources.clear();

            loadDefaults();
            loadFromClasspath();
            loadFromSystemConfig();
            loadFromUserConfig();
            loadFromSystemProperties();
            loadFromEnvironment();

            logger.info("Configuration reloaded");
        } finally {
            lock.writeLock().unlock();
        }
    }

    private void loadDefaults() {
        for (Map.Entry<String, String> entry : DEFAULTS.entrySet()) {
            properties.setProperty(entry.getKey(), entry.getValue());
            configSources.put(entry.getKey(), "default");
        }
        logger.fine("Loaded default configuration");
    }

    private void loadFromClasspath() {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("pompp-dsl.properties")) {
            if (is != null) {
                Properties props = new Properties();
                props.load(is);
                for (String key : props.stringPropertyNames()) {
                    properties.setProperty(key, props.getProperty(key));
                    configSources.put(key, "classpath");
                }
                logger.fine("Loaded configuration from classpath");
            }
        } catch (IOException e) {
            logger.log(Level.FINE, "No configuration file in classpath", e);
        }
    }

    private void loadFromSystemConfig() {
        File configFile = new File("/etc/pompp-dsl/pompp-dsl.properties");
        loadFromFile(configFile, "system");
    }

    private void loadFromUserConfig() {
        String homeDir = System.getProperty("user.home");
        File configFile = new File(homeDir, ".pompp-dsl.properties");
        loadFromFile(configFile, "user");
    }

    private void loadFromFile(File file, String source) {
        if (file.exists() && file.canRead()) {
            try (InputStream is = new FileInputStream(file)) {
                Properties props = new Properties();
                props.load(is);
                for (String key : props.stringPropertyNames()) {
                    properties.setProperty(key, props.getProperty(key));
                    configSources.put(key, source + ":" + file.getAbsolutePath());
                }
                logger.fine("Loaded configuration from " + file.getAbsolutePath());
            } catch (IOException e) {
                logger.log(Level.WARNING, "Failed to load configuration from " + file, e);
            }
        }
    }

    private void loadFromSystemProperties() {
        for (String key : DEFAULTS.keySet()) {
            String sysProp = "pompp." + key;
            String value = System.getProperty(sysProp);
            if (value != null) {
                properties.setProperty(key, value);
                configSources.put(key, "system-property:" + sysProp);
            }
        }
    }

    private void loadFromEnvironment() {
        for (String key : DEFAULTS.keySet()) {
            // Convert key to environment variable format: python.timeout.seconds → POMPP_PYTHON_TIMEOUT_SECONDS
            String envVar = "POMPP_" + key.toUpperCase().replace('.', '_');
            String value = System.getenv(envVar);
            if (value != null) {
                properties.setProperty(key, value);
                configSources.put(key, "environment:" + envVar);
            }
        }
    }

    /**
     * Get configuration value as string.
     * CRITICAL FIX: Thread-safe with read lock.
     *
     * @param key Configuration key
     * @return Configuration value, or null if not found
     */
    public String getString(String key) {
        lock.readLock().lock();
        try {
            return properties.getProperty(key);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get configuration value as string with default.
     * CRITICAL FIX: Thread-safe with read lock.
     *
     * @param key Configuration key
     * @param defaultValue Default value if not found
     * @return Configuration value
     */
    public String getString(String key, String defaultValue) {
        lock.readLock().lock();
        try {
            return properties.getProperty(key, defaultValue);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get configuration value as integer.
     * CRITICAL FIX: Thread-safe with read lock.
     *
     * @param key Configuration key
     * @return Configuration value as integer
     * @throws IllegalArgumentException if key not found or value invalid
     */
    public int getInt(String key) {
        lock.readLock().lock();
        try {
            String value = properties.getProperty(key);
            if (value == null) {
                throw new IllegalArgumentException("Configuration key not found: " + key);
            }
            try {
                return Integer.parseInt(value);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid integer value for " + key + ": " + value, e);
            }
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get configuration value as integer with default.
     * CRITICAL FIX: Thread-safe with read lock.
     *
     * @param key Configuration key
     * @param defaultValue Default value if not found
     * @return Configuration value as integer
     */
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
                logger.warning("Invalid integer value for " + key + ": " + value + ", using default: " + defaultValue);
                return defaultValue;
            }
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get configuration value as long.
     * CRITICAL FIX: Thread-safe with read lock.
     *
     * @param key Configuration key
     * @return Configuration value as long
     * @throws IllegalArgumentException if key not found or value invalid
     */
    public long getLong(String key) {
        lock.readLock().lock();
        try {
            String value = properties.getProperty(key);
            if (value == null) {
                throw new IllegalArgumentException("Configuration key not found: " + key);
            }
            try {
                return Long.parseLong(value);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid long value for " + key + ": " + value, e);
            }
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get configuration value as long with default.
     * CRITICAL FIX: Thread-safe with read lock.
     *
     * @param key Configuration key
     * @param defaultValue Default value if not found
     * @return Configuration value as long
     */
    public long getLong(String key, long defaultValue) {
        lock.readLock().lock();
        try {
            String value = properties.getProperty(key);
            if (value == null) {
                return defaultValue;
            }
            try {
                return Long.parseLong(value);
            } catch (NumberFormatException e) {
                logger.warning("Invalid long value for " + key + ": " + value + ", using default: " + defaultValue);
                return defaultValue;
            }
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get configuration value as boolean.
     * CRITICAL FIX: Thread-safe with read lock.
     *
     * @param key Configuration key
     * @return Configuration value as boolean
     * @throws IllegalArgumentException if key not found
     */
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

    /**
     * Get configuration value as boolean with default.
     * CRITICAL FIX: Thread-safe with read lock.
     *
     * @param key Configuration key
     * @param defaultValue Default value if not found
     * @return Configuration value as boolean
     */
    public boolean getBoolean(String key, boolean defaultValue) {
        lock.readLock().lock();
        try {
            String value = properties.getProperty(key);
            if (value == null) {
                return defaultValue;
            }
            return Boolean.parseBoolean(value);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Set configuration value programmatically.
     * CRITICAL FIX: Thread-safe with write lock.
     *
     * @param key Configuration key
     * @param value Configuration value
     */
    public void set(String key, String value) {
        lock.writeLock().lock();
        try {
            properties.setProperty(key, value);
            configSources.put(key, "programmatic");
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Check if configuration key exists.
     * CRITICAL FIX: Thread-safe with read lock.
     *
     * @param key Configuration key
     * @return true if key exists
     */
    public boolean has(String key) {
        lock.readLock().lock();
        try {
            return properties.containsKey(key);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get all configuration keys.
     * CRITICAL FIX: Thread-safe with read lock.
     *
     * @return Copy of all configuration keys
     */
    public Set<String> getKeys() {
        lock.readLock().lock();
        try {
            return new HashSet<>(properties.stringPropertyNames());
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get configuration source for a key.
     * CRITICAL FIX: Thread-safe with read lock.
     *
     * @param key Configuration key
     * @return Source of the configuration value (e.g., "default", "system-property:pompp.log.level")
     */
    public String getSource(String key) {
        lock.readLock().lock();
        try {
            return configSources.getOrDefault(key, "unknown");
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get all configuration as Properties.
     * CRITICAL FIX: Thread-safe with read lock.
     *
     * @return Copy of all configuration properties
     */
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

    /**
     * Print current configuration to output stream.
     *
     * @param out Output stream
     */
    public void printConfig(PrintStream out) {
        out.println("=== POMPP DSL Configuration ===");
        List<String> keys = new ArrayList<>(properties.stringPropertyNames());
        Collections.sort(keys);

        for (String key : keys) {
            String value = properties.getProperty(key);
            String source = configSources.get(key);
            out.printf("%-40s = %-20s [%s]%n", key, value, source);
        }
        out.println("==============================");
    }

    /**
     * Validate configuration values.
     *
     * @return List of validation errors (empty if valid)
     */
    public List<String> validate() {
        List<String> errors = new ArrayList<>();

        // Validate timeout values
        int pythonTimeout = getInt(PYTHON_TIMEOUT_SECONDS, -1);
        if (pythonTimeout <= 0) {
            errors.add(PYTHON_TIMEOUT_SECONDS + " must be positive");
        }

        int schedulerTimeout = getInt(SCHEDULER_TIMEOUT_SECONDS, -1);
        if (schedulerTimeout <= 0) {
            errors.add(SCHEDULER_TIMEOUT_SECONDS + " must be positive");
        }

        // Validate job limits
        int maxNodes = getInt(JOB_MAX_NODES, -1);
        if (maxNodes <= 0) {
            errors.add(JOB_MAX_NODES + " must be positive");
        }

        int maxThreads = getInt(JOB_MAX_THREADS, -1);
        if (maxThreads <= 0) {
            errors.add(JOB_MAX_THREADS + " must be positive");
        }

        // Validate output size
        int maxOutputSize = getInt(OUTPUT_MAX_SIZE_MB, -1);
        if (maxOutputSize <= 0) {
            errors.add(OUTPUT_MAX_SIZE_MB + " must be positive");
        }

        // Validate metrics port
        if (getBoolean(METRICS_ENABLED, false)) {
            int metricsPort = getInt(METRICS_PORT, -1);
            if (metricsPort < 1024 || metricsPort > 65535) {
                errors.add(METRICS_PORT + " must be between 1024 and 65535");
            }
        }

        return errors;
    }
}
