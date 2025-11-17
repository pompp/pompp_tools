package bridge;

/**
 * Unit Tests for FastJson
 *
 * Tests JSON serialization/deserialization and performance.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import org.junit.*;
import static org.junit.Assert.*;

import java.util.*;

public class FastJsonTest {

    @Test
    public void testNull() {
        assertEquals("null", FastJson.toJson(null));
    }

    @Test
    public void testString() {
        assertEquals("\"hello\"", FastJson.toJson("hello"));
        assertEquals("\"\"", FastJson.toJson(""));
    }

    @Test
    public void testStringEscaping() {
        assertEquals("\"hello\\\"world\"", FastJson.toJson("hello\"world"));
        assertEquals("\"line1\\nline2\"", FastJson.toJson("line1\nline2"));
        assertEquals("\"tab\\there\"", FastJson.toJson("tab\there"));
        assertEquals("\"back\\\\slash\"", FastJson.toJson("back\\slash"));
    }

    @Test
    public void testNumbers() {
        assertEquals("42", FastJson.toJson(42));
        assertEquals("3.14", FastJson.toJson(3.14));
        assertEquals("-10", FastJson.toJson(-10));
        assertEquals("0", FastJson.toJson(0));
    }

    @Test
    public void testBoolean() {
        assertEquals("true", FastJson.toJson(true));
        assertEquals("false", FastJson.toJson(false));
    }

    @Test
    public void testIntArray() {
        int[] arr = {1, 2, 3, 4, 5};
        assertEquals("[1,2,3,4,5]", FastJson.toJson(arr));
    }

    @Test
    public void testDoubleArray() {
        double[] arr = {1.1, 2.2, 3.3};
        assertEquals("[1.1,2.2,3.3]", FastJson.toJson(arr));
    }

    @Test
    public void test2DDoubleArray() {
        double[][] arr = {{1.0, 2.0}, {3.0, 4.0}};
        assertEquals("[[1.0,2.0],[3.0,4.0]]", FastJson.toJson(arr));
    }

    @Test
    public void testObjectArray() {
        Object[] arr = {"hello", 42, true, null};
        assertEquals("[\"hello\",42,true,null]", FastJson.toJson(arr));
    }

    @Test
    public void testList() {
        List<Object> list = Arrays.asList("a", "b", "c");
        assertEquals("[\"a\",\"b\",\"c\"]", FastJson.toJson(list));
    }

    @Test
    public void testEmptyList() {
        List<Object> list = new ArrayList<>();
        assertEquals("[]", FastJson.toJson(list));
    }

    @Test
    public void testMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("name", "test");
        map.put("value", 123);

        String json = FastJson.toJson(map);
        assertTrue(json.contains("\"name\":\"test\""));
        assertTrue(json.contains("\"value\":123"));
    }

    @Test
    public void testEmptyMap() {
        Map<String, Object> map = new HashMap<>();
        assertEquals("{}", FastJson.toJson(map));
    }

    @Test
    public void testNestedStructure() {
        Map<String, Object> inner = new HashMap<>();
        inner.put("x", 1);
        inner.put("y", 2);

        Map<String, Object> outer = new HashMap<>();
        outer.put("point", inner);
        outer.put("name", "origin");

        String json = FastJson.toJson(outer);
        assertTrue(json.contains("\"x\":1"));
        assertTrue(json.contains("\"y\":2"));
        assertTrue(json.contains("\"name\":\"origin\""));
    }

    @Test
    public void testComplexStructure() {
        Map<String, Object> params = new HashMap<>();
        params.put("jobName", "test_job");
        params.put("nodes", 4);
        params.put("features", new double[][]{{1.0, 2.0}, {3.0, 4.0}});
        params.put("options", Arrays.asList("verbose", "debug"));

        String json = FastJson.toJson(params);
        assertNotNull(json);
        assertTrue(json.contains("\"jobName\":\"test_job\""));
        assertTrue(json.contains("\"nodes\":4"));
        assertTrue(json.contains("[[1.0,2.0],[3.0,4.0]]"));
    }

    @Test
    public void testParseNull() {
        assertEquals(null, FastJson.fromJson("null"));
        assertEquals(null, FastJson.fromJson("  null  "));
    }

    @Test
    public void testParseBoolean() {
        assertEquals(true, FastJson.fromJson("true"));
        assertEquals(false, FastJson.fromJson("false"));
    }

    @Test
    public void testParseNumber() {
        assertEquals(42, FastJson.fromJson("42"));
        assertEquals(3.14, ((Number) FastJson.fromJson("3.14")).doubleValue(), 0.001);
        assertEquals(-10, FastJson.fromJson("-10"));
    }

    @Test
    public void testParseString() {
        assertEquals("hello", FastJson.fromJson("\"hello\""));
        assertEquals("", FastJson.fromJson("\"\""));
    }

    @Test
    public void testParseStringEscapes() {
        assertEquals("hello\"world", FastJson.fromJson("\"hello\\\"world\""));
        assertEquals("line1\nline2", FastJson.fromJson("\"line1\\nline2\""));
        assertEquals("tab\there", FastJson.fromJson("\"tab\\there\""));
    }

    @Test
    public void testParseArray() {
        List<?> result = (List<?>) FastJson.fromJson("[1,2,3]");
        assertEquals(3, result.size());
        assertEquals(1, result.get(0));
        assertEquals(2, result.get(1));
        assertEquals(3, result.get(2));
    }

    @Test
    public void testParseEmptyArray() {
        List<?> result = (List<?>) FastJson.fromJson("[]");
        assertEquals(0, result.size());
    }

    @Test
    public void testParseObject() {
        Map<?, ?> result = (Map<?, ?>) FastJson.fromJson("{\"name\":\"test\",\"value\":42}");
        assertEquals(2, result.size());
        assertEquals("test", result.get("name"));
        assertEquals(42, result.get("value"));
    }

    @Test
    public void testParseEmptyObject() {
        Map<?, ?> result = (Map<?, ?>) FastJson.fromJson("{}");
        assertEquals(0, result.size());
    }

    @Test
    public void testParseNestedObject() {
        String json = "{\"outer\":{\"inner\":\"value\"}}";
        Map<?, ?> result = (Map<?, ?>) FastJson.fromJson(json);

        Map<?, ?> outer = (Map<?, ?>) result.get("outer");
        assertEquals("value", outer.get("inner"));
    }

    @Test
    public void testParseNestedArray() {
        String json = "[[1,2],[3,4]]";
        List<?> result = (List<?>) FastJson.fromJson(json);

        assertEquals(2, result.size());
        List<?> first = (List<?>) result.get(0);
        List<?> second = (List<?>) result.get(1);

        assertEquals(1, first.get(0));
        assertEquals(2, first.get(1));
        assertEquals(3, second.get(0));
        assertEquals(4, second.get(1));
    }

    @Test
    public void testRoundTrip() {
        Map<String, Object> original = new LinkedHashMap<>();
        original.put("name", "test");
        original.put("value", 123);
        original.put("flag", true);
        original.put("items", Arrays.asList(1, 2, 3));

        String json = FastJson.toJson(original);
        Map<?, ?> parsed = (Map<?, ?>) FastJson.fromJson(json);

        assertEquals("test", parsed.get("name"));
        assertEquals(123, parsed.get("value"));
        assertEquals(true, parsed.get("flag"));
        assertEquals(3, ((List<?>) parsed.get("items")).size());
    }

    @Test
    public void testPerformanceVsSimpleJson() {
        // Create large structure
        Map<String, Object> data = new HashMap<>();
        data.put("name", "performance_test");
        data.put("nodes", 100);

        double[][] features = new double[1000][50];
        for (int i = 0; i < 1000; i++) {
            for (int j = 0; j < 50; j++) {
                features[i][j] = Math.random();
            }
        }
        data.put("features", features);

        // Benchmark FastJson
        long start = System.nanoTime();
        for (int i = 0; i < 100; i++) {
            FastJson.toJson(data);
        }
        long fastJsonTime = System.nanoTime() - start;

        System.out.println("FastJson 100 iterations: " + (fastJsonTime / 1_000_000) + "ms");

        // FastJson should complete in reasonable time
        assertTrue("FastJson should be performant", fastJsonTime < 5_000_000_000L); // 5 seconds
    }

    @Test
    public void testLargeDataStructure() {
        // Test with realistic Python bridge data
        Map<String, Object> params = new HashMap<>();
        params.put("model_name", "predictor_v2");
        params.put("model_type", "RANDOM_FOREST");

        // 10,000 samples x 100 features
        double[][] features = new double[10000][100];
        for (int i = 0; i < 10000; i++) {
            for (int j = 0; j < 100; j++) {
                features[i][j] = Math.random() * 100;
            }
        }
        params.put("features", features);

        double[] target = new double[10000];
        for (int i = 0; i < 10000; i++) {
            target[i] = Math.random() * 10;
        }
        params.put("target", target);

        Map<String, Object> options = new HashMap<>();
        options.put("n_estimators", 100);
        options.put("max_depth", 10);
        options.put("random_state", 42);
        params.put("options", options);

        long start = System.nanoTime();
        String json = FastJson.toJson(params);
        long duration = System.nanoTime() - start;

        assertNotNull(json);
        assertTrue("JSON should not be empty", json.length() > 0);

        System.out.println("Large data serialization: " + (duration / 1_000_000) + "ms");
        System.out.println("JSON size: " + (json.length() / 1024 / 1024) + " MB");

        // Should complete in less than 1 second
        assertTrue("Should serialize large data quickly", duration < 1_000_000_000L);
    }

    @Test
    public void testWhitespaceHandling() {
        String json = "  {  \"key\"  :  \"value\"  }  ";
        Map<?, ?> result = (Map<?, ?>) FastJson.fromJson(json);
        assertEquals("value", result.get("key"));
    }

    @Test
    public void testParseWithCommas() {
        String json = "{\"a\":1,\"b\":2,\"c\":3}";
        Map<?, ?> result = (Map<?, ?>) FastJson.fromJson(json);
        assertEquals(3, result.size());
    }

    @Test
    public void testParseArrayWithCommas() {
        String json = "[\"a\",\"b\",\"c\"]";
        List<?> result = (List<?>) FastJson.fromJson(json);
        assertEquals(3, result.size());
    }
}
