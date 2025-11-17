// /*
//  * The PomPP software including libraries and tools is developed by the
//  * PomPP (Power Management Framework for Post-Petascale Supercomputers)
//  * research project supported by the JST, CREST research program.
//  * The copyrights for code used under license from other parties are
//  * included in the corresponding files.
//  *
//  * Copyright (c) 2017-2024, The PomPP research team.
//  */

// POMPP DSL Grammar v2.0 (Proposed)
// Based on v0.83 with significant enhancements
// Backwards compatible with v0.83 syntax

grammar pompp_dsl_v2;

// ========================================================================
// Program Structure
// ========================================================================

program : statement* EOF ;

statement
    : simpleStatement NL
    | compoundStatement
    | blockComment
    ;

simpleStatement
    : createStatement
    | deleteStatement
    | addStatement
    | removeStatement
    | listStatement
    | getStatement
    | setStatement
    | switchStatement
    | submitStatement
    | insertStatement
    | commentOutStatement
    | varDeclaration
    | assignment
    | expression
    | waitStatement
    | dependsStatement
    | analyzeStatement
    | compareStatement
    | reportStatement
    | loadStatement
    | saveStatement
    | printStatement
    ;

compoundStatement
    : loopStatement
    | ifStatement
    | tryStatement
    | sweepStatement
    | forEachStatement
    ;

// ========================================================================
// Variable Declarations and Assignments
// ========================================================================

varDeclaration : 'VAR' Identifier '=' expression ;
assignment : Identifier '=' expression ;

// ========================================================================
// Object Management Statements (v0.83 compatible)
// ========================================================================

createStatement : 'CREATE' Type object ;
deleteStatement : 'DELETE' object ;
addStatement : 'ADD' object Property expression ;
removeStatement : 'REMOVE' object Property ;

listStatement : 'LIST' ( Type | 'ALL' ) ( 'WHERE' condition )? ;
getStatement : 'GET' object ( Property | 'ALL' ) ;
setStatement : 'SET' object Property expression ;

switchStatement : 'SWITCH' object ;
submitStatement : 'SUBMIT' object ( 'ASYNC' )? ( 'AS' Identifier )? ;

insertStatement
    : 'INSERT' Absolute_Path expression Source_Language
      ( POMPP_Library_Call_App | POMPP_Library_Call_Sec expression )
    ;

commentOutStatement : 'COMMENTOUT' Absolute_Path expression Source_Language ;

// ========================================================================
// New HPC-Specific Statements
// ========================================================================

// Job dependencies
dependsStatement : 'DEPENDS' object 'ON' objectList ;
waitStatement : 'WAIT' 'FOR' objectList ( 'TIMEOUT' expression )? ;

// Result analysis
analyzeStatement
    : 'ANALYZE' object
      ( 'METRIC' metricList )?
      ( 'OUTPUT' Absolute_Path )?
    ;

compareStatement
    : 'COMPARE' objectList
      'METRIC' metricList
      ( 'OUTPUT' Absolute_Path )?
    ;

reportStatement
    : 'REPORT' object
      ( 'TEMPLATE' Absolute_Path )?
      ( 'FORMAT' reportFormat )?
      ( 'OUTPUT' Absolute_Path )?
    ;

// Job arrays and batch operations
createJobArray : 'CREATE' 'JOBARRAY' Identifier '[' expression ']' ;
submitJobArray : 'SUBMIT' 'JOBARRAY' Identifier ;

// State management
saveStatement : 'SAVE' 'STATE' ( 'TO' Absolute_Path )? ;
loadStatement : 'LOAD' 'STATE' 'FROM' Absolute_Path ;

// Output
printStatement : 'PRINT' expression ;

// ========================================================================
// Control Flow Statements
// ========================================================================

// Enhanced loop with accessible counter
loopStatement
    : 'LOOP' Identifier 'IN' expression '->' expression ( ':' expression )? 'DO' NL
      statement*
      'END' 'LOOP' NL
    ;

// If-then-else
ifStatement
    : 'IF' condition 'THEN' NL
      statement*
      ( 'ELIF' condition 'THEN' NL
        statement* )*
      ( 'ELSE' NL
        statement* )?
      'END' 'IF' NL
    ;

// Try-catch error handling
tryStatement
    : 'TRY' NL
      statement*
      'CATCH' Identifier NL
      statement*
      ( 'FINALLY' NL
        statement* )?
      'END' 'TRY' NL
    ;

// Parameter sweep
sweepStatement
    : 'SWEEP' Identifier 'IN' range ( ',' Identifier 'IN' range )* 'DO' NL
      statement*
      'END' 'SWEEP' NL
    ;

// For-each over collections
forEachStatement
    : 'FOREACH' Identifier 'IN' expression 'DO' NL
      statement*
      'END' 'FOREACH' NL
    ;

// ========================================================================
// Expressions
// ========================================================================

expression
    : literal                                          # LiteralExpr
    | Identifier                                       # IdentifierExpr
    | object                                           # ObjectExpr
    | functionCall                                     # FunctionCallExpr
    | '(' expression ')'                              # ParenExpr
    | expression '[' expression ']'                   # ArrayAccessExpr
    | expression '.' Identifier                       # MemberAccessExpr
    | '-' expression                                  # UnaryMinusExpr
    | 'NOT' expression                                # NotExpr
    | expression ('*' | '/' | '%') expression        # MultiplicativeExpr
    | expression ('+' | '-') expression              # AdditiveExpr
    | expression ('..' | '...') expression           # RangeExpr
    | expression comparison expression                # ComparisonExpr
    | expression ('AND' | 'OR') expression           # LogicalExpr
    | arrayLiteral                                    # ArrayLiteralExpr
    | objectLiteral                                   # ObjectLiteralExpr
    ;

literal
    : Integer
    | Floating
    | String
    | Absolute_Path
    | Boolean
    ;

arrayLiteral : '[' ( expression ( ',' expression )* )? ']' ;

objectLiteral : '{' ( objectEntry ( ',' objectEntry )* )? '}' ;
objectEntry : Identifier ':' expression ;

functionCall : Identifier '(' ( expression ( ',' expression )* )? ')' ;

// ========================================================================
// Conditions
// ========================================================================

condition
    : expression                                       # ExprCondition
    | condition ('AND' | 'OR') condition              # LogicalCondition
    | 'NOT' condition                                  # NotCondition
    | '(' condition ')'                               # ParenCondition
    ;

comparison : '==' | '!=' | '<' | '>' | '<=' | '>=' | 'IN' | 'CONTAINS' ;

// ========================================================================
// Supporting Rules
// ========================================================================

range : expression '->' expression ( ':' expression )? ;

objectList : object ( ',' object )* ;

metricList : Property ( ',' Property )* ;

reportFormat : 'TEXT' | 'CSV' | 'JSON' | 'HTML' | 'PDF' ;

// ========================================================================
// Types and Properties (v0.83 compatible + extensions)
// ========================================================================

Type
    : 'MACHINE'
    | 'JOB'
    | 'MODEL'
    | 'JOBARRAY'
    | 'WORKFLOW'
    ;

Property
    // Original properties
    : 'OBJECT_TYPE'
    | 'JOB_TYPE'
    | 'MODEL_PATH'
    | 'MODEL_TO_USE'
    | 'OPTIONS'
    | 'EXEC_PATH'
    | 'NUM_OF_THREADS'
    | 'ELAPSED_TIME'
    | 'ITERATIONS'
    | 'PVT_PATH'
    | 'MODULE_POWER'
    | 'CONTROL_MODE'
    | 'PROFILE_NAME'
    | 'POMPP_NPKGS_PER_NODE'
    | 'POMPP_NCORES_PER_PKG'
    | 'POMPP_TOTAL_NODES'
    | 'POMPP_MAX_FREQ'
    | 'POMPP_MIN_FREQ'
    | 'POMPP_PKG_TDP'
    | 'POMPP_DRAM_TDP'
    | 'POMPP_PKG_MIN'
    | 'POMPP_DRAM_MIN'
    | 'POMPP_MODULE_MIN'
    // New properties
    | 'STATUS'
    | 'JOB_ID'
    | 'EXIT_CODE'
    | 'START_TIME'
    | 'END_TIME'
    | 'ENERGY_CONSUMED'
    | 'AVG_POWER'
    | 'PEAK_POWER'
    | 'EFFICIENCY'
    | 'DEPENDS_ON'
    ;

Source_Language : 'C' | 'Fortran' | 'C++' | 'Python' ;

POMPP_Library_Call_App : 'POMPP_Init' | 'POMPP_Finalize' ;
POMPP_Library_Call_Sec : 'POMPP_Start_Sec' | 'POMPP_Stop_Sec' ;

// ========================================================================
// Lexical Rules
// ========================================================================

// Enhanced numeric literals
Integer
    : [+-]? Digit+
    | [+-]? '0x' HexDigit+       // Hexadecimal
    | [+-]? '0b' BinDigit+       // Binary
    ;

Floating
    : [+-]? Digit+ '.' Digit* Exponent?
    | [+-]? '.' Digit+ Exponent?
    | [+-]? Digit+ Exponent
    ;

fragment Digit : [0-9] ;
fragment HexDigit : [0-9a-fA-F] ;
fragment BinDigit : [01] ;
fragment Exponent : [eE] [+-]? Digit+ ;

// Boolean
Boolean : 'TRUE' | 'FALSE' ;

// Enhanced strings
String
    : UnquotedString
    | QuotedString
    ;

fragment UnquotedString : [-.:a-zA-Z0-9_]+ ;

fragment QuotedString
    : '"' ( EscapeSequence | ~["\\] )* '"'
    | '\'' ( EscapeSequence | ~['\\] )* '\''
    ;

fragment EscapeSequence
    : '\\' ['"\\nrtbf]
    | '\\u' HexDigit HexDigit HexDigit HexDigit
    ;

// Paths (enhanced to support spaces in quotes)
Absolute_Path
    : '/' PathComponent ( '/' PathComponent )*
    ;

fragment PathComponent
    : [-.:a-zA-Z0-9_]+
    | '"' ( EscapeSequence | ~["\\] )+ '"'
    ;

// Identifiers (for variables)
Identifier : [a-zA-Z_] [a-zA-Z0-9_]* ;

// Options (deprecated in favor of quoted strings, kept for compatibility)
Options : '"' ~('\r' | '\n')* '"' ;

// Objects
object
    : String
    | arrayAccessor
    | Identifier
    ;

arrayAccessor : ( String | Identifier ) arrayNotation ;
arrayNotation : '[' expression ']' ;

// ========================================================================
// Comments and Whitespace
// ========================================================================

// Line comments
LINE_COMMENT : '#' ~[\r\n]* -> skip ;

// Block comments (new)
blockComment : '/*' .*? '*/' ;
BLOCK_COMMENT : '/*' .*? '*/' -> skip ;

// Newlines (significant in this grammar)
NL : '\r'? '\n' ;

// Whitespace
WS : [ \t]+ -> skip ;

// ========================================================================
// Built-in Functions (for expression evaluation)
// ========================================================================

// These would be implemented in the interpreter:
// - min(a, b, ...) - minimum value
// - max(a, b, ...) - maximum value
// - abs(x) - absolute value
// - round(x) - round to nearest integer
// - ceil(x) - ceiling
// - floor(x) - floor
// - sqrt(x) - square root
// - pow(x, y) - power
// - len(array) - array length
// - range(start, end, step) - generate range
// - concat(s1, s2, ...) - concatenate strings
// - format(template, args...) - format string
// - exists(object) - check if object exists
// - get_property(object, property) - get property value
// - set_property(object, property, value) - set property value

// ========================================================================
// Example Usage (in comments for reference)
// ========================================================================

/*

# Enhanced DSL Examples

## Variables and Expressions

VAR base_power = 85.0
VAR num_nodes = 64
VAR power_step = 5.0

# Use in calculations
VAR total_power = base_power * num_nodes
VAR max_power = base_power + power_step * 3

## Conditionals

IF num_nodes > 100 THEN
    SET my_job CONTROL_MODE rapl
ELIF num_nodes > 50 THEN
    SET my_job CONTROL_MODE freq
ELSE
    PRINT "Too few nodes for optimization"
END IF

## Enhanced Loops

LOOP i IN 1 -> 10 DO
    CREATE JOB job_$i
    SET job_$i MODULE_POWER (base_power + i * power_step)
END LOOP

## Parameter Sweeps

SWEEP power IN 70.0 -> 100.0 : 5.0,
      threads IN [64, 128, 256, 512]
DO
    VAR job_name = concat("opt_", power, "_", threads)
    CREATE JOB $job_name
    SET $job_name MODULE_POWER $power
    SET $job_name NUM_OF_THREADS $threads
    SUBMIT $job_name ASYNC
END SWEEP

## Job Dependencies

CREATE JOB calibrate
SET calibrate JOB_TYPE CALIBRATION
SUBMIT calibrate AS cal_id

CREATE JOB profile
SET profile JOB_TYPE PROFILING
DEPENDS profile ON calibrate
WAIT FOR calibrate TIMEOUT 3600
SUBMIT profile

## Error Handling

TRY
    SUBMIT risky_job
CATCH error
    PRINT "Job submission failed: $error"
    DELETE risky_job
FINALLY
    SAVE STATE
END TRY

## Result Analysis

ANALYZE optimize_job METRIC ELAPSED_TIME,ENERGY_CONSUMED OUTPUT results.txt

COMPARE job1,job2,job3 METRIC MODULE_POWER,EFFICIENCY OUTPUT comparison.csv

REPORT optimize_job TEMPLATE template.html FORMAT HTML OUTPUT report.html

## For-Each Loops

VAR machines = ["cluster1", "cluster2", "cluster3"]
FOREACH machine IN $machines DO
    SWITCH $machine
    SUBMIT calibration_job
END FOREACH

## Arrays and Objects

VAR power_configs = [70.0, 75.0, 80.0, 85.0, 90.0]
VAR job_config = {
    threads: 256,
    power: 85.0,
    mode: "rapl"
}

FOREACH power IN $power_configs DO
    CREATE JOB sweep_$power
    SET sweep_$power MODULE_POWER $power
END FOREACH

*/
