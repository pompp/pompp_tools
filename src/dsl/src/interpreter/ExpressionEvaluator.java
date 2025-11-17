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
     * Evaluate arithmetic operation with null safety.
     *
     * @param left Left operand
     * @param op Operator (+, -, *, /, %)
     * @param right Right operand
     * @return Result of arithmetic operation
     * @throws RuntimeException if operation cannot be performed
     */
    public Object evaluateArithmetic(Object left, String op, Object right) {
        Object leftVal = evaluate(left);
        Object rightVal = evaluate(right);

        // Check for null values
        if (leftVal == null || rightVal == null) {
            if (op.equals("+")) {
                // Allow null concatenation for string operations
                String leftStr = (leftVal == null) ? "null" : leftVal.toString();
                String rightStr = (rightVal == null) ? "null" : rightVal.toString();
                return leftStr + rightStr;
            }
            throw new RuntimeException("Cannot perform arithmetic with null values");
        }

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
                    if (r == 0) {
                        throw new RuntimeException("Modulo by zero");
                    }
                    return l % r;
                default:
                    throw new RuntimeException("Unknown arithmetic operator: " + op);
            }
        }

        // String concatenation with null safety
        if (op.equals("+") && (leftVal instanceof String || rightVal instanceof String)) {
            String leftStr = (leftVal == null) ? "null" : leftVal.toString();
            String rightStr = (rightVal == null) ? "null" : rightVal.toString();
            return leftStr + rightStr;
        }

        String leftType = (leftVal == null) ? "null" : leftVal.getClass().getSimpleName();
        String rightType = (rightVal == null) ? "null" : rightVal.getClass().getSimpleName();
        throw new RuntimeException("Cannot perform arithmetic on " + leftType + " and " + rightType);
    }

    /**
     * Evaluate relational operation with null safety.
     *
     * @param left Left operand
     * @param op Relational operator (==, !=, <, >, <=, >=)
     * @param right Right operand
     * @return Boolean result of comparison
     * @throws RuntimeException if comparison cannot be performed
     */
    public boolean evaluateRelational(Object left, String op, Object right) {
        Object leftVal = evaluate(left);
        Object rightVal = evaluate(right);

        // Handle null comparisons for equality operators
        if (op.equals("==") || op.equals("!=")) {
            boolean result = Objects.equals(leftVal, rightVal);
            return op.equals("==") ? result : !result;
        }

        // For other operators, null values are not allowed
        if (leftVal == null || rightVal == null) {
            throw new RuntimeException("Cannot perform relational comparison with null values");
        }

        // Both numbers
        if (isNumber(leftVal) && isNumber(rightVal)) {
            double l = toDouble(leftVal);
            double r = toDouble(rightVal);

            switch (op) {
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

        String leftType = leftVal.getClass().getSimpleName();
        String rightType = rightVal.getClass().getSimpleName();
        throw new RuntimeException("Cannot compare " + leftType + " and " + rightType + " with operator " + op);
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
    public boolean toBoolean(Object obj) {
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
