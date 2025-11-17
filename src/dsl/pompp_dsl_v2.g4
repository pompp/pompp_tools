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
// - Modeling: TRAIN, PREDICT, EVALUATE (linear, polynomial, ML)
// - Power knobs: SET_FREQ, SET_POWER_CAP, SET_GOVERNOR
// - Visualization: PLOT, CHART, DASHBOARD
// - Data collection: SAMPLE, MONITOR
// - Better error handling
// - Function/procedure definitions

grammar pompp_dsl_v2;

// Top-level program
program : ( statement | NL )* EOF ;

// All statement types
statement
    : simpleStatement NL
    | blockStatement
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
    | modelStatement
    | powerKnobStatement
    | visualizationStatement
    | dataStatement
    ;

blockStatement
    : loopStatement
    | conditionalStatement
    | functionStatement
    | monitorStatement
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

// Modeling statements (NEW in v2.0)
modelStatement
    : trainStatement
    | predictStatement
    | evaluateStatement
    | saveModelStatement
    | loadModelStatement
    | compareModelsStatement
    ;

trainStatement
    : 'TRAIN' 'MODEL' object modelType 'FROM' expression ( 'FEATURES' featureList )? ( 'TARGET' expression )? ( 'OPTIONS' modelOptions )?
    ;

predictStatement
    : 'PREDICT' Variable 'USING' object 'WITH' expression
    ;

evaluateStatement
    : 'EVALUATE' object 'ON' expression ( 'METRICS' metricList )?
    ;

saveModelStatement
    : 'SAVE' 'MODEL' object 'TO' expression
    ;

loadModelStatement
    : 'LOAD' 'MODEL' object 'FROM' expression
    ;

compareModelsStatement
    : 'COMPARE' 'MODELS' objectList ( 'ON' expression )? ( 'SHOW' compareMetric )?
    ;

modelType
    : 'LINEAR'                                            // Linear regression
    | 'POLYNOMIAL' ( 'DEGREE' Integer )?                 // Polynomial regression
    | 'RIDGE' ( 'ALPHA' Floating )?                      // Ridge regression
    | 'LASSO' ( 'ALPHA' Floating )?                      // Lasso regression
    | 'RF'                                                // Random Forest
    | 'GBM'                                               // Gradient Boosting
    | 'SVR'                                               // Support Vector Regression
    | 'NN' nnArchitecture?                               // Neural Network
    ;

nnArchitecture
    : 'LAYERS' '[' Integer ( ',' Integer )* ']'
    ;

featureList
    : expression ( ',' expression )*
    ;

metricList
    : Identifier ( ',' Identifier )*
    ;

objectList
    : object ( ',' object )*
    ;

compareMetric
    : 'MSE' | 'RMSE' | 'MAE' | 'R2' | 'ALL'
    ;

modelOptions
    : '{' modelOption ( ',' modelOption )* '}'
    ;

modelOption
    : Identifier '=' expression
    ;

// Power knob manipulation (NEW in v2.0)
powerKnobStatement
    : setFreqStatement
    | setPowerCapStatement
    | setGovernorStatement
    | setCoreStatement
    | setAffinityStatement
    ;

setFreqStatement
    : 'SET_FREQ' ( nodeSpec )? expression ( 'MHZ' | 'GHZ' )
    ;

setPowerCapStatement
    : 'SET_POWER_CAP' ( nodeSpec )? powerDomain expression ( 'WATTS' | 'W' )
    ;

setGovernorStatement
    : 'SET_GOVERNOR' ( nodeSpec )? governor
    ;

setCoreStatement
    : 'SET_CORES' ( nodeSpec )? coreAction expression
    ;

setAffinityStatement
    : 'SET_AFFINITY' processSpec coreSpec
    ;

nodeSpec
    : 'NODE' expression
    | 'NODES' expression
    | 'ALL_NODES'
    ;

powerDomain
    : 'PKG' | 'PACKAGE'
    | 'DRAM' | 'MEMORY'
    | 'PP0' | 'CORE'
    | 'PP1' | 'GPU'
    | 'PSYS' | 'PLATFORM'
    ;

governor
    : 'PERFORMANCE'
    | 'POWERSAVE'
    | 'ONDEMAND'
    | 'CONSERVATIVE'
    | 'USERSPACE'
    | 'SCHEDUTIL'
    ;

coreAction
    : 'ONLINE' | 'OFFLINE' | 'ACTIVE'
    ;

processSpec
    : 'PROCESS' expression
    | 'THREAD' expression
    ;

coreSpec
    : 'CORE' expression
    | 'CORES' expression
    | 'SOCKET' expression
    ;

// Visualization statements (NEW in v2.0)
visualizationStatement
    : plotStatement
    | chartStatement
    | dashboardStatement
    | exportStatement
    ;

plotStatement
    : 'PLOT' plotType expression ( 'VS' expression )? ( 'TITLE' expression )? ( 'SAVE' expression )?
    ;

chartStatement
    : 'CHART' chartType dataSource ( 'TITLE' expression )? ( 'LABELS' labelList )? ( 'SAVE' expression )?
    ;

dashboardStatement
    : 'DASHBOARD' Identifier 'WITH' widgetList ( 'LAYOUT' layoutSpec )? ( 'REFRESH' expression )?
    ;

exportStatement
    : 'EXPORT' dataSource 'TO' expression ( 'FORMAT' exportFormat )?
    ;

plotType
    : 'LINE'
    | 'SCATTER'
    | 'BAR'
    | 'HISTOGRAM'
    | 'HEATMAP'
    | 'CONTOUR'
    | 'PARETO'
    ;

chartType
    : 'PIE'
    | 'DONUT'
    | 'TIMELINE'
    | 'GANTT'
    ;

dataSource
    : expression
    | 'CURRENT_METRICS'
    | 'HISTORY'
    ;

labelList
    : expression ( ',' expression )*
    ;

widgetList
    : widget ( ',' widget )*
    ;

widget
    : plotType expression
    | 'METRIC' expression
    | 'GAUGE' expression
    | 'TABLE' expression
    ;

layoutSpec
    : 'GRID' Integer 'x' Integer
    | 'ROWS' Integer
    | 'COLS' Integer
    ;

exportFormat
    : 'CSV'
    | 'JSON'
    | 'XML'
    | 'PARQUET'
    | 'PNG'
    | 'SVG'
    | 'PDF'
    ;

// Data collection statements (NEW in v2.0)
dataStatement
    : sampleStatement
    | collectStatement
    | aggregateStatement
    ;

sampleStatement
    : 'SAMPLE' metricType ( 'FROM' nodeSpec )? ( 'INTERVAL' expression )? ( 'DURATION' expression )? ( 'INTO' Variable )?
    ;

collectStatement
    : 'COLLECT' metricList ( 'FROM' nodeSpec )? ( 'INTO' Variable )?
    ;

aggregateStatement
    : 'AGGREGATE' Variable 'USING' aggregateFunc ( 'INTO' Variable )?
    ;

metricType
    : 'POWER'
    | 'ENERGY'
    | 'FREQUENCY'
    | 'TEMPERATURE'
    | 'UTILIZATION'
    | 'PERFORMANCE'
    | 'INSTRUCTIONS'
    | 'CYCLES'
    | 'IPC'
    | 'CACHE_MISSES'
    | 'MEMORY_BW'
    | 'ALL_METRICS'
    ;

aggregateFunc
    : 'MEAN' | 'AVG' | 'AVERAGE'
    | 'SUM' | 'TOTAL'
    | 'MIN' | 'MINIMUM'
    | 'MAX' | 'MAXIMUM'
    | 'MEDIAN'
    | 'STDDEV' | 'STD'
    | 'PERCENTILE' expression
    ;

// Monitoring block (NEW in v2.0)
monitorStatement
    : 'MONITOR' metricType ( 'FROM' nodeSpec )? 'DO' NL
        statement*
      'END' 'MONITOR' NL
    ;

// Conditional statement
conditionalStatement
    : 'IF' '(' expression ')' 'THEN' NL
        statement*
      ( 'ELSE' 'IF' '(' expression ')' 'THEN' NL
        statement* )*
      ( 'ELSE' NL
        statement* )?
      'END' 'IF' NL
    ;

// Enhanced loop statement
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

// Function/procedure definition
functionStatement
    : 'FUNCTION' Identifier '(' parameterList? ')' ( 'RETURNS' Variable )? NL
        statement*
      ( 'RETURN' expression NL )?
      'END' 'FUNCTION' NL
    ;

parameterList
    : Variable ( ',' Variable )*
    ;

// Expressions
expression
    : primary                                             // Primary expressions
    | expression op=( '*' | '/' | '%' ) expression       // Multiplicative
    | expression op=( '+' | '-' ) expression             // Additive
    | expression op=( '==' | '!=' | '<' | '>' | '<=' | '>=' ) expression  // Relational
    | expression op=( '&&' | '||' ) expression           // Logical
    | '!' expression                                      // Logical NOT
    | '-' expression                                      // Unary minus
    | '(' expression ')'                                  // Parentheses
    | functionCall                                        // Function call
    | arrayLiteral                                        // Array literal
    | dictLiteral                                         // Dictionary literal
    ;

primary
    : Integer                                             // Integer literal
    | Floating                                            // Float literal
    | StringLiteral                                       // String literal
    | Absolute_Path                                       // Path literal
    | Variable                                            // Variable reference
    | object                                              // Object reference
    | Options                                             // Options literal
    | 'TRUE' | 'FALSE'                                    // Boolean literals
    | 'NULL' | 'NONE'                                     // Null literal
    ;

functionCall
    : Identifier '(' ( expression ( ',' expression )* )? ')'
    ;

arrayLiteral
    : '[' ( expression ( ',' expression )* )? ']'
    ;

dictLiteral
    : '{' ( dictEntry ( ',' dictEntry )* )? '}'
    ;

dictEntry
    : expression ':' expression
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
    | 'EXEC_ARGS'
    | 'NUM_OF_THREADS'
    | 'ELAPSED_TIME'
    | 'ITERATIONS'
    | 'PVT_PATH'
    | 'MODULE_POWER'
    | 'CONTROL_MODE'
    | 'PROFILE_NAME'
    | 'WORK_DIR'
    | 'JOB_NAME'
    | 'WALLTIME'
    | 'QUEUE'
    | 'SCHEDULER'
    | 'NUM_NODES'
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
