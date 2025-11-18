/**
 * DSL Runner for PomPP DSL v2.0
 *
 * Main entry point for executing DSL programs.
 *
 * Usage:
 *   java DSLRunner <script.pompp> [options]       # File mode
 *   java DSLRunner --interactive [options]        # Interactive REPL mode
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import parser.*;
import interpreter.*;
import visitor.DSLVisitor;
import bridge.PythonBridge;

import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;

public class DSLRunner {

    public static void main(String[] args) {
        boolean interactive = false;
        boolean debug = false;
        boolean dumpState = false;
        String pythonScriptsPath = null;
        String scriptPath = null;

        // Parse arguments
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--interactive":
                case "-i":
                    interactive = true;
                    break;
                case "--debug":
                    debug = true;
                    break;
                case "--dump-state":
                    dumpState = true;
                    break;
                case "--scripts-path":
                    if (i + 1 < args.length) {
                        pythonScriptsPath = args[++i];
                    }
                    break;
                case "--help":
                case "-h":
                    printHelp();
                    System.exit(0);
                    break;
                default:
                    if (!args[i].startsWith("-")) {
                        scriptPath = args[i];
                    } else {
                        System.err.println("Unknown option: " + args[i]);
                        System.exit(1);
                    }
            }
        }

        // Check usage
        if (!interactive && scriptPath == null) {
            System.err.println("Error: Either specify a script file or use --interactive mode");
            System.err.println();
            printHelp();
            System.exit(1);
        }

        // Default scripts path
        if (pythonScriptsPath == null) {
            try {
                Path currentPath = Paths.get("").toAbsolutePath();
                pythonScriptsPath = currentPath.getParent().getParent()
                                   .resolve("scripts").toString();
            } catch (Exception e) {
                pythonScriptsPath = "../../scripts";
            }
        }

        if (interactive) {
            runInteractive(pythonScriptsPath, debug, dumpState);
        } else {
            runFile(scriptPath, pythonScriptsPath, debug, dumpState);
        }
    }

    /**
     * Print help message
     */
    private static void printHelp() {
        System.out.println("PomPP DSL v2.0 Runner");
        System.out.println();
        System.out.println("Usage:");
        System.out.println("  DSLRunner <script.pompp> [options]    # Execute a DSL script file");
        System.out.println("  DSLRunner --interactive [options]     # Start interactive REPL");
        System.out.println();
        System.out.println("Options:");
        System.out.println("  -i, --interactive    Start interactive REPL mode");
        System.out.println("  --debug              Enable debug output");
        System.out.println("  --dump-state         Dump interpreter state after execution");
        System.out.println("  --scripts-path PATH  Path to Python scripts (default: ../../scripts)");
        System.out.println("  -h, --help           Show this help message");
        System.out.println();
        System.out.println("Interactive Commands:");
        System.out.println("  exit, quit           Exit the REPL");
        System.out.println("  help                 Show help");
        System.out.println("  clear                Clear screen");
        System.out.println("  state                Show interpreter state");
    }

    /**
     * Run interactive REPL mode.
     * MAJOR FIX for MAJOR-5: Use try-with-resources to close BufferedReader
     */
    private static void runInteractive(String pythonScriptsPath, boolean debug, boolean dumpState) {
        System.out.println("PomPP DSL v2.0 Interactive Shell");
        System.out.println("Type 'help' for help, 'exit' to quit");
        System.out.println();

        // Create interpreter (maintain state across commands)
        Interpreter interpreter = new Interpreter();
        interpreter.setDebugMode(debug);

        // Create Python bridge (handle IOException from validation)
        PythonBridge pythonBridge;
        try {
            pythonBridge = new PythonBridge(pythonScriptsPath);
        } catch (IOException e) {
            System.err.println("Failed to initialize Python bridge: " + e.getMessage());
            System.err.println("Check that the scripts path exists and is valid: " + pythonScriptsPath);
            System.exit(1);
            return;  // unreachable, but satisfies compiler
        }

        // MAJOR FIX: Use try-with-resources to ensure reader is closed
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(System.in))) {
            StringBuilder multiLineBuffer = new StringBuilder();
            int blockDepth = 0;  // Track nesting depth of IF/LOOP/FUNCTION blocks

            while (true) {
                try {
                    // Show prompt
                    String prompt = blockDepth > 0 ? "... " : ">>> ";
                    System.out.print(prompt);
                    System.out.flush();

                    // Read line
                    String line = reader.readLine();
                    if (line == null) {
                        break;  // EOF
                    }

                    line = line.trim();

                    // Handle empty lines
                    if (line.isEmpty()) {
                        if (blockDepth == 0) {
                            continue;
                        } else {
                            // Empty line in multi-line mode, just continue
                            multiLineBuffer.append("\n");
                            continue;
                        }
                    }

                    // Handle special commands (only when not in multi-line mode)
                    if (blockDepth == 0) {
                        if (line.equals("exit") || line.equals("quit")) {
                            if (dumpState) {
                                interpreter.dumpState();
                            }
                            System.out.println("Goodbye!");
                            break;
                        } else if (line.equals("help")) {
                            printInteractiveHelp();
                            continue;
                        } else if (line.equals("clear")) {
                            // ANSI clear screen
                            System.out.print("\033[H\033[2J");
                            System.out.flush();
                            continue;
                        } else if (line.equals("state")) {
                            interpreter.dumpState();
                            continue;
                        }
                    }

                    // Add line to buffer
                    if (multiLineBuffer.length() > 0) {
                        multiLineBuffer.append("\n");
                    }
                    multiLineBuffer.append(line);

                    // Check for block start/end keywords
                    String upperLine = line.toUpperCase();
                    if (upperLine.startsWith("IF ") || upperLine.startsWith("LOOP ") ||
                        upperLine.startsWith("FUNCTION ")) {
                        blockDepth++;
                    } else if (upperLine.startsWith("END IF") || upperLine.startsWith("END LOOP") ||
                               upperLine.startsWith("END FUNCTION")) {
                        blockDepth--;
                    }

                    // Execute when we have a complete statement
                    if (blockDepth == 0) {
                        String code = multiLineBuffer.toString();
                        multiLineBuffer.setLength(0);  // Clear buffer

                        try {
                            executeStatement(code, interpreter, pythonBridge);
                        } catch (Exception e) {
                            System.err.println("Error: " + e.getMessage());
                            if (debug) {
                                e.printStackTrace();
                            }
                        }
                    }

                } catch (IOException e) {
                    System.err.println("IO Error: " + e.getMessage());
                    break;
                }
            }
        } catch (IOException e) {
            // MAJOR FIX for MAJOR-6: Better error handling
            System.err.println("Failed to initialize input reader: " + e.getMessage());
            if (debug) {
                e.printStackTrace();
            }
            System.exit(1);
        }
    }

    /**
     * Execute a single statement or block in interactive mode
     */
    private static void executeStatement(String code, Interpreter interpreter, PythonBridge pythonBridge) {
        // Add newline at end if not present (required by grammar)
        if (!code.endsWith("\n")) {
            code += "\n";
        }

        // Create ANTLR input stream
        CharStream input = CharStreams.fromString(code);

        // Create lexer
        pompp_dsl_v2Lexer lexer = new pompp_dsl_v2Lexer(input);

        // Create token stream
        CommonTokenStream tokens = new CommonTokenStream(lexer);

        // Create parser
        pompp_dsl_v2Parser parser = new pompp_dsl_v2Parser(tokens);

        // Custom error handling for interactive mode
        parser.removeErrorListeners();
        final boolean[] hasError = {false};
        parser.addErrorListener(new BaseErrorListener() {
            @Override
            public void syntaxError(Recognizer<?, ?> recognizer,
                                  Object offendingSymbol,
                                  int line,
                                  int charPositionInLine,
                                  String msg,
                                  RecognitionException e) {
                hasError[0] = true;
                System.err.println("Syntax error: " + msg);
            }
        });

        // Parse the statement
        ParseTree tree = parser.program();

        if (hasError[0] || parser.getNumberOfSyntaxErrors() > 0) {
            return;  // Don't execute if there were parse errors
        }

        // Create visitor
        DSLVisitor visitor = new DSLVisitor(interpreter, pythonBridge);

        // Execute
        visitor.visit(tree);
    }

    /**
     * Print interactive help
     */
    private static void printInteractiveHelp() {
        System.out.println();
        System.out.println("PomPP DSL v2.0 Interactive Shell - Help");
        System.out.println();
        System.out.println("Special Commands:");
        System.out.println("  exit, quit    Exit the REPL");
        System.out.println("  help          Show this help");
        System.out.println("  clear         Clear the screen");
        System.out.println("  state         Show current interpreter state");
        System.out.println();
        System.out.println("DSL Features:");
        System.out.println("  Variables:    $x = 10");
        System.out.println("  Expressions:  $sum = $x + 20");
        System.out.println("  Print:        PRINT 'Hello World'");
        System.out.println("  Conditionals: IF ($x > 5) THEN ... END IF");
        System.out.println("  Loops:        LOOP $i IN 1 -> 10 DO ... END LOOP");
        System.out.println("  Objects:      CREATE MACHINE cluster1");
        System.out.println();
        System.out.println("Tips:");
        System.out.println("  - Multi-line statements (IF, LOOP) are automatically detected");
        System.out.println("  - Use >>> prompt for single-line, ... for continuation");
        System.out.println("  - Variables persist across statements");
        System.out.println();
    }

    /**
     * Run file-based mode.
     * MAJOR FIX for MAJOR-6: Improved error handling
     */
    private static void runFile(String scriptPath, String pythonScriptsPath,
                               boolean debug, boolean dumpState) {
        try {
            // Read script file
            String script = new String(Files.readAllBytes(Paths.get(scriptPath)));

            // Create ANTLR input stream
            CharStream input = CharStreams.fromString(script);

            // Create lexer
            pompp_dsl_v2Lexer lexer = new pompp_dsl_v2Lexer(input);

            // Create token stream
            CommonTokenStream tokens = new CommonTokenStream(lexer);

            // Create parser
            pompp_dsl_v2Parser parser = new pompp_dsl_v2Parser(tokens);

            // Add error listener
            parser.removeErrorListeners();
            parser.addErrorListener(new BaseErrorListener() {
                @Override
                public void syntaxError(Recognizer<?, ?> recognizer,
                                      Object offendingSymbol,
                                      int line,
                                      int charPositionInLine,
                                      String msg,
                                      RecognitionException e) {
                    String error = String.format("Syntax error at line %d:%d - %s",
                                                line, charPositionInLine, msg);
                    System.err.println(error);
                }
            });

            // Parse the script
            ParseTree tree = parser.program();

            if (parser.getNumberOfSyntaxErrors() > 0) {
                System.err.println("Parsing failed with " + parser.getNumberOfSyntaxErrors() + " syntax error(s)");
                System.exit(1);
            }

            // Create interpreter
            Interpreter interpreter = new Interpreter();
            interpreter.setDebugMode(debug);

            // Create Python bridge (handle IOException from validation)
            PythonBridge pythonBridge;
            try {
                pythonBridge = new PythonBridge(pythonScriptsPath);
            } catch (IOException e) {
                System.err.println("Failed to initialize Python bridge: " + e.getMessage());
                System.err.println("Check that the scripts path exists and is valid: " + pythonScriptsPath);
                if (debug) {
                    e.printStackTrace();
                }
                System.exit(1);
                return;  // unreachable, but satisfies compiler
            }

            // Create visitor
            DSLVisitor visitor = new DSLVisitor(interpreter, pythonBridge);

            // Execute the program
            long startTime = System.currentTimeMillis();

            try {
                visitor.visit(tree);
                long endTime = System.currentTimeMillis();

                System.out.println();
                System.out.println("Program executed successfully.");
                System.out.println("Execution time: " + (endTime - startTime) + " ms");

            } catch (Exception e) {
                System.err.println("Execution failed");
                System.err.println();
                System.err.println("Execution error: " + e.getMessage());
                if (debug) {
                    e.printStackTrace();
                }
                System.exit(1);
            }

            // Dump state if requested
            if (dumpState) {
                interpreter.dumpState();
            }

        } catch (IOException e) {
            System.err.println("Failed to read script file: " + e.getMessage());
            if (debug) {
                e.printStackTrace();
            }
            System.exit(1);
        } catch (Exception e) {
            System.err.println("Unexpected error: " + e.getMessage());
            if (debug) {
                e.printStackTrace();
            }
            System.exit(1);
        }
    }
}
