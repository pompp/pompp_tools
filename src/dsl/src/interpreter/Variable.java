package interpreter;

/**
 * Variable class for DSL v2.0
 *
 * Represents a variable with a name and value.
 * Supports multiple types: Integer, Double, String, Boolean, Array, Dictionary
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import java.util.*;

public class Variable {
    public enum Type {
        INTEGER, DOUBLE, STRING, BOOLEAN, ARRAY, DICTIONARY, NULL
    }

    private String name;
    private Type type;
    private Object value;

    public Variable(String name, Object value) {
        this.name = name;
        setValue(value);
    }

    public void setValue(Object value) {
        this.value = value;

        // Determine type
        if (value == null) {
            this.type = Type.NULL;
        } else if (value instanceof Integer || value instanceof Long) {
            this.type = Type.INTEGER;
        } else if (value instanceof Double || value instanceof Float) {
            this.type = Type.DOUBLE;
        } else if (value instanceof String) {
            this.type = Type.STRING;
        } else if (value instanceof Boolean) {
            this.type = Type.BOOLEAN;
        } else if (value instanceof List) {
            this.type = Type.ARRAY;
        } else if (value instanceof Map) {
            this.type = Type.DICTIONARY;
        } else {
            throw new RuntimeException("Unsupported variable type: " + value.getClass().getName());
        }
    }

    public String getName() {
        return name;
    }

    public Type getType() {
        return type;
    }

    public Object getValue() {
        return value;
    }

    public int getIntValue() {
        if (type == Type.INTEGER) {
            return ((Number) value).intValue();
        } else if (type == Type.DOUBLE) {
            return ((Number) value).intValue();
        } else {
            throw new RuntimeException("Variable " + name + " is not numeric");
        }
    }

    public double getDoubleValue() {
        if (type == Type.DOUBLE) {
            return ((Number) value).doubleValue();
        } else if (type == Type.INTEGER) {
            return ((Number) value).doubleValue();
        } else {
            throw new RuntimeException("Variable " + name + " is not numeric");
        }
    }

    public String getStringValue() {
        if (type == Type.STRING) {
            return (String) value;
        } else {
            return value.toString();
        }
    }

    public boolean getBooleanValue() {
        if (type == Type.BOOLEAN) {
            return (Boolean) value;
        } else {
            throw new RuntimeException("Variable " + name + " is not boolean");
        }
    }

    @SuppressWarnings("unchecked")
    public List<Object> getArrayValue() {
        if (type == Type.ARRAY) {
            return (List<Object>) value;
        } else {
            throw new RuntimeException("Variable " + name + " is not an array");
        }
    }

    @SuppressWarnings("unchecked")
    public Map<Object, Object> getDictionaryValue() {
        if (type == Type.DICTIONARY) {
            return (Map<Object, Object>) value;
        } else {
            throw new RuntimeException("Variable " + name + " is not a dictionary");
        }
    }

    public boolean isNumeric() {
        return type == Type.INTEGER || type == Type.DOUBLE;
    }

    public boolean isNull() {
        return type == Type.NULL;
    }

    @Override
    public String toString() {
        return name + " = " + (value != null ? value.toString() : "null") + " (" + type + ")";
    }
}
