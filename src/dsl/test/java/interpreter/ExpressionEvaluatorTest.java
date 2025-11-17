package interpreter;

/**
 * Unit tests for ExpressionEvaluator
 *
 * Tests expression evaluation with null safety.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import org.junit.*;
import static org.junit.Assert.*;

import java.util.*;

public class ExpressionEvaluatorTest {

    private VariableStore variables;
    private ExpressionEvaluator evaluator;

    @Before
    public void setUp() {
        variables = new VariableStore();
        evaluator = new ExpressionEvaluator(variables);
    }

    @Test
    public void testEvaluateLiterals() {
        assertEquals(42, evaluator.evaluate(42));
        assertEquals(3.14, evaluator.evaluate(3.14));
        assertEquals("hello", evaluator.evaluate("hello"));
        assertEquals(true, evaluator.evaluate(true));
        assertNull(evaluator.evaluate(null));
    }

    @Test
    public void testEvaluateVariable() {
        variables.setVariable("x", 100);
        assertEquals(100, evaluator.evaluate("$x"));
    }

    @Test
    public void testArithmeticAddition() {
        assertEquals(7.0, evaluator.evaluateArithmetic(3, "+", 4));
        assertEquals(10.5, evaluator.evaluateArithmetic(5.5, "+", 5.0));
    }

    @Test
    public void testArithmeticSubtraction() {
        assertEquals(3.0, evaluator.evaluateArithmetic(10, "-", 7));
    }

    @Test
    public void testArithmeticMultiplication() {
        assertEquals(20.0, evaluator.evaluateArithmetic(4, "*", 5));
    }

    @Test
    public void testArithmeticDivision() {
        assertEquals(5.0, evaluator.evaluateArithmetic(20, "/", 4));
    }

    @Test(expected = RuntimeException.class)
    public void testDivisionByZero() {
        evaluator.evaluateArithmetic(10, "/", 0);
    }

    @Test
    public void testArithmeticModulo() {
        assertEquals(2.0, evaluator.evaluateArithmetic(17, "%", 5));
    }

    @Test(expected = RuntimeException.class)
    public void testModuloByZero() {
        evaluator.evaluateArithmetic(10, "%", 0);
    }

    @Test
    public void testStringConcatenation() {
        assertEquals("hello world", evaluator.evaluateArithmetic("hello ", "+", "world"));
        assertEquals("hello42", evaluator.evaluateArithmetic("hello", "+", 42));
        assertEquals("42world", evaluator.evaluateArithmetic(42, "+", "world"));
    }

    @Test
    public void testNullSafetyInArithmetic() {
        // Null concatenation should work for string operations
        assertEquals("null world", evaluator.evaluateArithmetic(null, "+", " world"));
        assertEquals("hello null", evaluator.evaluateArithmetic("hello ", "+", null));
        assertEquals("nullnull", evaluator.evaluateArithmetic(null, "+", null));
    }

    @Test(expected = RuntimeException.class)
    public void testNullArithmeticOtherThanPlus() {
        evaluator.evaluateArithmetic(null, "-", 5);
    }

    @Test
    public void testRelationalEquals() {
        assertTrue(evaluator.evaluateRelational(5, "==", 5));
        assertFalse(evaluator.evaluateRelational(5, "==", 10));
        assertTrue(evaluator.evaluateRelational(null, "==", null));
        assertFalse(evaluator.evaluateRelational(null, "==", 5));
    }

    @Test
    public void testRelationalNotEquals() {
        assertTrue(evaluator.evaluateRelational(5, "!=", 10));
        assertFalse(evaluator.evaluateRelational(5, "!=", 5));
        assertTrue(evaluator.evaluateRelational(null, "!=", 5));
        assertFalse(evaluator.evaluateRelational(null, "!=", null));
    }

    @Test
    public void testRelationalLessThan() {
        assertTrue(evaluator.evaluateRelational(5, "<", 10));
        assertFalse(evaluator.evaluateRelational(10, "<", 5));
        assertFalse(evaluator.evaluateRelational(5, "<", 5));
    }

    @Test
    public void testRelationalGreaterThan() {
        assertTrue(evaluator.evaluateRelational(10, ">", 5));
        assertFalse(evaluator.evaluateRelational(5, ">", 10));
    }

    @Test
    public void testRelationalLessOrEqual() {
        assertTrue(evaluator.evaluateRelational(5, "<=", 10));
        assertTrue(evaluator.evaluateRelational(5, "<=", 5));
        assertFalse(evaluator.evaluateRelational(10, "<=", 5));
    }

    @Test
    public void testRelationalGreaterOrEqual() {
        assertTrue(evaluator.evaluateRelational(10, ">=", 5));
        assertTrue(evaluator.evaluateRelational(5, ">=", 5));
        assertFalse(evaluator.evaluateRelational(5, ">=", 10));
    }

    @Test(expected = RuntimeException.class)
    public void testRelationalNullNotAllowed() {
        evaluator.evaluateRelational(null, "<", 5);
    }

    @Test
    public void testStringComparison() {
        assertTrue(evaluator.evaluateRelational("apple", "==", "apple"));
        assertTrue(evaluator.evaluateRelational("apple", "<", "banana"));
        assertTrue(evaluator.evaluateRelational("banana", ">", "apple"));
    }

    @Test
    public void testLogicalAnd() {
        assertTrue(evaluator.evaluateLogical(true, "&&", true));
        assertFalse(evaluator.evaluateLogical(true, "&&", false));
        assertFalse(evaluator.evaluateLogical(false, "&&", true));
        assertFalse(evaluator.evaluateLogical(false, "&&", false));
    }

    @Test
    public void testLogicalOr() {
        assertTrue(evaluator.evaluateLogical(true, "||", true));
        assertTrue(evaluator.evaluateLogical(true, "||", false));
        assertTrue(evaluator.evaluateLogical(false, "||", true));
        assertFalse(evaluator.evaluateLogical(false, "||", false));
    }

    @Test
    public void testLogicalNot() {
        assertTrue(evaluator.evaluateNot(false));
        assertFalse(evaluator.evaluateNot(true));
    }

    @Test
    public void testUnaryMinus() {
        assertEquals(-5.0, evaluator.evaluateUnaryMinus(5));
        assertEquals(5.0, evaluator.evaluateUnaryMinus(-5));
    }

    @Test(expected = RuntimeException.class)
    public void testUnaryMinusOnNonNumber() {
        evaluator.evaluateUnaryMinus("hello");
    }

    @Test
    public void testToBooleanConversion() {
        assertTrue(evaluator.toBoolean(true));
        assertFalse(evaluator.toBoolean(false));
        assertFalse(evaluator.toBoolean(null));
        assertTrue(evaluator.toBoolean(1));
        assertFalse(evaluator.toBoolean(0));
        assertTrue(evaluator.toBoolean("hello"));
        assertFalse(evaluator.toBoolean(""));
        assertTrue(evaluator.toBoolean(Arrays.asList(1, 2, 3)));
        assertFalse(evaluator.toBoolean(new ArrayList<>()));
    }

    @Test
    public void testComplexExpression() {
        variables.setVariable("x", 10);
        variables.setVariable("y", 5);

        Object result = evaluator.evaluateArithmetic("$x", "+", "$y");
        assertEquals(15.0, result);

        result = evaluator.evaluateArithmetic("$x", "*", 2);
        assertEquals(20.0, result);
    }
}
