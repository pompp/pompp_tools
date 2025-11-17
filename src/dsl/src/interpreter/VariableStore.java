package interpreter;

/**
 * Variable Store for DSL v2.0
 *
 * Manages variable storage and retrieval with scoping support.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import java.util.*;

public class VariableStore {
    // Stack of variable scopes (for nested blocks, functions)
    private Deque<Map<String, Variable>> scopes;

    public VariableStore() {
        scopes = new ArrayDeque<>();
        // Create global scope
        pushScope();
    }

    /**
     * Push a new scope (for loops, functions, etc.)
     */
    public void pushScope() {
        scopes.push(new HashMap<>());
    }

    /**
     * Pop the current scope
     */
    public void popScope() {
        if (scopes.size() > 1) {
            scopes.pop();
        } else {
            throw new RuntimeException("Cannot pop global scope");
        }
    }

    /**
     * Set a variable in the current scope
     */
    public void setVariable(String name, Object value) {
        // Remove $ prefix if present
        if (name.startsWith("$")) {
            name = name.substring(1);
        }

        Variable var = new Variable(name, value);
        scopes.peek().put(name, var);
    }

    /**
     * Get a variable (searches from current scope up to global)
     */
    public Variable getVariable(String name) {
        // Remove $ prefix if present
        if (name.startsWith("$")) {
            name = name.substring(1);
        }

        // Search from current scope to global
        for (Map<String, Variable> scope : scopes) {
            if (scope.containsKey(name)) {
                return scope.get(name);
            }
        }

        throw new RuntimeException("Undefined variable: $" + name);
    }

    /**
     * Check if variable exists
     */
    public boolean hasVariable(String name) {
        // Remove $ prefix if present
        if (name.startsWith("$")) {
            name = name.substring(1);
        }

        for (Map<String, Variable> scope : scopes) {
            if (scope.containsKey(name)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Get value of a variable
     */
    public Object getValue(String name) {
        return getVariable(name).getValue();
    }

    /**
     * Update an existing variable
     */
    public void updateVariable(String name, Object value) {
        // Remove $ prefix if present
        if (name.startsWith("$")) {
            name = name.substring(1);
        }

        // Search from current scope to global
        for (Map<String, Variable> scope : scopes) {
            if (scope.containsKey(name)) {
                scope.get(name).setValue(value);
                return;
            }
        }

        // If not found, create in current scope
        setVariable(name, value);
    }

    /**
     * Get all variables in current scope
     */
    public Map<String, Variable> getCurrentScope() {
        return new HashMap<>(scopes.peek());
    }

    /**
     * Get all variables (all scopes combined)
     */
    public Map<String, Variable> getAllVariables() {
        Map<String, Variable> all = new HashMap<>();

        // Iterate from global to current scope
        Iterator<Map<String, Variable>> it = scopes.descendingIterator();
        while (it.hasNext()) {
            all.putAll(it.next());
        }

        return all;
    }

    /**
     * Clear all variables
     */
    public void clear() {
        scopes.clear();
        pushScope(); // Recreate global scope
    }

    /**
     * Get number of scopes
     */
    public int getScopeDepth() {
        return scopes.size();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("VariableStore (").append(scopes.size()).append(" scope(s)):\n");

        int level = scopes.size() - 1;
        for (Map<String, Variable> scope : scopes) {
            sb.append("  Scope ").append(level).append(": ");
            if (scope.isEmpty()) {
                sb.append("(empty)");
            } else {
                sb.append(scope.size()).append(" variable(s)");
                for (Variable var : scope.values()) {
                    sb.append("\n    $").append(var.getName())
                      .append(" = ").append(var.getValue())
                      .append(" (").append(var.getType()).append(")");
                }
            }
            sb.append("\n");
            level--;
        }

        return sb.toString();
    }
}
