package loadtest;

/**
 * Load Testing Framework for POMPP DSL v2.0
 *
 * Tests framework performance under concurrent load.
 * Validates thread safety and identifies performance bottlenecks.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import interpreter.*;
import bridge.PythonBridge;
import metrics.MetricsCollector;

import org.junit.*;
import static org.junit.Assert.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public class LoadTest {

    private static final int NUM_THREADS = 10;
    private static final int OPERATIONS_PER_THREAD = 100;
    private MetricsCollector metrics;

    @Before
    public void setUp() {
        metrics = MetricsCollector.getInstance();
        metrics.reset();
    }

    @Test
    public void testConcurrentVariableOperations() throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(NUM_THREADS);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(NUM_THREADS);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger errorCount = new AtomicInteger(0);

        for (int t = 0; t < NUM_THREADS; t++) {
            final int threadId = t;
            executor.submit(() -> {
                try {
                    startLatch.await(); // Wait for all threads to be ready

                    VariableStore store = new VariableStore();
                    for (int i = 0; i < OPERATIONS_PER_THREAD; i++) {
                        String varName = "var_" + threadId + "_" + i;
                        store.setVariable(varName, i);
                        int value = (int) store.getValue(varName);
                        assertEquals(i, value);
                    }
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    errorCount.incrementAndGet();
                    System.err.println("Thread " + threadId + " error: " + e.getMessage());
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        long startTime = System.currentTimeMillis();
        startLatch.countDown(); // Start all threads
        assertTrue("Load test timed out", doneLatch.await(60, TimeUnit.SECONDS));
        long endTime = System.currentTimeMillis();

        assertEquals("All threads should succeed", NUM_THREADS, successCount.get());
        assertEquals("No errors should occur", 0, errorCount.get());

        System.out.println("Concurrent Variable Operations:");
        System.out.println("  Threads: " + NUM_THREADS);
        System.out.println("  Operations per thread: " + OPERATIONS_PER_THREAD);
        System.out.println("  Total operations: " + (NUM_THREADS * OPERATIONS_PER_THREAD));
        System.out.println("  Duration: " + (endTime - startTime) + "ms");
        System.out.println("  Throughput: " + ((NUM_THREADS * OPERATIONS_PER_THREAD * 1000.0) / (endTime - startTime)) + " ops/sec");

        executor.shutdown();
    }

    @Test
    public void testConcurrentInterpreterOperations() throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(NUM_THREADS);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(NUM_THREADS);
        AtomicInteger successCount = new AtomicInteger(0);

        for (int t = 0; t < NUM_THREADS; t++) {
            final int threadId = t;
            executor.submit(() -> {
                try {
                    startLatch.await();

                    Interpreter interpreter = new Interpreter();
                    for (int i = 0; i < OPERATIONS_PER_THREAD; i++) {
                        // Create objects
                        interpreter.executeCreate("JOB", "job_" + threadId + "_" + i);

                        // Set properties
                        interpreter.executeSet("job_" + threadId + "_" + i, "NUM_NODES", 4);
                        interpreter.executeSet("job_" + threadId + "_" + i, "WALLTIME", "01:00:00");

                        // Get properties
                        Object nodes = interpreter.executeGet("job_" + threadId + "_" + i, "NUM_NODES");
                        assertEquals(4, nodes);

                        // Delete objects
                        interpreter.executeDelete("job_" + threadId + "_" + i);
                    }
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    System.err.println("Thread " + threadId + " error: " + e.getMessage());
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        long startTime = System.currentTimeMillis();
        startLatch.countDown();
        assertTrue("Load test timed out", doneLatch.await(60, TimeUnit.SECONDS));
        long endTime = System.currentTimeMillis();

        assertEquals("All threads should succeed", NUM_THREADS, successCount.get());

        System.out.println("\nConcurrent Interpreter Operations:");
        System.out.println("  Threads: " + NUM_THREADS);
        System.out.println("  Operations per thread: " + (OPERATIONS_PER_THREAD * 4)); // create, set*2, get, delete
        System.out.println("  Duration: " + (endTime - startTime) + "ms");

        executor.shutdown();
    }

    @Test
    public void testConcurrentExpressionEvaluation() throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(NUM_THREADS);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(NUM_THREADS);
        AtomicInteger successCount = new AtomicInteger(0);

        for (int t = 0; t < NUM_THREADS; t++) {
            final int threadId = t;
            executor.submit(() -> {
                try {
                    startLatch.await();

                    VariableStore store = new VariableStore();
                    ExpressionEvaluator evaluator = new ExpressionEvaluator(store);

                    for (int i = 0; i < OPERATIONS_PER_THREAD; i++) {
                        // Arithmetic
                        Object result = evaluator.evaluateArithmetic(10 + i, "+", 5);
                        assertEquals((double)(15 + i), result);

                        // Relational
                        boolean cmp = evaluator.evaluateRelational(i, "<", 50);
                        assertEquals(i < 50, cmp);

                        // Logical
                        boolean logical = evaluator.evaluateLogical(true, "&&", i % 2 == 0);
                        assertEquals(i % 2 == 0, logical);
                    }
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    System.err.println("Thread " + threadId + " error: " + e.getMessage());
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        long startTime = System.currentTimeMillis();
        startLatch.countDown();
        assertTrue("Load test timed out", doneLatch.await(60, TimeUnit.SECONDS));
        long endTime = System.currentTimeMillis();

        assertEquals("All threads should succeed", NUM_THREADS, successCount.get());

        System.out.println("\nConcurrent Expression Evaluation:");
        System.out.println("  Threads: " + NUM_THREADS);
        System.out.println("  Evaluations per thread: " + (OPERATIONS_PER_THREAD * 3));
        System.out.println("  Total evaluations: " + (NUM_THREADS * OPERATIONS_PER_THREAD * 3));
        System.out.println("  Duration: " + (endTime - startTime) + "ms");
        System.out.println("  Throughput: " + ((NUM_THREADS * OPERATIONS_PER_THREAD * 3 * 1000.0) / (endTime - startTime)) + " eval/sec");

        executor.shutdown();
    }

    @Test
    public void testMemoryUsageUnderLoad() throws InterruptedException {
        Runtime runtime = Runtime.getRuntime();
        System.gc(); // Suggest garbage collection
        Thread.sleep(100);

        long memBefore = runtime.totalMemory() - runtime.freeMemory();

        ExecutorService executor = Executors.newFixedThreadPool(NUM_THREADS);
        CountDownLatch doneLatch = new CountDownLatch(NUM_THREADS);

        for (int t = 0; t < NUM_THREADS; t++) {
            executor.submit(() -> {
                try {
                    Interpreter interpreter = new Interpreter();
                    VariableStore store = interpreter.getVariables();

                    for (int i = 0; i < 1000; i++) {
                        store.pushScope();
                        for (int j = 0; j < 10; j++) {
                            store.setVariable("var_" + j, "value_" + j);
                        }
                        store.popScope();
                    }
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        doneLatch.await(60, TimeUnit.SECONDS);
        executor.shutdown();

        System.gc();
        Thread.sleep(100);

        long memAfter = runtime.totalMemory() - runtime.freeMemory();
        long memUsed = memAfter - memBefore;

        System.out.println("\nMemory Usage Under Load:");
        System.out.println("  Memory before: " + (memBefore / 1024 / 1024) + " MB");
        System.out.println("  Memory after: " + (memAfter / 1024 / 1024) + " MB");
        System.out.println("  Memory used: " + (memUsed / 1024 / 1024) + " MB");

        // Memory usage should be reasonable (less than 100MB for this test)
        assertTrue("Memory usage too high: " + (memUsed / 1024 / 1024) + " MB",
                   memUsed < 100 * 1024 * 1024);
    }

    @Test
    public void testThreadSafetyWithSharedVariableStore() throws InterruptedException {
        VariableStore sharedStore = new VariableStore();
        ExecutorService executor = Executors.newFixedThreadPool(NUM_THREADS);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(NUM_THREADS);
        AtomicInteger successCount = new AtomicInteger(0);

        for (int t = 0; t < NUM_THREADS; t++) {
            final int threadId = t;
            executor.submit(() -> {
                try {
                    startLatch.await();

                    for (int i = 0; i < OPERATIONS_PER_THREAD; i++) {
                        String varName = "shared_" + threadId + "_" + i;
                        sharedStore.setVariable(varName, threadId * 1000 + i);
                        Object value = sharedStore.getValue(varName);
                        assertEquals(threadId * 1000 + i, value);
                    }
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    System.err.println("Thread " + threadId + " error: " + e.getMessage());
                    e.printStackTrace();
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        startLatch.countDown();
        assertTrue("Load test timed out", doneLatch.await(60, TimeUnit.SECONDS));

        assertEquals("All threads should succeed", NUM_THREADS, successCount.get());

        // Verify all variables are present
        Map<String, Variable> allVars = sharedStore.getAllVariables();
        assertEquals("All variables should be present",
                     NUM_THREADS * OPERATIONS_PER_THREAD, allVars.size());

        System.out.println("\nThread Safety with Shared VariableStore:");
        System.out.println("  Threads: " + NUM_THREADS);
        System.out.println("  Operations per thread: " + OPERATIONS_PER_THREAD);
        System.out.println("  Final variable count: " + allVars.size());
        System.out.println("  Success: All threads completed without errors");

        executor.shutdown();
    }

    @Test
    public void testMetricsCollection() throws InterruptedException {
        ExecutorService executor = Executors.newFixedThreadPool(NUM_THREADS);
        CountDownLatch doneLatch = new CountDownLatch(NUM_THREADS);

        for (int t = 0; t < NUM_THREADS; t++) {
            executor.submit(() -> {
                try {
                    for (int i = 0; i < OPERATIONS_PER_THREAD; i++) {
                        metrics.incrementVariableOperations();
                        metrics.incrementExpressionEvaluations();
                        metrics.recordExpressionEvalTime(10 + i);
                    }
                } finally {
                    doneLatch.countDown();
                }
            });
        }

        doneLatch.await(60, TimeUnit.SECONDS);
        executor.shutdown();

        System.out.println("\nMetrics Collection Test:");
        System.out.println(metrics.exportJsonFormat());

        // Verify metrics are collected correctly
        String json = metrics.exportJsonFormat();
        assertTrue("Metrics should contain variable operations", json.contains("variable_operations"));
        assertTrue("Metrics should contain expression evaluations", json.contains("expression_evaluations"));
    }
}
