package interpreter;

/**
 * Comprehensive unit tests for Interpreter
 *
 * Tests DSL execution, object management, job submission, and error handling.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import org.junit.*;
import static org.junit.Assert.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class InterpreterTest {

    private Interpreter interpreter;
    private ByteArrayOutputStream outContent;
    private ByteArrayOutputStream errContent;
    private PrintStream originalOut;
    private PrintStream originalErr;

    @Before
    public void setUp() {
        interpreter = new Interpreter();

        // Capture stdout and stderr
        outContent = new ByteArrayOutputStream();
        errContent = new ByteArrayOutputStream();
        originalOut = System.out;
        originalErr = System.err;
        System.setOut(new PrintStream(outContent));
        System.setErr(new PrintStream(errContent));
    }

    @After
    public void tearDown() {
        // Restore stdout and stderr
        System.setOut(originalOut);
        System.setErr(originalErr);

        // Clean up any created files
        try {
            Files.deleteIfExists(Paths.get("testjob_submit.sh"));
            Files.deleteIfExists(Paths.get("test_job_submit.sh"));
        } catch (IOException e) {
            // Ignore cleanup errors
        }
    }

    @Test
    public void testExecutePrint() {
        interpreter.executePrint("Hello World");
        assertEquals("Hello World", outContent.toString());
    }

    @Test
    public void testExecutePrintWithEscapeSequences() {
        interpreter.executePrint("Line1\\nLine2\\tTabbed");
        assertTrue(outContent.toString().contains("Line1\nLine2\tTabbed"));
    }

    @Test
    public void testVariableAssignment() {
        interpreter.executeAssignment("$x", 42);
        assertEquals(42, interpreter.getVariables().getValue("x"));
    }

    @Test
    public void testVariableAssignmentWithoutDollarSign() {
        interpreter.executeAssignment("y", 100);
        assertEquals(100, interpreter.getVariables().getValue("y"));
    }

    @Test
    public void testExecuteCreate() {
        interpreter.executeCreate("JOB", "myjob");
        assertTrue(interpreter.getObjects().containsKey("myjob"));

        @SuppressWarnings("unchecked")
        Map<String, Object> obj = (Map<String, Object>) interpreter.getObjects().get("myjob");
        assertEquals("JOB", obj.get("type"));
        assertEquals("myjob", obj.get("name"));
    }

    @Test
    public void testExecuteSet() {
        interpreter.executeCreate("JOB", "job1");
        interpreter.executeSet("job1", "NUM_NODES", 4);

        Object value = interpreter.executeGet("job1", "NUM_NODES");
        assertEquals(4, value);
    }

    @Test(expected = RuntimeException.class)
    public void testExecuteSetOnNonexistentObject() {
        interpreter.executeSet("nonexistent", "PROP", "value");
    }

    @Test
    public void testExecuteGet() {
        interpreter.executeCreate("MACHINE", "cluster");
        interpreter.executeSet("cluster", "CORES", 16);

        Object value = interpreter.executeGet("cluster", "CORES");
        assertEquals(16, value);
    }

    @Test
    public void testExecuteGetAll() {
        interpreter.executeCreate("JOB", "job1");
        interpreter.executeSet("job1", "PROP1", "value1");
        interpreter.executeSet("job1", "PROP2", "value2");

        @SuppressWarnings("unchecked")
        Map<String, Object> props = (Map<String, Object>) interpreter.executeGet("job1", "ALL");
        assertEquals(2, props.size());
        assertEquals("value1", props.get("PROP1"));
        assertEquals("value2", props.get("PROP2"));
    }

    @Test
    public void testExecuteList() {
        interpreter.executeCreate("JOB", "job1");
        interpreter.executeCreate("MACHINE", "machine1");
        interpreter.executeCreate("JOB", "job2");

        interpreter.executeList("ALL");
        String output = outContent.toString();
        assertTrue(output.contains("job1"));
        assertTrue(output.contains("machine1"));
        assertTrue(output.contains("job2"));
    }

    @Test
    public void testExecuteListByType() {
        interpreter.executeCreate("JOB", "job1");
        interpreter.executeCreate("MACHINE", "machine1");
        interpreter.executeCreate("JOB", "job2");

        outContent.reset();
        interpreter.executeList("JOB");
        String output = outContent.toString();
        assertTrue(output.contains("job1"));
        assertTrue(output.contains("job2"));
        assertFalse(output.contains("machine1"));
    }

    @Test
    public void testExecuteDelete() {
        interpreter.executeCreate("JOB", "tempjob");
        assertTrue(interpreter.getObjects().containsKey("tempjob"));

        interpreter.executeDelete("tempjob");
        assertFalse(interpreter.getObjects().containsKey("tempjob"));
    }

    @Test
    public void testExecuteDeleteNonexistent() {
        interpreter.executeDelete("nonexistent");
        String output = errContent.toString();
        assertTrue(output.contains("not found"));
    }

    @Test
    public void testExecuteLoop() {
        final int[] counter = {0};
        interpreter.executeLoop("i", 1, 5, () -> {
            counter[0]++;
        });
        assertEquals(5, counter[0]);
    }

    @Test
    public void testExecuteLoopWithVariableAccess() {
        List<Integer> values = new ArrayList<>();
        interpreter.executeLoop("i", 0, 3, () -> {
            int val = (int) interpreter.getVariables().getValue("i");
            values.add(val);
        });
        assertEquals(Arrays.asList(0, 1, 2, 3), values);
    }

    @Test
    public void testExecuteAggregate() {
        List<Double> data = Arrays.asList(1.0, 2.0, 3.0, 4.0, 5.0);
        interpreter.getVariables().setVariable("data", data);

        interpreter.executeAggregate("data", "MEAN", "result");
        assertEquals(3.0, interpreter.getVariables().getValue("result"));
    }

    @Test
    public void testExecuteAggregateSum() {
        List<Double> data = Arrays.asList(10.0, 20.0, 30.0);
        interpreter.getVariables().setVariable("data", data);

        interpreter.executeAggregate("data", "SUM", "result");
        assertEquals(60.0, interpreter.getVariables().getValue("result"));
    }

    @Test
    public void testExecuteAggregateMin() {
        List<Double> data = Arrays.asList(5.0, 2.0, 8.0, 1.0);
        interpreter.getVariables().setVariable("data", data);

        interpreter.executeAggregate("data", "MIN", "result");
        assertEquals(1.0, interpreter.getVariables().getValue("result"));
    }

    @Test
    public void testExecuteAggregateMax() {
        List<Double> data = Arrays.asList(5.0, 2.0, 8.0, 1.0);
        interpreter.getVariables().setVariable("data", data);

        interpreter.executeAggregate("data", "MAX", "result");
        assertEquals(8.0, interpreter.getVariables().getValue("result"));
    }

    @Test(expected = RuntimeException.class)
    public void testExecuteAggregateOnNonList() {
        interpreter.getVariables().setVariable("notlist", 42);
        interpreter.executeAggregate("notlist", "MEAN", "result");
    }

    @Test(expected = RuntimeException.class)
    public void testExecuteAggregateUnknownFunction() {
        List<Double> data = Arrays.asList(1.0, 2.0);
        interpreter.getVariables().setVariable("data", data);
        interpreter.executeAggregate("data", "UNKNOWN", "result");
    }

    @Test
    public void testDebugMode() {
        assertFalse(interpreter.getEvaluator() == null);
        interpreter.setDebugMode(true);
        interpreter.setDebugMode(false);
        // Just verify no exceptions thrown
    }

    @Test
    public void testDumpState() {
        interpreter.executeCreate("JOB", "testjob");
        interpreter.getVariables().setVariable("x", 42);

        interpreter.dumpState();
        String output = outContent.toString();
        assertTrue(output.contains("Interpreter State"));
        assertTrue(output.contains("testjob"));
    }

    @Test
    public void testJobSubmissionScriptGeneration() throws Exception {
        interpreter.executeCreate("JOB", "testjob");
        interpreter.executeSet("testjob", "NUM_NODES", 2);
        interpreter.executeSet("testjob", "NUM_OF_THREADS", 8);
        interpreter.executeSet("testjob", "WALLTIME", "01:00:00");
        interpreter.executeSet("testjob", "EXEC_PATH", "/bin/echo");
        interpreter.executeSet("testjob", "EXEC_ARGS", "Hello");

        interpreter.executeSubmit("testjob");

        // Verify script was created
        Path scriptPath = Paths.get("testjob_submit.sh");
        assertTrue(Files.exists(scriptPath));

        // Verify script contents
        String content = new String(Files.readAllBytes(scriptPath));
        assertTrue(content.contains("#!/bin/bash"));
        assertTrue(content.contains("SBATCH"));
        assertTrue(content.contains("--nodes=2"));
        assertTrue(content.contains("--ntasks=8"));
    }

    @Test
    public void testCommandInjectionPrevention() {
        interpreter.executeCreate("JOB", "malicious");

        try {
            // This should throw SecurityException
            interpreter.executeSet("malicious", "EXEC_PATH", "; rm -rf /");
            interpreter.executeSubmit("malicious");
            fail("Should have thrown SecurityException for dangerous input");
        } catch (SecurityException e) {
            assertTrue(e.getMessage().contains("dangerous shell characters"));
        } catch (Exception e) {
            // Other exceptions are ok as long as not executed
        }
    }

    @Test
    public void testInputValidation() {
        interpreter.executeCreate("JOB", "invalid");

        try {
            interpreter.executeSet("invalid", "NUM_NODES", -1);
            interpreter.executeSubmit("invalid");
            fail("Should have thrown exception for invalid NUM_NODES");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("NUM_NODES"));
        } catch (Exception e) {
            // Other validation exceptions are ok
        }
    }

    @Test
    public void testMultipleObjectTypes() {
        interpreter.executeCreate("JOB", "job1");
        interpreter.executeCreate("MACHINE", "machine1");
        interpreter.executeCreate("MODEL", "model1");

        assertEquals(3, interpreter.getObjects().size());
        assertTrue(interpreter.getObjects().containsKey("job1"));
        assertTrue(interpreter.getObjects().containsKey("machine1"));
        assertTrue(interpreter.getObjects().containsKey("model1"));
    }

    @Test
    public void testVariableScoping() {
        interpreter.getVariables().setVariable("global", 1);
        interpreter.getVariables().pushScope();
        interpreter.getVariables().setVariable("local", 2);

        assertEquals(1, interpreter.getVariables().getValue("global"));
        assertEquals(2, interpreter.getVariables().getValue("local"));

        interpreter.getVariables().popScope();
        assertEquals(1, interpreter.getVariables().getValue("global"));

        try {
            interpreter.getVariables().getValue("local");
            fail("Should throw exception for undefined variable");
        } catch (RuntimeException e) {
            assertTrue(e.getMessage().contains("Undefined variable"));
        }
    }

    @Test
    public void testGetters() {
        assertNotNull(interpreter.getVariables());
        assertNotNull(interpreter.getEvaluator());
        assertNotNull(interpreter.getObjects());
    }
}
