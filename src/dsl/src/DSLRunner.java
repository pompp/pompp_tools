/**
 * DSL Runner for PomPP DSL v2.0
 *
 * Main entry point for executing DSL programs.
 *
 * Usage: java DSLRunner <script.pompp> [options]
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

public class DSLRunner {

    public static void main(String[] args) {
        if (args.length < 1) {
            System.err.println("Usage: DSLRunner <script.pompp> [options]");
            System.err.println();
            System.err.println("Options:");
            System.err.println("  --debug          Enable debug output");
            System.err.println("  --dump-state     Dump interpreter state after execution");
            System.err.println("  --scripts-path   Path to Python scripts (default: ../../scripts)");
            System.exit(1);
        }

        String scriptPath = args[0];
        boolean debug = false;
        boolean dumpState = false;
        String pythonScriptsPath = null;

        // Parse options
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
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
                default:
                    System.err.println("Unknown option: " + args[i]);
                    System.exit(1);
            }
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

        // logger.info("PomPP DSL v2.0 Runner");
        // logger.info("Script: {}", scriptPath);
        // logger.info("Python scripts path: {}", pythonScriptsPath);

        try {
            // Read script file
            String script = new String(Files.readAllBytes(Paths.get(scriptPath)));
            // logger.debug("Script length: {} characters", script.length());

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
                    System.err.println(error);
                }
            });

            // Parse the script
            // logger.info("Parsing script...");
            ParseTree tree = parser.program();

            if (parser.getNumberOfSyntaxErrors() > 0) {
                System.err.println("Parsing failed with " + parser.getNumberOfSyntaxErrors() + " syntax error(s)");
                System.exit(1);
            }

            // logger.info("Parsing complete, AST contains {} nodes", countNodes(tree));

            // Create interpreter
            Interpreter interpreter = new Interpreter();
            interpreter.setDebugMode(debug);

            // Create Python bridge
            PythonBridge pythonBridge = new PythonBridge(pythonScriptsPath);

            // Create visitor
            DSLVisitor visitor = new DSLVisitor(interpreter, pythonBridge);

            // Execute the program
            // logger.info("Executing program...");
            long startTime = System.currentTimeMillis();

            try {
                visitor.visit(tree);
                long endTime = System.currentTimeMillis();

                // logger.info("Execution complete in {} ms", endTime - startTime);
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
            System.err.println("Failed to read script file");
            System.err.println("Error reading file: " + e.getMessage());
            System.exit(1);
        } catch (Exception e) {
            System.err.println("Unexpected error");
            System.err.println("Unexpected error: " + e.getMessage());
            if (debug) {
                e.printStackTrace();
            }
            System.exit(1);
        }
    }

    /**
     * Count nodes in parse tree (for debugging)
     */
    private static int countNodes(ParseTree tree) {
        int count = 1;
        for (int i = 0; i < tree.getChildCount(); i++) {
            count += countNodes(tree.getChild(i));
        }
        return count;
    }

    /**
     * Print parse tree (for debugging)
     */
    private static void printTree(ParseTree tree, pompp_dsl_v2Parser parser, int indent) {
        for (int i = 0; i < indent; i++) {
            System.out.print("  ");
        }

        if (tree instanceof TerminalNode) {
            System.out.println(tree.getText());
        } else {
            System.out.println(parser.getRuleNames()[((RuleContext) tree).getRuleIndex()]);
            for (int i = 0; i < tree.getChildCount(); i++) {
                printTree(tree.getChild(i), parser, indent + 1);
            }
        }
    }
}
