package logging;

/**
 * Unit Tests for StructuredLogger
 *
 * Tests structured logging functionality including context management
 * and field formatting.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import org.junit.*;
import static org.junit.Assert.*;

import java.io.*;
import java.util.*;
import java.util.logging.*;

public class StructuredLoggerTest {

    private StructuredLogger logger;
    private ByteArrayOutputStream logOutput;
    private Handler testHandler;

    @Before
    public void setUp() {
        // Create logger
        logger = StructuredLogger.getLogger(StructuredLoggerTest.class);

        // Set up log capture
        logOutput = new ByteArrayOutputStream();
        testHandler = new StreamHandler(logOutput, new SimpleFormatter());
        testHandler.setLevel(Level.ALL);

        Logger underlyingLogger = logger.getUnderlyingLogger();
        underlyingLogger.setLevel(Level.ALL);
        underlyingLogger.addHandler(testHandler);
        underlyingLogger.setUseParentHandlers(false);

        // Clear any existing context
        logger.clearContext();
    }

    @After
    public void tearDown() {
        logger.clearContext();
        if (testHandler != null) {
            testHandler.close();
        }
    }

    private String getLogOutput() {
        testHandler.flush();
        return logOutput.toString();
    }

    @Test
    public void testBasicLogging() {
        logger.info("Test message");
        testHandler.flush();

        String output = getLogOutput();
        assertTrue("Log output should contain message", output.contains("Test message"));
    }

    @Test
    public void testStructuredFields() {
        Map<String, Object> fields = new HashMap<>();
        fields.put("jobName", "test_job");
        fields.put("scheduler", "SLURM");
        fields.put("nodes", 4);

        logger.info("Job submitted", fields);
        testHandler.flush();

        String output = getLogOutput();
        assertTrue("Log should contain job name", output.contains("jobName=\"test_job\""));
        assertTrue("Log should contain scheduler", output.contains("scheduler=\"SLURM\""));
        assertTrue("Log should contain nodes", output.contains("nodes=4"));
    }

    @Test
    public void testFieldsHelper() {
        Map<String, Object> fields = StructuredLogger.fields(
            "key1", "value1",
            "key2", 42,
            "key3", true
        );

        assertEquals(3, fields.size());
        assertEquals("value1", fields.get("key1"));
        assertEquals(42, fields.get("key2"));
        assertEquals(true, fields.get("key3"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void testFieldsHelperOddArguments() {
        StructuredLogger.fields("key1", "value1", "key2");
    }

    @Test
    public void testThreadLocalContext() {
        logger.addContext("requestId", "REQ-123");
        logger.addContext("user", "testuser");

        logger.info("Operation started");
        testHandler.flush();

        String output = getLogOutput();
        assertTrue("Log should contain request ID from context",
                   output.contains("requestId=REQ-123"));
        assertTrue("Log should contain user from context",
                   output.contains("user=testuser"));
    }

    @Test
    public void testContextAndFields() {
        logger.addContext("sessionId", "SESS-456");

        Map<String, Object> fields = new HashMap<>();
        fields.put("action", "login");
        fields.put("success", true);

        logger.info("User action", fields);
        testHandler.flush();

        String output = getLogOutput();
        assertTrue("Log should contain session from context",
                   output.contains("sessionId=SESS-456"));
        assertTrue("Log should contain action field",
                   output.contains("action=\"login\""));
        assertTrue("Log should contain success field",
                   output.contains("success=true"));
    }

    @Test
    public void testClearContext() {
        logger.addContext("key1", "value1");
        logger.addContext("key2", "value2");

        logger.clearContext();
        logger.info("After clear");
        testHandler.flush();

        String output = getLogOutput();
        assertFalse("Log should not contain cleared context",
                    output.contains("key1="));
        assertFalse("Log should not contain cleared context",
                    output.contains("key2="));
    }

    @Test
    public void testRemoveContext() {
        logger.addContext("key1", "value1");
        logger.addContext("key2", "value2");

        logger.removeContext("key1");
        logger.info("After remove");
        testHandler.flush();

        String output = getLogOutput();
        assertFalse("Log should not contain removed context",
                    output.contains("key1="));
        assertTrue("Log should still contain other context",
                   output.contains("key2=value2"));
    }

    @Test
    public void testDifferentLevels() {
        logger.info("Info message");
        logger.warning("Warning message");
        logger.severe("Severe message");
        logger.debug("Debug message");
        testHandler.flush();

        String output = getLogOutput();
        assertTrue(output.contains("Info message"));
        assertTrue(output.contains("Warning message"));
        assertTrue(output.contains("Severe message"));
        assertTrue(output.contains("Debug message"));
    }

    @Test
    public void testExceptionLogging() {
        Exception testException = new RuntimeException("Test error");

        logger.severe("Operation failed", testException);
        testHandler.flush();

        String output = getLogOutput();
        assertTrue("Log should contain message", output.contains("Operation failed"));
        assertTrue("Log should contain exception", output.contains("Test error"));
    }

    @Test
    public void testExceptionWithFields() {
        Exception testException = new RuntimeException("Test error");
        Map<String, Object> fields = StructuredLogger.fields(
            "operation", "data_processing",
            "recordId", 12345
        );

        logger.severe("Operation failed", testException, fields);
        testHandler.flush();

        String output = getLogOutput();
        assertTrue("Log should contain message", output.contains("Operation failed"));
        assertTrue("Log should contain operation field",
                   output.contains("operation=\"data_processing\""));
        assertTrue("Log should contain record ID", output.contains("recordId=12345"));
    }

    @Test
    public void testNullValue() {
        Map<String, Object> fields = new HashMap<>();
        fields.put("nullField", null);

        logger.info("Test null", fields);
        testHandler.flush();

        String output = getLogOutput();
        assertTrue("Log should handle null value", output.contains("nullField=null"));
    }

    @Test
    public void testCollectionFormatting() {
        List<String> items = Arrays.asList("a", "b", "c");
        Map<String, Object> fields = new HashMap<>();
        fields.put("items", items);

        logger.info("Test collection", fields);
        testHandler.flush();

        String output = getLogOutput();
        assertTrue("Log should format collection with size",
                   output.contains("items=[3 items]"));
    }

    @Test
    public void testMapFormatting() {
        Map<String, String> data = new HashMap<>();
        data.put("key1", "value1");
        data.put("key2", "value2");

        Map<String, Object> fields = new HashMap<>();
        fields.put("config", data);

        logger.info("Test map", fields);
        testHandler.flush();

        String output = getLogOutput();
        assertTrue("Log should format map with size",
                   output.contains("config={2 entries}"));
    }

    @Test
    public void testContextIsolationBetweenThreads() throws InterruptedException {
        final List<String> results = Collections.synchronizedList(new ArrayList<>());

        Thread t1 = new Thread(() -> {
            StructuredLogger threadLogger = StructuredLogger.getLogger("Thread1");
            threadLogger.addContext("threadId", "T1");

            // Simulate some work
            try { Thread.sleep(50); } catch (InterruptedException e) {}

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Handler h = new StreamHandler(out, new SimpleFormatter());
            h.setLevel(Level.ALL);
            Logger ul = threadLogger.getUnderlyingLogger();
            ul.setLevel(Level.ALL);
            ul.addHandler(h);
            ul.setUseParentHandlers(false);

            threadLogger.info("Thread 1 message");
            h.flush();
            results.add(out.toString());
        });

        Thread t2 = new Thread(() -> {
            StructuredLogger threadLogger = StructuredLogger.getLogger("Thread2");
            threadLogger.addContext("threadId", "T2");

            // Simulate some work
            try { Thread.sleep(50); } catch (InterruptedException e) {}

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Handler h = new StreamHandler(out, new SimpleFormatter());
            h.setLevel(Level.ALL);
            Logger ul = threadLogger.getUnderlyingLogger();
            ul.setLevel(Level.ALL);
            ul.addHandler(h);
            ul.setUseParentHandlers(false);

            threadLogger.info("Thread 2 message");
            h.flush();
            results.add(out.toString());
        });

        t1.start();
        t2.start();
        t1.join();
        t2.join();

        assertEquals("Should have 2 log outputs", 2, results.size());

        // Each thread should only see its own context
        boolean foundT1 = false;
        boolean foundT2 = false;

        for (String result : results) {
            if (result.contains("threadId=T1") && result.contains("Thread 1 message")) {
                foundT1 = true;
                assertFalse("T1 log should not contain T2 context", result.contains("T2"));
            }
            if (result.contains("threadId=T2") && result.contains("Thread 2 message")) {
                foundT2 = true;
                assertFalse("T2 log should not contain T1 context", result.contains("T1"));
            }
        }

        assertTrue("Should find T1 log output", foundT1);
        assertTrue("Should find T2 log output", foundT2);
    }

    @Test
    public void testIsLoggable() {
        Logger underlyingLogger = logger.getUnderlyingLogger();
        underlyingLogger.setLevel(Level.WARNING);

        assertFalse("INFO should not be loggable when level is WARNING",
                    logger.isLoggable(Level.INFO));
        assertTrue("WARNING should be loggable when level is WARNING",
                   logger.isLoggable(Level.WARNING));
        assertTrue("SEVERE should be loggable when level is WARNING",
                   logger.isLoggable(Level.SEVERE));
    }

    @Test
    public void testChainedContextAdding() {
        logger.addContext("key1", "value1")
              .addContext("key2", "value2")
              .addContext("key3", "value3");

        logger.info("Chained context");
        testHandler.flush();

        String output = getLogOutput();
        assertTrue(output.contains("key1=value1"));
        assertTrue(output.contains("key2=value2"));
        assertTrue(output.contains("key3=value3"));
    }
}
