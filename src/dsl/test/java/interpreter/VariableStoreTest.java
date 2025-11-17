package interpreter;

/**
 * Unit tests for VariableStore
 *
 * Tests thread-safe variable storage and retrieval with scoping support.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import org.junit.*;
import static org.junit.Assert.*;

import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class VariableStoreTest {

    private VariableStore store;

    @Before
    public void setUp() {
        store = new VariableStore();
    }

    @Test
    public void testBasicVariableSetAndGet() {
        store.setVariable("x", 42);
        assertEquals(42, store.getValue("x"));
    }

    @Test
    public void testVariableWithDollarPrefix() {
        store.setVariable("$y", 100);
        assertEquals(100, store.getValue("y"));
        assertEquals(100, store.getValue("$y"));
    }

    @Test
    public void testVariableUpdate() {
        store.setVariable("z", 10);
        store.updateVariable("z", 20);
        assertEquals(20, store.getValue("z"));
    }

    @Test
    public void testScopePushPop() {
        store.setVariable("global", 1);
        assertEquals(1, store.getScopeDepth());

        store.pushScope();
        assertEquals(2, store.getScopeDepth());
        store.setVariable("local", 2);

        assertEquals(1, store.getValue("global"));
        assertEquals(2, store.getValue("local"));

        store.popScope();
        assertEquals(1, store.getScopeDepth());
        assertEquals(1, store.getValue("global"));

        try {
            store.getValue("local");
            fail("Should throw exception for undefined variable");
        } catch (RuntimeException e) {
            assertTrue(e.getMessage().contains("Undefined variable"));
        }
    }

    @Test(expected = RuntimeException.class)
    public void testCannotPopGlobalScope() {
        store.popScope();
    }

    @Test(expected = RuntimeException.class)
    public void testUndefinedVariable() {
        store.getValue("undefined");
    }

    @Test
    public void testHasVariable() {
        store.setVariable("exists", 1);
        assertTrue(store.hasVariable("exists"));
        assertTrue(store.hasVariable("$exists"));
        assertFalse(store.hasVariable("notExists"));
    }

    @Test
    public void testNullVariableName() {
        try {
            store.setVariable(null, 42);
            fail("Should throw exception for null variable name");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("cannot be null or empty"));
        }
    }

    @Test
    public void testEmptyVariableName() {
        try {
            store.setVariable("", 42);
            fail("Should throw exception for empty variable name");
        } catch (IllegalArgumentException e) {
            assertTrue(e.getMessage().contains("cannot be null or empty"));
        }
    }

    @Test
    public void testClear() {
        store.setVariable("x", 1);
        store.setVariable("y", 2);
        store.clear();
        assertEquals(1, store.getScopeDepth());
        assertFalse(store.hasVariable("x"));
        assertFalse(store.hasVariable("y"));
    }

    @Test
    public void testGetAllVariables() {
        store.setVariable("a", 1);
        store.pushScope();
        store.setVariable("b", 2);

        Map<String, Variable> all = store.getAllVariables();
        assertTrue(all.containsKey("a"));
        assertTrue(all.containsKey("b"));
        assertEquals(2, all.size());
    }

    @Test
    public void testThreadSafety() throws InterruptedException {
        final int NUM_THREADS = 10;
        final int OPERATIONS_PER_THREAD = 100;
        final CountDownLatch latch = new CountDownLatch(NUM_THREADS);
        final AtomicInteger successCount = new AtomicInteger(0);

        ExecutorService executor = Executors.newFixedThreadPool(NUM_THREADS);

        for (int t = 0; t < NUM_THREADS; t++) {
            final int threadId = t;
            executor.submit(() -> {
                try {
                    for (int i = 0; i < OPERATIONS_PER_THREAD; i++) {
                        String varName = "var_" + threadId + "_" + i;
                        store.setVariable(varName, i);
                        int value = (int) store.getValue(varName);
                        assertEquals(i, value);
                    }
                    successCount.incrementAndGet();
                } catch (Exception e) {
                    System.err.println("Thread " + threadId + " failed: " + e.getMessage());
                } finally {
                    latch.countDown();
                }
            });
        }

        assertTrue("Thread safety test timed out",
                   latch.await(30, TimeUnit.SECONDS));
        assertEquals("All threads should complete successfully",
                     NUM_THREADS, successCount.get());

        executor.shutdown();
    }

    @Test
    public void testNestedScopes() {
        store.setVariable("level0", 0);

        store.pushScope();
        store.setVariable("level1", 1);
        assertEquals(0, store.getValue("level0"));

        store.pushScope();
        store.setVariable("level2", 2);
        assertEquals(0, store.getValue("level0"));
        assertEquals(1, store.getValue("level1"));
        assertEquals(2, store.getValue("level2"));

        store.popScope();
        assertEquals(1, store.getValue("level1"));

        store.popScope();
        assertEquals(0, store.getValue("level0"));
    }

    @Test
    public void testVariableShadowing() {
        store.setVariable("x", 1);
        assertEquals(1, store.getValue("x"));

        store.pushScope();
        store.setVariable("x", 2);  // Shadows outer x
        assertEquals(2, store.getValue("x"));

        store.popScope();
        assertEquals(1, store.getValue("x"));  // Back to original
    }
}
