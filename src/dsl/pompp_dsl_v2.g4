// /*
//  * The PomPP software including libraries and tools is developed by the
//  * PomPP (Power Management Framework for Post-Petascale Supercomputers)
//  * research project supported by the JST, CREST research program.
//  * The copyrights for code used under license from other parties are
//  * included in the corresponding files.
//  *
//  * Copyright (c) 2024, The PomPP research team.
//  */

// POMPP DSL Grammar v2.0
// November 17, 2024
//
// Major enhancements over v0.83:
// - Variables and expressions
// - Conditional statements (IF/ELSE)
// - Enhanced loop syntax with named variables
// - String interpolation
// - Better error handling
// - Function/procedure definitions

grammar pompp_dsl_v2;

// Top-level program
program : statement* EOF ;

// All statement types
statement
    : simpleStatement NL
    | blockStatement
    | commentStatement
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
    | assignStatement
    | printStatement
    ;

blockStatement
    : loopStatement
    | conditionalStatement
    | functionStatement
    ;

// Variable assignment
assignStatement
    : Variable '=' expression
    ;

// Print statement for debugging
printStatement
    : 'PRINT' expression
    ;

// Object management statements (compatible with v0.83)
createStatement : 'CREATE' Type object ;
deleteStatement : 'DELETE' object ;
addStatement : 'ADD' object Property expression ;
removeStatement : 'REMOVE' object Property ;

listStatement : 'LIST' ( Type | 'ALL' ) ;
getStatement : 'GET' object ( Property | 'ALL' ) ;
setStatement : 'SET' object Property expression ;

switchStatement : 'SWITCH' object ;
submitStatement : 'SUBMIT' object ;

insertStatement : 'INSERT' expression Integer Source_Language ( POMPP_Library_Call_App | POMPP_Library_Call_Sec expression ) ;
commentOutStatement : 'COMMENTOUT' expression Integer Source_Language ;

// Conditional statement (NEW in v2.0)
conditionalStatement
    : 'IF' '(' expression ')' 'THEN' NL
        statement*
      ( 'ELSE' NL
        statement* )?
      'END' 'IF' NL
    ;

// Enhanced loop statement (NEW in v2.0)
loopStatement
    : 'LOOP' Variable loopRange 'DO' NL
        statement*
      'END' 'LOOP' NL
    ;

loopRange
    : 'IN' expression '->' expression                    // Range loop: IN 1 -> 10
    | 'IN' expression                                     // Iteration count: IN 10
    | 'OVER' expression                                   // Iterate over array/list
    ;

// Function/procedure definition (NEW in v2.0)
functionStatement
    : 'FUNCTION' Identifier '(' parameterList? ')' NL
        statement*
      'END' 'FUNCTION' NL
    ;

parameterList
    : Variable ( ',' Variable )*
    ;

// Expressions (NEW in v2.0)
expression
    : primary                                             // Primary expressions
    | expression op=( '*' | '/' | '%' ) expression       // Multiplicative
    | expression op=( '+' | '-' ) expression             // Additive
    | expression op=( '==' | '!=' | '<' | '>' | '<=' | '>=' ) expression  // Relational
    | expression op=( '&&' | '||' ) expression           // Logical
    | '!' expression                                      // Logical NOT
    | '(' expression ')'                                  // Parentheses
    | functionCall                                        // Function call
    ;

primary
    : Integer                                             // Integer literal
    | Floating                                            // Float literal
    | StringLiteral                                       // String literal
    | Absolute_Path                                       // Path literal
    | Variable                                            // Variable reference
    | object                                              // Object reference
    | Options                                             // Options literal
    ;

functionCall
    : Identifier '(' ( expression ( ',' expression )* )? ')'
    ;

// Types and properties (compatible with v0.83)
Type : 'MACHINE' | 'JOB' | 'MODEL' ;

Property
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
    ;

Source_Language : 'C' | 'Fortran' ;

POMPP_Library_Call_App : 'POMPP_Init' | 'POMPP_Finalize' ;
POMPP_Library_Call_Sec : 'POMPP_Start_Sec' | 'POMPP_Stop_Sec' ;

// Object reference
object : Identifier | arrayAccessor ;

// Array accessor
arrayAccessor : Identifier '[' expression ']' ;

// Literals
Integer
    : [0-9]+
    ;

Floating
    : [0-9]+ '.' [0-9]+
    | [0-9]+ '.' [0-9]+ ( 'e' | 'E' ) ( '+' | '-' )? [0-9]+
    ;

StringLiteral
    : '\'' ( ~['\r\n] | '\\' . )* '\''                    // Single-quoted string
    | '"' ( ~["\r\n] | '\\' . )* '"'                      // Double-quoted string (for backwards compat)
    ;

Absolute_Path
    : '/' ( [a-zA-Z0-9_.-]+ '/' )* [a-zA-Z0-9_.-]+
    | '/' ( [a-zA-Z0-9_.-]+ '/' )*
    ;

// Options (backwards compatibility)
Options
    : '"' ~["\r\n]* '"'
    ;

// Variable (starts with $)
Variable
    : '$' [a-zA-Z_][a-zA-Z0-9_]*
    ;

// Identifier (for object names, function names)
Identifier
    : [a-zA-Z_][a-zA-Z0-9_]*
    ;

// Comments
commentStatement
    : LINE_COMMENT
    | BLOCK_COMMENT
    ;

LINE_COMMENT
    : '#' ~[\r\n]* -> skip
    ;

BLOCK_COMMENT
    : '/*' .*? '*/' -> skip
    ;

// Whitespace
NL  : '\r'? '\n' ;
WS  : [ \t]+ -> skip ;
