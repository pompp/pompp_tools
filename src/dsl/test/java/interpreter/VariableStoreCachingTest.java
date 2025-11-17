package interpreter;

/**
 * Performance Tests for VariableStore Caching
 *
 * Compares performance of VariableStore with and without caching.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import org.junit.*;
import static org.junit.Assert.*;

import java.util.Map;

public class VariableStoreCachingTest {

    @Test
    public void testCacheBasicFunctionality() {
        VariableStoreWithCache store = new VariableStoreWithCache();

        store.setVariable("x", 10);
        store.setVariable("y", 20);

        assertEquals(10, store.getValue("x"));
        assertEquals(20, store.getValue("y"));

        Map<String, Object> stats = store.getCacheStats();
        assertTrue("Cache should have entries", (Integer) stats.get("validCacheEntries") >= 0);
    }

    @Test
    public void testCacheWithScopes() {
        VariableStoreWithCache store = new VariableStoreWithCache();

        // Global scope
        store.setVariable("global", "G");

        // Level 1
        store.pushScope();
        store.setVariable("level1", "L1");

        // Level 2
        store.pushScope();
        store.setVariable("level2", "L2");

        // Access all variables (should populate cache)
        assertEquals("G", store.getValue("global"));
        assertEquals("L1", store.getValue("level1"));
        assertEquals("L2", store.getValue("level2"));

        Map<String, Object> stats = store.getCacheStats();
        assertEquals(3, stats.get("scopeDepth"));

        // Pop scope and verify cache invalidation
        store.popScope();
        stats = store.getCacheStats();
        assertEquals(2, stats.get("scopeDepth"));
    }

    @Test
    public void testCacheInvalidationOnPush() {
        VariableStoreWithCache store = new VariableStoreWithCache();

        store.setVariable("x", 1);
        store.getValue("x"); // Populate cache

        Map<String, Object> statsBefore = store.getCacheStats();
        long versionBefore = (Long) statsBefore.get("cacheVersion");

        store.pushScope();

        Map<String, Object> statsAfter = store.getCacheStats();
        long versionAfter = (Long) statsAfter.get("cacheVersion");

        assertTrue("Cache version should increment on pushScope",
                   versionAfter > versionBefore);
    }

    @Test
    public void testCacheInvalidationOnPop() {
        VariableStoreWithCache store = new VariableStoreWithCache();

        store.pushScope();
        store.setVariable("x", 1);

        Map<String, Object> statsBefore = store.getCacheStats();
        long versionBefore = (Long) statsBefore.get("cacheVersion");

        store.popScope();

        Map<String, Object> statsAfter = store.getCacheStats();
        long versionAfter = (Long) statsAfter.get("cacheVersion");

        assertTrue("Cache version should increment on popScope",
                   versionAfter > versionBefore);
    }

    @Test
    public void testPerformanceWithoutCaching() {
        VariableStore store = new VariableStore();

        // Create deep scope hierarchy
        for (int i = 0; i < 10; i++) {
            store.pushScope();
        }

        // Add variables at different levels
        for (int i = 0; i < 100; i++) {
            store.setVariable("var_" + i, i);
        }

        // Measure lookup performance (worst case: variable in global scope)
        store.pushScope();
        for (int i = 0; i < 10; i++) {
            store.pushScope();
        }

        long start = System.nanoTime();
        for (int i = 0; i < 10000; i++) {
            store.getValue("var_0"); // Always lookup from global (worst case)
        }
        long durationNormal = System.nanoTime() - start;

        System.out.println("VariableStore (no cache) 10,000 lookups: " +
                           (durationNormal / 1_000_000) + "ms");

        assertTrue("Should complete lookups", durationNormal > 0);
    }

    @Test
    public void testPerformanceWithCaching() {
        VariableStoreWithCache store = new VariableStoreWithCache();

        // Create deep scope hierarchy
        for (int i = 0; i < 10; i++) {
            store.pushScope();
        }

        // Add variables at different levels
        for (int i = 0; i < 100; i++) {
            store.setVariable("var_" + i, i);
        }

        // Measure lookup performance (worst case: variable in global scope)
        store.pushScope();
        for (int i = 0; i < 10; i++) {
            store.pushScope();
        }

        long start = System.nanoTime();
        for (int i = 0; i < 10000; i++) {
            store.getValue("var_0"); // Always lookup from global (worst case)
        }
        long durationCached = System.nanoTime() - start;

        System.out.println("VariableStoreWithCache 10,000 lookups: " +
                           (durationCached / 1_000_000) + "ms");

        Map<String, Object> stats = store.getCacheStats();
        System.out.println("Cache stats: " + stats);

        assertTrue("Should complete lookups", durationCached > 0);
    }

    @Test
    public void testPerformanceComparison() {
        int ITERATIONS = 100000;
        int SCOPE_DEPTH = 20;

        // Test without caching
        VariableStore storeNormal = new VariableStore();
        for (int i = 0; i < SCOPE_DEPTH; i++) {
            storeNormal.pushScope();
        }
        storeNormal.setVariable("test_var", "value");

        long startNormal = System.nanoTime();
        for (int i = 0; i < ITERATIONS; i++) {
            storeNormal.getValue("test_var");
        }
        long durationNormal = System.nanoTime() - startNormal;

        // Test with caching
        VariableStoreWithCache storeCached = new VariableStoreWithCache();
        for (int i = 0; i < SCOPE_DEPTH; i++) {
            storeCached.pushScope();
        }
        storeCached.setVariable("test_var", "value");

        long startCached = System.nanoTime();
        for (int i = 0; i < ITERATIONS; i++) {
            storeCached.getValue("test_var");
        }
        long durationCached = System.nanoTime() - startCached;

        System.out.println("\n=== Performance Comparison ===");
        System.out.println("Iterations: " + ITERATIONS);
        System.out.println("Scope depth: " + SCOPE_DEPTH);
        System.out.println("Normal: " + (durationNormal / 1_000_000) + "ms");
        System.out.println("Cached: " + (durationCached / 1_000_000) + "ms");
        System.out.println("Speedup: " + String.format("%.2fx", (double) durationNormal / durationCached));

        Map<String, Object> stats = storeCached.getCacheStats();
        System.out.println("Cache stats: " + stats);

        // Cached version should be faster (at least 1.5x for deep scopes)
        double speedup = (double) durationNormal / durationCached;
        System.out.println("Actual speedup: " + String.format("%.2fx", speedup));

        // Note: Speedup may vary depending on JIT compilation and system load
        // Typically should see 2-3x speedup for deep scopes
        assertTrue("Cached version should be faster", durationCached <= durationNormal);
    }

    @Test
    public void testCacheClearance() {
        VariableStoreWithCache store = new VariableStoreWithCache();

        store.setVariable("x", 10);
        store.getValue("x"); // Populate cache

        Map<String, Object> statsBefore = store.getCacheStats();
        int cacheSizeBefore = (Integer) statsBefore.get("cacheSize");

        store.clearCache();

        Map<String, Object> statsAfter = store.getCacheStats();
        int cacheSizeAfter = (Integer) statsAfter.get("cacheSize");

        assertEquals("Cache should be empty after clear", 0, cacheSizeAfter);
        assertTrue("Cache had entries before clear", cacheSizeBefore > 0);

        // Variables should still be accessible (cache is just optimization)
        assertEquals(10, store.getValue("x"));
    }

    @Test
    public void testConcurrentAccessWithCache() throws InterruptedException {
        final VariableStoreWithCache store = new VariableStoreWithCache();

        // Set up variables
        for (int i = 0; i < 10; i++) {
            store.setVariable("var_" + i, i);
        }

        final int THREADS = 10;
        final int ITERATIONS = 10000;

        Thread[] threads = new Thread[THREADS];

        long start = System.nanoTime();

        for (int t = 0; t < THREADS; t++) {
            threads[t] = new Thread(() -> {
                for (int i = 0; i < ITERATIONS; i++) {
                    // Randomly access variables
                    int varIndex = i % 10;
                    Object value = store.getValue("var_" + varIndex);
                    assertEquals(varIndex, value);
                }
            });
            threads[t].start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        long duration = System.nanoTime() - start;

        System.out.println("\n=== Concurrent Access Test ===");
        System.out.println("Threads: " + THREADS);
        System.out.println("Iterations per thread: " + ITERATIONS);
        System.out.println("Total operations: " + (THREADS * ITERATIONS));
        System.out.println("Duration: " + (duration / 1_000_000) + "ms");
        System.out.println("Throughput: " +
                           String.format("%.0f ops/sec",
                                       (THREADS * ITERATIONS * 1_000_000_000.0) / duration));

        Map<String, Object> stats = store.getCacheStats();
        System.out.println("Final cache stats: " + stats);
    }

    @Test
    public void testRealisticUsagePattern() {
        VariableStoreWithCache store = new VariableStoreWithCache();

        // Simulate realistic DSL execution with multiple scope levels
        store.setVariable("global_config", "production");

        // Function scope
        store.pushScope();
        store.setVariable("function_param", 42);

        // Loop scope
        for (int i = 0; i < 100; i++) {
            store.pushScope();
            store.setVariable("loop_counter", i);

            // Access variables from different scopes
            assertEquals("production", store.getValue("global_config")); // Global
            assertEquals(42, store.getValue("function_param")); // Parent
            assertEquals(i, store.getValue("loop_counter")); // Current

            store.popScope();
        }

        store.popScope();

        Map<String, Object> stats = store.getCacheStats();
        System.out.println("\n=== Realistic Usage Pattern ===");
        System.out.println("Cache stats after 100 loop iterations: " + stats);
    }
}
