package interpreter;

/**
 * Variable class for DSL v2.0
 *
 * Represents a variable with a name and value.
 * Supports multiple types: Integer, Double, String, Boolean, Array, Dictionary
 *
 * MAJOR FIX: Added thread safety with synchronized methods
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import java.util.*;

public class Variable {
    public enum Type {
        INTEGER, DOUBLE, STRING, BOOLEAN, ARRAY, DICTIONARY, NULL
    }

    private final String name;
    private volatile Type type;  // MAJOR FIX: Make volatile for visibility
    private volatile Object value;  // MAJOR FIX: Make volatile for visibility

    public Variable(String name, Object value) {
        this.name = name;
        setValue(value);
    }

    /**
     * Set value and update type atomically.
     * MAJOR FIX for MAJOR-1: Synchronized to prevent race conditions
     *
     * @param value New value
     */
    public synchronized void setValue(Object value) {
        // Determine type first
        Type newType;
        if (value == null) {
            newType = Type.NULL;
        } else if (value instanceof Integer || value instanceof Long) {
            newType = Type.INTEGER;
        } else if (value instanceof Double || value instanceof Float) {
            newType = Type.DOUBLE;
        } else if (value instanceof String) {
            newType = Type.STRING;
        } else if (value instanceof Boolean) {
            newType = Type.BOOLEAN;
        } else if (value instanceof List) {
            newType = Type.ARRAY;
        } else if (value instanceof Map) {
            newType = Type.DICTIONARY;
        } else {
            throw new RuntimeException("Unsupported variable type: " + value.getClass().getName());
        }

        // Update both fields atomically
        this.value = value;
        this.type = newType;
    }

    public String getName() {
        return name;
    }

    /**
     * Get type.
     * MAJOR FIX: Synchronized for thread safety with setValue
     *
     * @return Variable type
     */
    public synchronized Type getType() {
        return type;
    }

    /**
     * Get value.
     * MAJOR FIX: Synchronized for thread safety with setValue
     *
     * @return Variable value
     */
    public synchronized Object getValue() {
        return value;
    }

    /**
     * Get value as integer.
     * MAJOR FIX: Synchronized for thread safety
     */
    public synchronized int getIntValue() {
        if (type == Type.INTEGER) {
            return ((Number) value).intValue();
        } else if (type == Type.DOUBLE) {
            return ((Number) value).intValue();
        } else {
            throw new RuntimeException("Variable " + name + " is not numeric");
        }
    }

    /**
     * Get value as double.
     * MAJOR FIX: Synchronized for thread safety
     */
    public synchronized double getDoubleValue() {
        if (type == Type.DOUBLE) {
            return ((Number) value).doubleValue();
        } else if (type == Type.INTEGER) {
            return ((Number) value).doubleValue();
        } else {
            throw new RuntimeException("Variable " + name + " is not numeric");
        }
    }

    /**
     * Get value as string.
     * MAJOR FIX: Synchronized for thread safety
     */
    public synchronized String getStringValue() {
        if (type == Type.STRING) {
            return (String) value;
        } else {
            return value != null ? value.toString() : "null";
        }
    }

    /**
     * Get value as boolean.
     * MAJOR FIX: Synchronized for thread safety
     */
    public synchronized boolean getBooleanValue() {
        if (type == Type.BOOLEAN) {
            return (Boolean) value;
        } else {
            throw new RuntimeException("Variable " + name + " is not boolean");
        }
    }

    /**
     * Get value as array.
     * MAJOR FIX: Synchronized for thread safety
     */
    @SuppressWarnings("unchecked")
    public synchronized List<Object> getArrayValue() {
        if (type == Type.ARRAY) {
            return (List<Object>) value;
        } else {
            throw new RuntimeException("Variable " + name + " is not an array");
        }
    }

    /**
     * Get value as dictionary.
     * MAJOR FIX: Synchronized for thread safety
     */
    @SuppressWarnings("unchecked")
    public synchronized Map<Object, Object> getDictionaryValue() {
        if (type == Type.DICTIONARY) {
            return (Map<Object, Object>) value;
        } else {
            throw new RuntimeException("Variable " + name + " is not a dictionary");
        }
    }

    /**
     * Check if variable is numeric.
     * MAJOR FIX: Synchronized for thread safety
     */
    public synchronized boolean isNumeric() {
        return type == Type.INTEGER || type == Type.DOUBLE;
    }

    /**
     * Check if variable is null.
     * MAJOR FIX: Synchronized for thread safety
     */
    public synchronized boolean isNull() {
        return type == Type.NULL;
    }

    /**
     * Get string representation.
     * MAJOR FIX: Synchronized for thread safety
     */
    @Override
    public synchronized String toString() {
        return name + " = " + (value != null ? value.toString() : "null") + " (" + type + ")";
    }
}
