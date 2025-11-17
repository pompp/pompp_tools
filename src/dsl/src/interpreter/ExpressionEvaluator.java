package interpreter;

/**
 * Expression Evaluator for DSL v2.0
 *
 * Evaluates arithmetic, logical, and relational expressions.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import java.util.*;

public class ExpressionEvaluator {
    private VariableStore variables;

    public ExpressionEvaluator(VariableStore variables) {
        this.variables = variables;
    }

    /**
     * Evaluate an expression and return the result
     */
    public Object evaluate(Object expr) {
        if (expr == null) {
            return null;
        }

        // Already evaluated (literal)
        if (expr instanceof Integer || expr instanceof Double ||
            expr instanceof String || expr instanceof Boolean) {
            return expr;
        }

        // Variable reference
        if (expr instanceof String) {
            String str = (String) expr;
            if (str.startsWith("$")) {
                return variables.getValue(str);
            }
            return str;
        }

        // Array
        if (expr instanceof List) {
            return expr;
        }

        // Dictionary
        if (expr instanceof Map) {
            return expr;
        }

        throw new RuntimeException("Cannot evaluate expression: " + expr);
    }

    /**
     * Evaluate arithmetic operation
     */
    public Object evaluateArithmetic(Object left, String op, Object right) {
        Object leftVal = evaluate(left);
        Object rightVal = evaluate(right);

        // Both numbers
        if (isNumber(leftVal) && isNumber(rightVal)) {
            double l = toDouble(leftVal);
            double r = toDouble(rightVal);

            switch (op) {
                case "+":
                    return l + r;
                case "-":
                    return l - r;
                case "*":
                    return l * r;
                case "/":
                    if (r == 0) {
                        throw new RuntimeException("Division by zero");
                    }
                    return l / r;
                case "%":
                    return l % r;
                default:
                    throw new RuntimeException("Unknown arithmetic operator: " + op);
            }
        }

        // String concatenation
        if (op.equals("+") && (leftVal instanceof String || rightVal instanceof String)) {
            return leftVal.toString() + rightVal.toString();
        }

        throw new RuntimeException("Cannot perform arithmetic on " +
                                   leftVal.getClass().getSimpleName() + " and " +
                                   rightVal.getClass().getSimpleName());
    }

    /**
     * Evaluate relational operation
     */
    public boolean evaluateRelational(Object left, String op, Object right) {
        Object leftVal = evaluate(left);
        Object rightVal = evaluate(right);

        // Both numbers
        if (isNumber(leftVal) && isNumber(rightVal)) {
            double l = toDouble(leftVal);
            double r = toDouble(rightVal);

            switch (op) {
                case "==":
                    return l == r;
                case "!=":
                    return l != r;
                case "<":
                    return l < r;
                case ">":
                    return l > r;
                case "<=":
                    return l <= r;
                case ">=":
                    return l >= r;
                default:
                    throw new RuntimeException("Unknown relational operator: " + op);
            }
        }

        // String comparison
        if (leftVal instanceof String && rightVal instanceof String) {
            int cmp = ((String) leftVal).compareTo((String) rightVal);

            switch (op) {
                case "==":
                    return leftVal.equals(rightVal);
                case "!=":
                    return !leftVal.equals(rightVal);
                case "<":
                    return cmp < 0;
                case ">":
                    return cmp > 0;
                case "<=":
                    return cmp <= 0;
                case ">=":
                    return cmp >= 0;
                default:
                    throw new RuntimeException("Unknown relational operator: " + op);
            }
        }

        // Boolean/object equality
        if (op.equals("==")) {
            return Objects.equals(leftVal, rightVal);
        } else if (op.equals("!=")) {
            return !Objects.equals(leftVal, rightVal);
        }

        throw new RuntimeException("Cannot compare " +
                                   leftVal.getClass().getSimpleName() + " and " +
                                   rightVal.getClass().getSimpleName());
    }

    /**
     * Evaluate logical operation
     */
    public boolean evaluateLogical(Object left, String op, Object right) {
        boolean l = toBoolean(evaluate(left));
        boolean r = toBoolean(evaluate(right));

        switch (op) {
            case "&&":
                return l && r;
            case "||":
                return l || r;
            default:
                throw new RuntimeException("Unknown logical operator: " + op);
        }
    }

    /**
     * Evaluate logical NOT
     */
    public boolean evaluateNot(Object operand) {
        return !toBoolean(evaluate(operand));
    }

    /**
     * Evaluate unary minus
     */
    public Object evaluateUnaryMinus(Object operand) {
        Object val = evaluate(operand);

        if (isNumber(val)) {
            double d = toDouble(val);
            return -d;
        }

        throw new RuntimeException("Cannot negate non-numeric value");
    }

    /**
     * Helper: Check if object is a number
     */
    private boolean isNumber(Object obj) {
        return obj instanceof Number;
    }

    /**
     * Helper: Convert object to double
     */
    private double toDouble(Object obj) {
        if (obj instanceof Number) {
            return ((Number) obj).doubleValue();
        }
        throw new RuntimeException("Cannot convert to number: " + obj);
    }

    /**
     * Helper: Convert object to boolean
     */
    private boolean toBoolean(Object obj) {
        if (obj instanceof Boolean) {
            return (Boolean) obj;
        }

        // Truthy/falsy semantics
        if (obj == null) {
            return false;
        }
        if (obj instanceof Number) {
            return ((Number) obj).doubleValue() != 0;
        }
        if (obj instanceof String) {
            return !((String) obj).isEmpty();
        }
        if (obj instanceof List) {
            return !((List<?>) obj).isEmpty();
        }
        if (obj instanceof Map) {
            return !((Map<?, ?>) obj).isEmpty();
        }

        return true;
    }

    /**
     * Helper: Convert object to integer
     */
    private int toInt(Object obj) {
        if (obj instanceof Number) {
            return ((Number) obj).intValue();
        }
        throw new RuntimeException("Cannot convert to integer: " + obj);
    }
}
