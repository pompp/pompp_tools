package interpreter;

/**
 * Thread-safe Variable Store for DSL v2.0
 *
 * Manages variable storage and retrieval with scoping support.
 * All operations are synchronized for thread safety.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class VariableStore {
    // Stack of variable scopes (for nested blocks, functions)
    // Each scope uses ConcurrentHashMap for thread-safe access
    private final Deque<Map<String, Variable>> scopes;
    private final ReadWriteLock lock;

    public VariableStore() {
        this.scopes = new ArrayDeque<>();
        this.lock = new ReentrantReadWriteLock();
        // Create global scope
        pushScope();
    }

    /**
     * Push a new scope (for loops, functions, etc.).
     * Thread-safe operation.
     */
    public void pushScope() {
        lock.writeLock().lock();
        try {
            scopes.push(new ConcurrentHashMap<>());
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Pop the current scope.
     * Thread-safe operation.
     *
     * @throws RuntimeException if attempting to pop global scope
     */
    public void popScope() {
        lock.writeLock().lock();
        try {
            if (scopes.size() > 1) {
                scopes.pop();
            } else {
                throw new RuntimeException("Cannot pop global scope");
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Set a variable in the current scope.
     * Thread-safe operation.
     *
     * @param name Variable name (with or without $ prefix)
     * @param value Variable value
     */
    public void setVariable(String name, Object value) {
        // Remove $ prefix if present
        if (name != null && name.startsWith("$")) {
            name = name.substring(1);
        }

        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("Variable name cannot be null or empty");
        }

        lock.readLock().lock();
        try {
            Variable var = new Variable(name, value);
            scopes.peek().put(name, var);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get a variable (searches from current scope up to global).
     * Thread-safe operation.
     *
     * @param name Variable name (with or without $ prefix)
     * @return Variable object
     * @throws RuntimeException if variable is undefined
     */
    public Variable getVariable(String name) {
        // Remove $ prefix if present
        if (name != null && name.startsWith("$")) {
            name = name.substring(1);
        }

        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("Variable name cannot be null or empty");
        }

        lock.readLock().lock();
        try {
            // Search from current scope to global
            for (Map<String, Variable> scope : scopes) {
                if (scope.containsKey(name)) {
                    return scope.get(name);
                }
            }

            throw new RuntimeException("Undefined variable: $" + name);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Check if variable exists.
     * Thread-safe operation.
     *
     * @param name Variable name (with or without $ prefix)
     * @return true if variable exists in any scope
     */
    public boolean hasVariable(String name) {
        // Remove $ prefix if present
        if (name != null && name.startsWith("$")) {
            name = name.substring(1);
        }

        if (name == null || name.isEmpty()) {
            return false;
        }

        lock.readLock().lock();
        try {
            for (Map<String, Variable> scope : scopes) {
                if (scope.containsKey(name)) {
                    return true;
                }
            }

            return false;
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get value of a variable.
     * Thread-safe operation.
     *
     * @param name Variable name (with or without $ prefix)
     * @return Variable value
     * @throws RuntimeException if variable is undefined
     */
    public Object getValue(String name) {
        return getVariable(name).getValue();
    }

    /**
     * Update an existing variable.
     * Thread-safe operation.
     *
     * @param name Variable name (with or without $ prefix)
     * @param value New value
     */
    public void updateVariable(String name, Object value) {
        // Remove $ prefix if present
        if (name != null && name.startsWith("$")) {
            name = name.substring(1);
        }

        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("Variable name cannot be null or empty");
        }

        lock.readLock().lock();
        try {
            // Search from current scope to global
            for (Map<String, Variable> scope : scopes) {
                if (scope.containsKey(name)) {
                    scope.get(name).setValue(value);
                    return;
                }
            }

            // If not found, create in current scope
            setVariable(name, value);
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get all variables in current scope.
     * Thread-safe operation.
     *
     * @return Copy of current scope variables
     */
    public Map<String, Variable> getCurrentScope() {
        lock.readLock().lock();
        try {
            return new HashMap<>(scopes.peek());
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Get all variables (all scopes combined).
     * Thread-safe operation.
     *
     * @return Map of all variables from all scopes
     */
    public Map<String, Variable> getAllVariables() {
        lock.readLock().lock();
        try {
            Map<String, Variable> all = new HashMap<>();

            // Iterate from global to current scope
            Iterator<Map<String, Variable>> it = scopes.descendingIterator();
            while (it.hasNext()) {
                all.putAll(it.next());
            }

            return all;
        } finally {
            lock.readLock().unlock();
        }
    }

    /**
     * Clear all variables.
     * Thread-safe operation.
     */
    public void clear() {
        lock.writeLock().lock();
        try {
            scopes.clear();
            scopes.push(new ConcurrentHashMap<>()); // Recreate global scope
        } finally {
            lock.writeLock().unlock();
        }
    }

    /**
     * Get number of scopes.
     * Thread-safe operation.
     *
     * @return Current scope depth
     */
    public int getScopeDepth() {
        lock.readLock().lock();
        try {
            return scopes.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    @Override
    public String toString() {
        lock.readLock().lock();
        try {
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
        } finally {
            lock.readLock().unlock();
        }
    }
}
