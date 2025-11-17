// /*
//  * The PomPP software including libraries and tools is developed by the
//  * PomPP (Power Management Framework for Post-Petascale Supercomputers)
//  * research project supported by the JST, CREST research program.
//  * The copyrights for code used under license from other parties are
//  * included in the corresponding files.
//  *
//  * Copyright (c) 2017-2024, The PomPP research team.
//  */

import java.io.File;
import java.util.logging.*;

/**
 * Environment validation and configuration for PomPP DSL
 *
 * This class validates the environment before DSL execution and provides
 * centralized access to configuration paths.
 *
 * @version 2.0
 * @since 2024-11-17
 */
public class PomppEnvironment {
    private static final Logger logger = Logger.getLogger(PomppEnvironment.class.getName());

    private static String pomppHome = null;
    private static boolean initialized = false;

    /**
     * Initialize and validate the PomPP environment
     *
     * @throws PomppEnvironmentException if environment is invalid
     */
    public static void initialize() throws PomppEnvironmentException {
        if (initialized) {
            return;
        }

        logger.info("Initializing PomPP environment...");

        // Check POMPP_TOOLS_HOME environment variable
        pomppHome = System.getenv("POMPP_TOOLS_HOME");
        if (pomppHome == null || pomppHome.trim().isEmpty()) {
            String error = "POMPP_TOOLS_HOME environment variable is not set.\n" +
                          "Please set it to the PomPP installation directory:\n" +
                          "  export POMPP_TOOLS_HOME=/path/to/pompp_tools";
            logger.severe(error);
            throw new PomppEnvironmentException(error);
        }

        logger.info("POMPP_TOOLS_HOME: " + pomppHome);

        // Validate POMPP_TOOLS_HOME directory exists
        File homeDir = new File(pomppHome);
        if (!homeDir.exists()) {
            String error = "POMPP_TOOLS_HOME directory does not exist: " + pomppHome;
            logger.severe(error);
            throw new PomppEnvironmentException(error);
        }

        if (!homeDir.isDirectory()) {
            String error = "POMPP_TOOLS_HOME is not a directory: " + pomppHome;
            logger.severe(error);
            throw new PomppEnvironmentException(error);
        }

        // Validate required subdirectories
        validateDirectory("etc", true);  // Create if missing
        validateDirectory("bin", false); // Must exist

        // Create backup directory if needed
        File backupDir = new File(getEtcPath(), ".backup");
        if (!backupDir.exists()) {
            if (backupDir.mkdirs()) {
                logger.info("Created backup directory: " + backupDir.getAbsolutePath());
            } else {
                logger.warning("Failed to create backup directory: " + backupDir.getAbsolutePath());
            }
        }

        initialized = true;
        logger.info("PomPP environment initialized successfully");
    }

    /**
     * Validate a directory exists under POMPP_TOOLS_HOME
     *
     * @param dirName Directory name to validate
     * @param createIfMissing Create directory if it doesn't exist
     * @throws PomppEnvironmentException if validation fails
     */
    private static void validateDirectory(String dirName, boolean createIfMissing)
            throws PomppEnvironmentException {
        File dir = new File(pomppHome, dirName);

        if (!dir.exists()) {
            if (createIfMissing) {
                if (dir.mkdirs()) {
                    logger.info("Created directory: " + dir.getAbsolutePath());
                    return;
                } else {
                    String error = "Failed to create directory: " + dir.getAbsolutePath();
                    logger.severe(error);
                    throw new PomppEnvironmentException(error);
                }
            } else {
                String error = "Required directory does not exist: " + dir.getAbsolutePath();
                logger.severe(error);
                throw new PomppEnvironmentException(error);
            }
        }

        if (!dir.isDirectory()) {
            String error = "Path is not a directory: " + dir.getAbsolutePath();
            logger.severe(error);
            throw new PomppEnvironmentException(error);
        }

        logger.fine("Validated directory: " + dir.getAbsolutePath());
    }

    /**
     * Get the POMPP_TOOLS_HOME path
     *
     * @return POMPP_TOOLS_HOME absolute path
     * @throws IllegalStateException if not initialized
     */
    public static String getHome() {
        checkInitialized();
        return pomppHome;
    }

    /**
     * Get the etc directory path
     *
     * @return etc directory absolute path
     */
    public static String getEtcPath() {
        checkInitialized();
        return pomppHome + "/etc";
    }

    /**
     * Get the bin directory path
     *
     * @return bin directory absolute path
     */
    public static String getBinPath() {
        checkInitialized();
        return pomppHome + "/bin";
    }

    /**
     * Get the backup directory path
     *
     * @return backup directory absolute path
     */
    public static String getBackupPath() {
        checkInitialized();
        return getEtcPath() + "/.backup";
    }

    /**
     * Get path to an object XML file
     *
     * @param objectName Name of the object
     * @return Absolute path to object XML file
     */
    public static String getObjectFilePath(String objectName) {
        checkInitialized();
        return getEtcPath() + "/" + objectName + ".xml";
    }

    /**
     * Check if environment is initialized
     *
     * @throws IllegalStateException if not initialized
     */
    private static void checkInitialized() {
        if (!initialized) {
            throw new IllegalStateException(
                "PomppEnvironment not initialized. Call initialize() first.");
        }
    }

    /**
     * Check if environment is initialized (for testing)
     *
     * @return true if initialized
     */
    public static boolean isInitialized() {
        return initialized;
    }

    /**
     * Reset initialization status (for testing)
     */
    public static void reset() {
        initialized = false;
        pomppHome = null;
        logger.info("PomppEnvironment reset");
    }
}

/**
 * Exception thrown when environment validation fails
 */
class PomppEnvironmentException extends Exception {
    public PomppEnvironmentException(String message) {
        super(message);
    }

    public PomppEnvironmentException(String message, Throwable cause) {
        super(message, cause);
    }
}
