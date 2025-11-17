// /*
//  * The PomPP software including libraries and tools is developed by the
//  * PomPP (Power Management Framework for Post-Petascale Supercomputers)
//  * research project supported by the JST, CREST research program.
//  * The copyrights for code used under license from other parties are
//  * included in the corresponding files.
//  *
//  * Copyright (c) 2017-2024, The PomPP research team.
//  */

import org.antlr.v4.runtime.*;
import org.antlr.v4.runtime.tree.*;

import java.io.*;
import java.util.logging.*;
import java.util.Date;

/**
 * PomPP DSL Main Interpreter
 *
 * Version 2.0 - Modernized for 2024+ HPC systems
 * - Added environment validation
 * - Added logging framework
 * - Added error handling
 * - Fixed job submission
 *
 * @version 2.0
 * @since 2024-11-17
 */
public class pompp_dsl_v2 {
	private static final Logger logger = Logger.getLogger(pompp_dsl_v2.class.getName());

	public static void main(String[] args) {
		// Setup logging
		setupLogging();

		logger.info("=".repeat(60));
		logger.info("PomPP Tools DSL v2.0 - Modernized Edition");
		logger.info("Copyright (c) 2017-2024, The PomPP research team");
		logger.info("=".repeat(60));

		try {
			// Validate environment
			logger.info("Validating environment...");
			PomppEnvironment.initialize();

			// Get input source
			InputStream is = args.length > 0 ? new FileInputStream(args[0]) : System.in;
			if (args.length > 0) {
				logger.info("Reading DSL script: " + args[0]);
			} else {
				logger.info("Reading DSL script from standard input");
			}

			// Parse and execute
			logger.info("Parsing DSL script...");
			ANTLRInputStream ais = new ANTLRInputStream(is);
			pompp_dslLexer lexer = new pompp_dslLexer(ais);
			CommonTokenStream tokens = new CommonTokenStream(lexer);
			pompp_dslParser parser = new pompp_dslParser(tokens);

			// Add error listener
			parser.removeErrorListeners();
			parser.addErrorListener(new BaseErrorListener() {
				@Override
				public void syntaxError(Recognizer<?, ?> recognizer,
				                       Object offendingSymbol,
				                       int line, int charPositionInLine,
				                       String msg, RecognitionException e) {
					logger.severe("Syntax error at line " + line + ":" + charPositionInLine + " - " + msg);
				}
			});

			ParseTree tree = parser.statements();

			// Walk the tree with listener
			logger.info("Executing DSL commands...");
			ParseTreeWalker walker = new ParseTreeWalker();
			statementsListener POMPP_DSL_Implementation = new statementsListener(parser);
			walker.walk(POMPP_DSL_Implementation, tree);

			logger.info("DSL execution completed successfully");
			System.exit(0);

		} catch (PomppEnvironmentException e) {
			logger.severe("Environment validation failed: " + e.getMessage());
			System.err.println("\nERROR: " + e.getMessage());
			System.exit(1);

		} catch (FileNotFoundException e) {
			logger.severe("Input file not found: " + e.getMessage());
			System.err.println("\nERROR: File not found: " + e.getMessage());
			System.exit(1);

		} catch (IOException e) {
			logger.severe("I/O error: " + e.getMessage());
			System.err.println("\nERROR: I/O error: " + e.getMessage());
			System.exit(1);

		} catch (Exception e) {
			logger.log(Level.SEVERE, "Unexpected error during DSL execution", e);
			System.err.println("\nERROR: " + e.getMessage());
			e.printStackTrace();
			System.exit(1);
        }
	}

	/**
	 * Setup logging configuration
	 */
	private static void setupLogging() {
		try {
			// Get log level from environment (default: INFO)
			String logLevelStr = System.getenv("POMPP_LOG_LEVEL");
			Level logLevel = Level.INFO;
			if (logLevelStr != null) {
				try {
					logLevel = Level.parse(logLevelStr);
				} catch (IllegalArgumentException e) {
					System.err.println("Warning: Invalid POMPP_LOG_LEVEL value: " + logLevelStr);
				}
			}

			// Configure console handler
			ConsoleHandler consoleHandler = new ConsoleHandler();
			consoleHandler.setLevel(logLevel);
			consoleHandler.setFormatter(new SimpleFormatter() {
				private static final String format = "[%1$tF %1$tT] [%2$-7s] %3$s %n";

				@Override
				public synchronized String format(LogRecord lr) {
					return String.format(format,
						new Date(lr.getMillis()),
						lr.getLevel().getLocalizedName(),
						lr.getMessage());
				}
			});

			// Configure root logger
			Logger rootLogger = Logger.getLogger("");
			rootLogger.setLevel(logLevel);
			rootLogger.addHandler(consoleHandler);

			// Disable default handlers
			for (Handler handler : rootLogger.getHandlers()) {
				if (handler != consoleHandler) {
					rootLogger.removeHandler(handler);
				}
			}

		} catch (Exception e) {
			System.err.println("Warning: Failed to setup logging: " + e.getMessage());
		}
	}
}
