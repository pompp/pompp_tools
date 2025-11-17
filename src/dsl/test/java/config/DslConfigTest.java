package config;

/**
 * Unit Tests for DslConfig
 *
 * Tests configuration loading, precedence, and validation.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import org.junit.*;
import static org.junit.Assert.*;

import java.util.*;

public class DslConfigTest {

    private DslConfig config;

    @Before
    public void setUp() {
        config = DslConfig.getInstance();
    }

    @Test
    public void testGetDefaultValues() {
        // Test that defaults are loaded
        assertEquals("300", config.getString(DslConfig.PYTHON_TIMEOUT_SECONDS));
        assertEquals("python3", config.getString(DslConfig.PYTHON_COMMAND));
        assertEquals("60", config.getString(DslConfig.SCHEDULER_TIMEOUT_SECONDS));
    }

    @Test
    public void testGetInt() {
        int timeout = config.getInt(DslConfig.PYTHON_TIMEOUT_SECONDS);
        assertEquals(300, timeout);
    }

    @Test
    public void testGetIntWithDefault() {
        int value = config.getInt("nonexistent.key", 42);
        assertEquals(42, value);
    }

    @Test(expected = IllegalArgumentException.class)
    public void testGetIntMissingKey() {
        config.getInt("nonexistent.key");
    }

    @Test
    public void testGetBoolean() {
        boolean enabled = config.getBoolean(DslConfig.PYTHON_ENABLED);
        assertTrue(enabled);
    }

    @Test
    public void testGetBooleanWithDefault() {
        boolean value = config.getBoolean("nonexistent.key", true);
        assertTrue(value);
    }

    @Test
    public void testSetValue() {
        config.set("test.key", "test.value");
        assertEquals("test.value", config.getString("test.key"));
        assertEquals("programmatic", config.getSource("test.key"));
    }

    @Test
    public void testHasKey() {
        assertTrue(config.has(DslConfig.PYTHON_TIMEOUT_SECONDS));
        assertFalse(config.has("nonexistent.key"));
    }

    @Test
    public void testGetKeys() {
        Set<String> keys = config.getKeys();
        assertTrue(keys.contains(DslConfig.PYTHON_TIMEOUT_SECONDS));
        assertTrue(keys.contains(DslConfig.PYTHON_COMMAND));
        assertTrue(keys.contains(DslConfig.SCHEDULER_TIMEOUT_SECONDS));
    }

    @Test
    public void testGetSource() {
        String source = config.getSource(DslConfig.PYTHON_TIMEOUT_SECONDS);
        assertNotNull(source);
        // Source should be one of: default, classpath, system, user, system-property, environment
    }

    @Test
    public void testGetAll() {
        Properties props = config.getAll();
        assertNotNull(props);
        assertTrue(props.size() > 0);
        assertTrue(props.containsKey(DslConfig.PYTHON_TIMEOUT_SECONDS));
    }

    @Test
    public void testValidateValidConfig() {
        List<String> errors = config.validate();
        assertTrue("Valid config should have no errors: " + errors, errors.isEmpty());
    }

    @Test
    public void testValidateInvalidTimeout() {
        config.set(DslConfig.PYTHON_TIMEOUT_SECONDS, "0");
        List<String> errors = config.validate();
        assertFalse("Should have validation error for zero timeout", errors.isEmpty());
        assertTrue("Error should mention timeout", errors.get(0).contains("timeout"));
    }

    @Test
    public void testValidateInvalidMaxNodes() {
        config.set(DslConfig.JOB_MAX_NODES, "-1");
        List<String> errors = config.validate();
        assertFalse("Should have validation error for negative max nodes", errors.isEmpty());
    }

    @Test
    public void testEnvironmentVariablePrecedence() {
        // Note: This test demonstrates environment variable usage
        // Actual env vars would need to be set before JVM starts
        String envValue = System.getenv("POMPP_PYTHON_TIMEOUT_SECONDS");
        if (envValue != null) {
            assertEquals(envValue, config.getString(DslConfig.PYTHON_TIMEOUT_SECONDS));
            assertTrue(config.getSource(DslConfig.PYTHON_TIMEOUT_SECONDS).contains("environment"));
        }
    }

    @Test
    public void testSystemPropertyPrecedence() {
        // Set a system property
        String key = "pompp." + DslConfig.PYTHON_COMMAND;
        System.setProperty(key, "python3.9");

        // Reload config to pick up system property
        config.reload();

        assertEquals("python3.9", config.getString(DslConfig.PYTHON_COMMAND));

        // Clean up
        System.clearProperty(key);
        config.reload();
    }

    @Test
    public void testReload() {
        // Set a programmatic value
        config.set("test.reload", "before");
        assertEquals("before", config.getString("test.reload"));

        // Reload should clear programmatic values
        config.reload();

        // After reload, programmatic value should be gone
        assertNull(config.getString("test.reload"));
    }

    @Test
    public void testPrintConfig() {
        // Should not throw exception
        config.printConfig(System.out);
    }

    @Test
    public void testAllConfigKeys() {
        // Verify all expected keys are present
        assertTrue(config.has(DslConfig.PYTHON_TIMEOUT_SECONDS));
        assertTrue(config.has(DslConfig.PYTHON_COMMAND));
        assertTrue(config.has(DslConfig.PYTHON_ENABLED));
        assertTrue(config.has(DslConfig.SCHEDULER_TIMEOUT_SECONDS));
        assertTrue(config.has(DslConfig.JOB_MAX_NODES));
        assertTrue(config.has(DslConfig.JOB_MAX_THREADS));
        assertTrue(config.has(DslConfig.OUTPUT_MAX_SIZE_MB));
        assertTrue(config.has(DslConfig.METRICS_ENABLED));
        assertTrue(config.has(DslConfig.METRICS_PORT));
        assertTrue(config.has(DslConfig.METRICS_FORMAT));
        assertTrue(config.has(DslConfig.LOG_LEVEL));
        assertTrue(config.has(DslConfig.LOG_DIR));
        assertTrue(config.has(DslConfig.CACHE_ENABLED));
        assertTrue(config.has(DslConfig.CACHE_SIZE));
    }

    @Test
    public void testTypedGetters() {
        // Test int getter
        int timeout = config.getInt(DslConfig.PYTHON_TIMEOUT_SECONDS);
        assertTrue(timeout > 0);

        // Test boolean getter
        boolean enabled = config.getBoolean(DslConfig.PYTHON_ENABLED);
        assertEquals(true, enabled);

        // Test string getter
        String command = config.getString(DslConfig.PYTHON_COMMAND);
        assertNotNull(command);
    }

    @Test
    public void testInvalidIntegerHandling() {
        config.set("test.invalid.int", "not-a-number");

        // Should return default value and log warning
        int value = config.getInt("test.invalid.int", 999);
        assertEquals(999, value);
    }

    @Test
    public void testConfigurationForDevelopment() {
        // Simulate development configuration
        config.set(DslConfig.LOG_LEVEL, "FINE");
        config.set(DslConfig.METRICS_ENABLED, "false");
        config.set(DslConfig.PYTHON_ENABLED, "true");

        assertEquals("FINE", config.getString(DslConfig.LOG_LEVEL));
        assertFalse(config.getBoolean(DslConfig.METRICS_ENABLED));
        assertTrue(config.getBoolean(DslConfig.PYTHON_ENABLED));

        List<String> errors = config.validate();
        assertTrue("Development config should be valid", errors.isEmpty());
    }

    @Test
    public void testConfigurationForProduction() {
        // Simulate production configuration
        config.set(DslConfig.LOG_LEVEL, "WARNING");
        config.set(DslConfig.METRICS_ENABLED, "true");
        config.set(DslConfig.METRICS_PORT, "9090");
        config.set(DslConfig.PYTHON_TIMEOUT_SECONDS, "600");
        config.set(DslConfig.OUTPUT_MAX_SIZE_MB, "50");

        assertEquals("WARNING", config.getString(DslConfig.LOG_LEVEL));
        assertTrue(config.getBoolean(DslConfig.METRICS_ENABLED));
        assertEquals(9090, config.getInt(DslConfig.METRICS_PORT));
        assertEquals(600, config.getInt(DslConfig.PYTHON_TIMEOUT_SECONDS));

        List<String> errors = config.validate();
        assertTrue("Production config should be valid", errors.isEmpty());
    }

    @Test
    public void testMetricsPortValidation() {
        // Valid port
        config.set(DslConfig.METRICS_ENABLED, "true");
        config.set(DslConfig.METRICS_PORT, "9090");
        List<String> errors = config.validate();
        assertTrue(errors.isEmpty());

        // Invalid port (too low)
        config.set(DslConfig.METRICS_PORT, "80");
        errors = config.validate();
        assertFalse(errors.isEmpty());

        // Invalid port (too high)
        config.set(DslConfig.METRICS_PORT, "70000");
        errors = config.validate();
        assertFalse(errors.isEmpty());

        // Disabled metrics should not validate port
        config.set(DslConfig.METRICS_ENABLED, "false");
        config.set(DslConfig.METRICS_PORT, "invalid");
        errors = config.validate();
        // Should have no port validation error since metrics are disabled
        boolean hasPortError = false;
        for (String error : errors) {
            if (error.contains("port")) {
                hasPortError = true;
            }
        }
        assertFalse("Should not validate port when metrics disabled", hasPortError);
    }
}
