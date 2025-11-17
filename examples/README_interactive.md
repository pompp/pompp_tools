# PomPP DSL Interactive Mode Examples

This document demonstrates how to use the PomPP DSL v2.0 interactive REPL.

## Starting the REPL

```bash
cd src/dsl
./run-dsl.sh --interactive
```

Or use the short form:

```bash
./run-dsl.sh -i
```

## Example Sessions

### Session 1: Basic Variables and Math

```
>>> $x = 10
>>> $y = 20
>>> $sum = $x + $y
>>> PRINT 'Sum: '
Sum: >>> PRINT $sum
30.0>>> PRINT '\n'

```

### Session 2: Conditionals

```
>>> $temperature = 85.5
>>> IF ($temperature > 80) THEN
... PRINT 'Temperature is high: '
... PRINT $temperature
... PRINT '\n'
... END IF
Temperature is high: 85.5
```

### Session 3: Loops

```
>>> LOOP $i IN 1 -> 5 DO
... PRINT 'Iteration '
... PRINT $i
... PRINT '\n'
... END LOOP
Iteration 1
Iteration 2
Iteration 3
Iteration 4
Iteration 5
```

### Session 4: Object Management

```
>>> CREATE MACHINE hpc_cluster
>>> SET hpc_cluster POMPP_TOTAL_NODES 32
>>> SET hpc_cluster POMPP_NPKGS_PER_NODE 2
>>> GET hpc_cluster POMPP_TOTAL_NODES
32
>>> LIST ALL
Objects of type ALL:
  - hpc_cluster (MACHINE)
```

### Session 5: Complex Calculations

```
>>> $nodes = 16
>>> $cores_per_node = 24
>>> $threads_per_core = 2
>>> $total_threads = $nodes * $cores_per_node * $threads_per_core
>>> PRINT 'Total threads: '
Total threads: >>> PRINT $total_threads
768.0>>> PRINT '\n'

>>> $power_per_node = 150
>>> $total_power = $nodes * $power_per_node
>>> PRINT 'Total power: '
Total power: >>> PRINT $total_power
2400.0>>> PRINT ' W\n'
 W
```

### Session 6: Nested Conditionals

```
>>> $value = 75
>>> IF ($value > 50) THEN
... PRINT 'Value is high\n'
... IF ($value > 100) THEN
... PRINT 'Value is very high\n'
... ELSE
... PRINT 'Value is moderately high\n'
... END IF
... END IF
Value is high
Value is moderately high
```

## Special Commands

### Help Command

```
>>> help

PomPP DSL v2.0 Interactive Shell - Help

Special Commands:
  exit, quit    Exit the REPL
  help          Show this help
  clear         Clear the screen
  state         Show current interpreter state

DSL Features:
  Variables:    $x = 10
  Expressions:  $sum = $x + 20
  Print:        PRINT 'Hello World'
  Conditionals: IF ($x > 5) THEN ... END IF
  Loops:        LOOP $i IN 1 -> 10 DO ... END LOOP
  Objects:      CREATE MACHINE cluster1

Tips:
  - Multi-line statements (IF, LOOP) are automatically detected
  - Use >>> prompt for single-line, ... for continuation
  - Variables persist across statements
```

### State Command

```
>>> $x = 10
>>> $y = 20
>>> CREATE MACHINE test
>>> state

=== Interpreter State ===
Variables:
  $x = 10
  $y = 20

Objects:
  test (MACHINE)
```

### Clear Command

```
>>> clear
[Screen clears and cursor moves to top]
```

### Exit Command

```
>>> exit
Goodbye!
```

## Tips and Tricks

1. **State Persistence**: Variables and objects persist throughout the session
   ```
   >>> $x = 10
   >>> $y = $x + 5  # $x is still available
   >>> PRINT $y
   15.0
   ```

2. **Error Recovery**: Syntax errors don't exit the REPL
   ```
   >>> $x = 10 +
   Syntax error: mismatched input '<EOF>' expecting expression
   >>> $x = 10 + 5  # Try again
   >>> PRINT $x
   15.0
   ```

3. **Multi-line Editing**: The REPL automatically detects block statements
   - Starts with `IF`, `LOOP`, or `FUNCTION`: switches to multi-line mode
   - Shows `...` prompt for continuation
   - Executes when you type the matching `END` statement

4. **Experimenting with Features**: Test DSL features quickly
   ```
   >>> $test = 100 * 50
   >>> PRINT $test
   5000.0
   >>> IF ($test > 4000) THEN
   ... PRINT 'Big number!\n'
   ... END IF
   Big number!
   ```

5. **Building Scripts Incrementally**: Develop scripts piece by piece
   - Test individual statements
   - Build up complex logic
   - Copy working commands to a .pompp file when ready

## Debugging in Interactive Mode

Use `--debug` flag for detailed output:

```bash
./run-dsl.sh -i --debug
```

This shows additional information about variable assignments, object creation, etc.

## Limitations

- No command history (use arrow keys won't work in basic mode)
- No tab completion
- No syntax highlighting
- Multi-line editing is line-by-line only

For complex scripts, it's recommended to use file mode with a text editor.

## Use Cases

**Learning the DSL**: Try out syntax and features interactively

**Quick Calculations**: Use as a calculator for HPC planning
```
>>> $nodes = 100
>>> $cores = 24
>>> $total = $nodes * $cores
>>> PRINT $total
2400.0
```

**Testing Object Configuration**: Experiment with cluster configurations
```
>>> CREATE MACHINE test_cluster
>>> SET test_cluster POMPP_TOTAL_NODES 64
>>> GET test_cluster POMPP_TOTAL_NODES
64
```

**Prototyping Logic**: Test conditional logic before adding to scripts
```
>>> $power = 200
>>> $limit = 180
>>> IF ($power > $limit) THEN
... PRINT 'Over limit!\n'
... END IF
Over limit!
```
