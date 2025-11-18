package interpreter;

/**
 * Main Interpreter for DSL v2.0
 *
 * Executes DSL programs with support for variables, conditionals,
 * loops, modeling, visualization, and power control.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.*;
import java.io.*;
import bridge.PythonBridge;

public class Interpreter {
    private static final Logger logger = Logger.getLogger(Interpreter.class.getName());
    private static final int PROCESS_TIMEOUT_SECONDS = 60;
    private static final Set<String> DANGEROUS_SHELL_CHARS = new HashSet<>(
        Arrays.asList(";", "&", "|", "`", "$", "(", ")", "<", ">", "\n", "\r")
    );

    private VariableStore variables;
    private ExpressionEvaluator evaluator;
    private Map<String, Object> objects; // DSL objects (MACHINE, JOB, MODEL) - MAJOR FIX: ConcurrentHashMap
    private boolean debugMode;
    private PythonBridge pythonBridge;

    public Interpreter() {
        this.variables = new VariableStore();
        this.evaluator = new ExpressionEvaluator(variables);
        this.objects = new ConcurrentHashMap<>();  // MAJOR FIX for MAJOR-2: Thread-safe map
        this.debugMode = false;
        this.pythonBridge = null;
    }

    public void setDebugMode(boolean debug) {
        this.debugMode = debug;
        if (pythonBridge != null) {
            pythonBridge.setDebug(debug);
        }
    }

    /**
     * Set Python bridge for Python integration features.
     *
     * @param bridge PythonBridge instance
     */
    public void setPythonBridge(PythonBridge bridge) {
        this.pythonBridge = bridge;
    }

    /**
     * Execute PRINT statement
     */
    public void executePrint(Object expression) {
        Object value = evaluator.evaluate(expression);
        String output = value != null ? value.toString() : "null";

        // Process escape sequences
        output = output.replace("\\n", "\n")
                      .replace("\\t", "\t")
                      .replace("\\r", "\r")
                      .replace("\\\\", "\\");

        System.out.print(output);
    }

    /**
     * Execute variable assignment
     */
    public void executeAssignment(String varName, Object expression) {
        Object value = evaluator.evaluate(expression);
        variables.setVariable(varName, value);

        if (debugMode) {
            // logger.debug("Assigned $" + varName + " = " + value);
        }
    }

    /**
     * Execute IF statement
     */
    public void executeIf(Object condition, Runnable thenBlock, Runnable elseBlock) {
        boolean condResult = evaluator.toBoolean(evaluator.evaluate(condition));

        if (condResult) {
            thenBlock.run();
        } else if (elseBlock != null) {
            elseBlock.run();
        }
    }

    /**
     * Execute LOOP statement
     */
    public void executeLoop(String varName, int start, int end, Runnable body) {
        for (int i = start; i <= end; i++) {
            variables.setVariable(varName, i);
            body.run();
        }
    }

    /**
     * Execute CREATE statement
     */
    public void executeCreate(String type, String objectName) {
        Map<String, Object> obj = new HashMap<>();
        obj.put("type", type);
        obj.put("name", objectName);
        obj.put("properties", new HashMap<String, Object>());

        objects.put(objectName, obj);

        // logger.info("Created " + type + " object: " + objectName);
    }

    /**
     * Execute SET statement
     */
    @SuppressWarnings("unchecked")
    public void executeSet(String objectName, String property, Object value) {
        if (!objects.containsKey(objectName)) {
            throw new RuntimeException("Object not found: " + objectName);
        }

        Object valueEval = evaluator.evaluate(value);

        Map<String, Object> obj = (Map<String, Object>) objects.get(objectName);
        Map<String, Object> props = (Map<String, Object>) obj.get("properties");
        props.put(property, valueEval);

        // logger.info("Set " + objectName + "." + property + " = " + valueEval);
    }

    /**
     * Execute GET statement
     */
    @SuppressWarnings("unchecked")
    public Object executeGet(String objectName, String property) {
        if (!objects.containsKey(objectName)) {
            throw new RuntimeException("Object not found: " + objectName);
        }

        Map<String, Object> obj = (Map<String, Object>) objects.get(objectName);

        if (property.equals("ALL")) {
            return obj.get("properties");
        }

        Map<String, Object> props = (Map<String, Object>) obj.get("properties");
        return props.get(property);
    }

    /**
     * Execute LIST statement
     */
    public void executeList(String type) {
        System.out.println("Objects of type " + type + ":");

        for (Map.Entry<String, Object> entry : objects.entrySet()) {
            @SuppressWarnings("unchecked")
            Map<String, Object> obj = (Map<String, Object>) entry.getValue();
            String objType = (String) obj.get("type");

            if (type.equals("ALL") || objType.equals(type)) {
                System.out.println("  - " + entry.getKey() + " (" + objType + ")");
            }
        }
    }

    /**
     * Execute DELETE statement
     */
    public void executeDelete(String objectName) {
        if (objects.remove(objectName) != null) {
            // logger.info("Deleted object: " + objectName);
        } else {
            System.err.println("Object not found for deletion: " + objectName);
        }
    }

    /**
     * Execute SUBMIT statement
     */
    @SuppressWarnings("unchecked")
    public void executeSubmit(String objectName) {
        Object jobObj = objects.get(objectName);
        if (jobObj == null) {
            throw new RuntimeException("Job not found: " + objectName);
        }

        Map<String, Object> job = (Map<String, Object>) jobObj;
        String jobType = (String) job.get("type");

        if (!jobType.equals("JOB")) {
            throw new RuntimeException("Can only submit JOB objects, got: " + jobType);
        }

        Map<String, Object> props = (Map<String, Object>) job.get("properties");

        System.out.println("Generating submission script for job: " + objectName);

        try {
            // Determine scheduler type (default to Slurm)
            String scheduler = (String) props.getOrDefault("SCHEDULER", "SLURM");

            // Generate script
            String scriptContent = generateSubmissionScript(objectName, props, scheduler);

            // Write to file
            String scriptPath = writeSubmissionScript(objectName, scriptContent);

            System.out.println("Submission script written to: " + scriptPath);
            System.out.println();
            System.out.println("Script contents:");
            System.out.println("----------------------------------------");
            System.out.println(scriptContent);
            System.out.println("----------------------------------------");
            System.out.println();

            // Attempt to submit if scheduler command is available
            boolean submitted = submitToScheduler(scriptPath, scheduler);

            if (submitted) {
                System.out.println("Job submitted successfully to " + scheduler);
            } else {
                System.out.println("Scheduler not available. Run manually:");
                System.out.println("  sbatch " + scriptPath + "  # for Slurm");
                System.out.println("  qsub " + scriptPath + "   # for PBS");
            }

        } catch (Exception e) {
            System.err.println("Failed to submit job: " + e.getMessage());
            if (debugMode) {
                e.printStackTrace();
            }
        }
    }

    /**
     * Escape shell special characters to prevent command injection.
     *
     * @param input User input string
     * @return Safely escaped string for shell scripts
     */
    private String escapeShellString(String input) {
        if (input == null) {
            return "";
        }

        // Check for dangerous characters
        for (String dangerChar : DANGEROUS_SHELL_CHARS) {
            if (input.contains(dangerChar)) {
                logger.warning("Dangerous shell character detected in input: " + dangerChar);
                throw new SecurityException("Input contains dangerous shell characters: " + input);
            }
        }

        // For additional safety, wrap in single quotes and escape any single quotes
        return "'" + input.replace("'", "'\\''") + "'";
    }

    /**
     * Validate job property values.
     *
     * @param props Job properties to validate
     * @throws IllegalArgumentException if validation fails
     */
    private void validateJobProperties(Map<String, Object> props) {
        // Validate numeric properties
        if (props.containsKey("NUM_NODES")) {
            try {
                int nodes = Integer.parseInt(props.get("NUM_NODES").toString());
                if (nodes <= 0 || nodes > 10000) {
                    throw new IllegalArgumentException("NUM_NODES must be between 1 and 10000");
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("NUM_NODES must be a valid integer");
            }
        }

        if (props.containsKey("NUM_OF_THREADS")) {
            try {
                int threads = Integer.parseInt(props.get("NUM_OF_THREADS").toString());
                if (threads <= 0 || threads > 10000) {
                    throw new IllegalArgumentException("NUM_OF_THREADS must be between 1 and 10000");
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("NUM_OF_THREADS must be a valid integer");
            }
        }

        // Validate EXEC_PATH exists
        if (props.containsKey("EXEC_PATH")) {
            String execPath = props.get("EXEC_PATH").toString();
            if (execPath.trim().isEmpty()) {
                throw new IllegalArgumentException("EXEC_PATH cannot be empty");
            }
        }

        // Validate WORK_DIR if specified
        if (props.containsKey("WORK_DIR")) {
            String workDir = props.get("WORK_DIR").toString();
            if (workDir.trim().isEmpty()) {
                throw new IllegalArgumentException("WORK_DIR cannot be empty");
            }
        }
    }

    /**
     * Generate submission script for Slurm or PBS with proper escaping.
     *
     * @param jobName Name of the job
     * @param props Job properties
     * @param scheduler Scheduler type (SLURM or PBS)
     * @return Generated script content
     * @throws IllegalArgumentException if validation fails
     * @throws SecurityException if dangerous input detected
     */
    private String generateSubmissionScript(String jobName, Map<String, Object> props, String scheduler) {
        // Validate inputs first
        validateJobProperties(props);

        StringBuilder script = new StringBuilder();

        // Sanitize job name
        String safeJobName = jobName.replaceAll("[^a-zA-Z0-9_-]", "_");

        if (scheduler.equals("SLURM")) {
            // Slurm script
            script.append("#!/bin/bash\n");
            script.append("#SBATCH --job-name=").append(safeJobName).append("\n");

            if (props.containsKey("NUM_NODES")) {
                script.append("#SBATCH --nodes=").append(props.get("NUM_NODES")).append("\n");
            }

            if (props.containsKey("NUM_OF_THREADS")) {
                script.append("#SBATCH --ntasks=").append(props.get("NUM_OF_THREADS")).append("\n");
            }

            if (props.containsKey("WALLTIME")) {
                script.append("#SBATCH --time=").append(props.get("WALLTIME")).append("\n");
            }

            if (props.containsKey("QUEUE")) {
                script.append("#SBATCH --partition=").append(props.get("QUEUE")).append("\n");
            }

            script.append("#SBATCH --output=").append(safeJobName).append("_%j.out\n");
            script.append("#SBATCH --error=").append(safeJobName).append("_%j.err\n");
            script.append("\n");

        } else {
            // PBS script
            script.append("#!/bin/bash\n");
            script.append("#PBS -N ").append(safeJobName).append("\n");

            if (props.containsKey("NUM_NODES")) {
                String nodes = props.get("NUM_NODES").toString();
                script.append("#PBS -l select=").append(nodes).append("\n");
            }

            if (props.containsKey("WALLTIME")) {
                script.append("#PBS -l walltime=").append(props.get("WALLTIME")).append("\n");
            }

            if (props.containsKey("QUEUE")) {
                script.append("#PBS -q ").append(props.get("QUEUE")).append("\n");
            }

            script.append("#PBS -o ").append(safeJobName).append(".out\n");
            script.append("#PBS -e ").append(safeJobName).append(".err\n");
            script.append("\n");
        }

        // Common script body
        script.append("# Job: ").append(safeJobName).append("\n");
        script.append("# Generated by PomPP DSL v2.0\n");
        script.append("\n");

        if (props.containsKey("WORK_DIR")) {
            // Escape work directory to prevent command injection
            String workDir = escapeShellString(props.get("WORK_DIR").toString());
            script.append("cd ").append(workDir).append("\n");
        }

        script.append("\n");
        script.append("echo \"Job started at: $(date)\"\n");
        script.append("echo \"Running on host: $(hostname)\"\n");
        script.append("echo \"Working directory: $(pwd)\"\n");
        script.append("\n");

        // Main executable
        if (props.containsKey("EXEC_PATH")) {
            script.append("# Run application\n");
            // Escape executable path to prevent command injection
            String execPath = escapeShellString(props.get("EXEC_PATH").toString());
            script.append(execPath);

            if (props.containsKey("EXEC_ARGS")) {
                // Escape arguments to prevent command injection
                String execArgs = escapeShellString(props.get("EXEC_ARGS").toString());
                script.append(" ").append(execArgs);
            }

            script.append("\n");
        } else {
            script.append("echo \"ERROR: No EXEC_PATH specified for job\"\n");
            script.append("exit 1\n");
        }

        script.append("\n");
        script.append("echo \"Job ended at: $(date)\"\n");

        return script.toString();
    }

    /**
     * Write submission script to file with thread-safe file I/O.
     *
     * @param jobName Job name
     * @param content Script content
     * @return Absolute path to the script file
     * @throws IOException if writing fails
     */
    private synchronized String writeSubmissionScript(String jobName, String content) throws IOException {
        String filename = jobName.replaceAll("[^a-zA-Z0-9_-]", "_") + "_submit.sh";
        java.nio.file.Path path = java.nio.file.Paths.get(filename);

        // Use atomic write with temp file
        java.nio.file.Path tempPath = java.nio.file.Files.createTempFile(jobName + "_", ".sh");
        try {
            java.nio.file.Files.write(tempPath, content.getBytes());
            java.nio.file.Files.move(tempPath, path,
                java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception e) {
            // Clean up temp file if move failed
            try {
                java.nio.file.Files.deleteIfExists(tempPath);
            } catch (IOException cleanupEx) {
                logger.log(Level.WARNING, "Failed to cleanup temp file", cleanupEx);
            }
            throw e;
        }

        // Make executable
        java.io.File file = path.toFile();
        if (!file.setExecutable(true)) {
            logger.warning("Failed to set executable permission on " + path);
        }

        return path.toAbsolutePath().toString();
    }

    /**
     * Submit job to scheduler with proper resource management.
     *
     * @param scriptPath Path to submission script
     * @param scheduler Scheduler type (SLURM or PBS)
     * @return true if submission succeeded, false otherwise
     */
    private boolean submitToScheduler(String scriptPath, String scheduler) {
        Process checkProc = null;
        Process proc = null;

        try {
            String command = scheduler.equals("SLURM") ? "sbatch" : "qsub";

            // Check if command exists
            ProcessBuilder checkCmd = new ProcessBuilder("which", command);
            checkProc = checkCmd.start();

            boolean checkFinished = checkProc.waitFor(10, TimeUnit.SECONDS);
            if (!checkFinished) {
                logger.warning("'which " + command + "' timed out");
                checkProc.destroyForcibly();
                return false;
            }

            int checkResult = checkProc.exitValue();
            if (checkResult != 0) {
                logger.info("Scheduler command '" + command + "' not found");
                return false; // Command not found
            }

            // Submit the job
            ProcessBuilder pb = new ProcessBuilder(command, scriptPath);
            pb.redirectErrorStream(false); // Capture stderr separately
            proc = pb.start();

            // Read output
            StringBuilder output = new StringBuilder();
            StringBuilder errorOutput = new StringBuilder();

            try (java.io.BufferedReader reader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(proc.getInputStream()));
                 java.io.BufferedReader errReader = new java.io.BufferedReader(
                    new java.io.InputStreamReader(proc.getErrorStream()))) {

                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                    System.out.println(line);
                }

                while ((line = errReader.readLine()) != null) {
                    errorOutput.append(line).append("\n");
                }
            }

            boolean finished = proc.waitFor(PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finished) {
                logger.severe("Job submission timed out after " + PROCESS_TIMEOUT_SECONDS + " seconds");
                proc.destroyForcibly();
                return false;
            }

            int exitCode = proc.exitValue();
            if (exitCode != 0) {
                logger.warning("Job submission failed with exit code " + exitCode);
                if (errorOutput.length() > 0) {
                    logger.warning("Error output: " + errorOutput.toString());
                    System.err.println("Submission error: " + errorOutput.toString());
                }
                return false;
            }

            return true;

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.log(Level.SEVERE, "Job submission interrupted", e);
            return false;
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Job submission failed", e);
            return false;
        } finally {
            // Ensure processes are properly cleaned up
            if (checkProc != null && checkProc.isAlive()) {
                checkProc.destroyForcibly();
                try {
                    checkProc.waitFor(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    logger.warning("Interrupted while cleaning up check process");
                }
            }

            if (proc != null && proc.isAlive()) {
                proc.destroyForcibly();
                try {
                    proc.waitFor(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    logger.warning("Interrupted while cleaning up submission process");
                }
            }
        }
    }

    /**
     * Execute TRAIN MODEL statement.
     *
     * @param modelName Name of the model
     * @param modelType Type of model (LINEAR, RF, etc.)
     * @param dataSource Training data
     * @param target Target variable
     * @param options Training options
     * @throws RuntimeException if Python bridge is not configured or training fails
     */
    public void executeTrainModel(String modelName, String modelType,
                                   Object dataSource, Object target, Map<String, Object> options) {
        if (pythonBridge == null) {
            logger.warning("Python bridge not configured - cannot train model");
            System.err.println("Python bridge not configured. Some features unavailable.");
            return;
        }

        logger.info("TRAIN MODEL: " + modelName + " (" + modelType + ")");
        try {
            Object features = evaluator.evaluate(dataSource);
            Object targetData = evaluator.evaluate(target);
            String result = pythonBridge.trainModel(modelName, modelType, features, targetData, options);
            System.out.println("Model training complete: " + result);
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Failed to train model", e);
            throw new RuntimeException("Model training failed: " + e.getMessage(), e);
        }
    }

    /**
     * Execute PREDICT statement.
     *
     * @param resultVar Variable to store prediction result
     * @param modelName Name of the trained model
     * @param features Feature values for prediction
     * @throws RuntimeException if Python bridge is not configured or prediction fails
     */
    public void executePred(String resultVar, String modelName, Object features) {
        if (pythonBridge == null) {
            logger.warning("Python bridge not configured - cannot make prediction");
            System.err.println("Python bridge not configured. Some features unavailable.");
            variables.setVariable(resultVar, 0.0);
            return;
        }

        logger.info("PREDICT using " + modelName);
        try {
            Object featuresEval = evaluator.evaluate(features);
            double prediction = pythonBridge.predict(modelName, featuresEval);
            variables.setVariable(resultVar, prediction);
            System.out.println("Prediction: " + prediction);
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Failed to make prediction", e);
            throw new RuntimeException("Prediction failed: " + e.getMessage(), e);
        }
    }

    /**
     * Execute SET_FREQ statement with safe type casting.
     *
     * @param nodeSpec Node specification
     * @param freq Frequency value
     * @param unit Frequency unit (GHZ, MHZ)
     * @throws RuntimeException if Python bridge is not configured or operation fails
     * @throws IllegalArgumentException if freq is not a number
     */
    public void executeSetFreq(String nodeSpec, Object freq, String unit) {
        Object freqEval = evaluator.evaluate(freq);
        if (!(freqEval instanceof Number)) {
            throw new IllegalArgumentException("Frequency must be a number, got: " + freqEval.getClass().getName());
        }
        double freqVal = ((Number) freqEval).doubleValue();

        if (pythonBridge == null) {
            logger.warning("Python bridge not configured - cannot set frequency");
            System.out.println("Setting frequency: " + nodeSpec + " to " + freqVal + " " + unit + " (simulation)");
            return;
        }

        logger.info("SET_FREQ " + nodeSpec + " " + freqVal + " " + unit);
        try {
            pythonBridge.setFrequency(nodeSpec, freqVal, unit);
            System.out.println("Frequency set: " + nodeSpec + " to " + freqVal + " " + unit);
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Failed to set frequency", e);
            throw new RuntimeException("Set frequency failed: " + e.getMessage(), e);
        }
    }

    /**
     * Execute SET_POWER_CAP statement with safe type casting.
     *
     * @param nodeSpec Node specification
     * @param domain Power domain (PKG, DRAM, etc.)
     * @param power Power cap value
     * @param unit Power unit (WATTS)
     * @throws RuntimeException if Python bridge is not configured or operation fails
     * @throws IllegalArgumentException if power is not a number
     */
    public void executeSetPowerCap(String nodeSpec, String domain, Object power, String unit) {
        Object powerEval = evaluator.evaluate(power);
        if (!(powerEval instanceof Number)) {
            throw new IllegalArgumentException("Power must be a number, got: " + powerEval.getClass().getName());
        }
        double powerVal = ((Number) powerEval).doubleValue();

        if (pythonBridge == null) {
            logger.warning("Python bridge not configured - cannot set power cap");
            System.out.println("Setting power cap: " + nodeSpec + " " + domain + " to " + powerVal + " " + unit + " (simulation)");
            return;
        }

        logger.info("SET_POWER_CAP " + nodeSpec + " " + domain + " " + powerVal + " " + unit);
        try {
            pythonBridge.setPowerCap(nodeSpec, domain, powerVal, unit);
            System.out.println("Power cap set: " + nodeSpec + " " + domain + " to " + powerVal + " " + unit);
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Failed to set power cap", e);
            throw new RuntimeException("Set power cap failed: " + e.getMessage(), e);
        }
    }

    /**
     * Execute SET_GOVERNOR statement.
     *
     * @param nodeSpec Node specification
     * @param governor Governor name (performance, powersave, etc.)
     */
    public void executeSetGovernor(String nodeSpec, String governor) {
        logger.info("SET_GOVERNOR " + nodeSpec + " " + governor);
        // Note: Governor setting typically requires direct system access
        // This is a simplified implementation
        System.out.println("Setting governor: " + nodeSpec + " to " + governor);
    }

    /**
     * Execute PLOT statement.
     *
     * @param plotType Type of plot (line, scatter, etc.)
     * @param xData X-axis data
     * @param yData Y-axis data
     * @param title Plot title
     * @param savePath Path to save plot (null for display)
     * @throws RuntimeException if Python bridge is not configured or plotting fails
     */
    public void executePlot(String plotType, Object xData, Object yData,
                            String title, String savePath) {
        if (pythonBridge == null) {
            logger.warning("Python bridge not configured - cannot create plot");
            System.out.println("Creating " + plotType + " plot: " + title + " (simulation)");
            return;
        }

        logger.info("PLOT " + plotType);
        try {
            Object xDataEval = evaluator.evaluate(xData);
            Object yDataEval = evaluator.evaluate(yData);
            pythonBridge.createPlot(plotType, xDataEval, yDataEval, title, savePath);
            System.out.println("Plot created: " + title);
            if (savePath != null) {
                System.out.println("  Saved to: " + savePath);
            }
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Failed to create plot", e);
            throw new RuntimeException("Plot creation failed: " + e.getMessage(), e);
        }
    }

    /**
     * Execute SAMPLE statement.
     *
     * @param metricType Type of metric to sample (power, energy, etc.)
     * @param nodeSpec Node specification
     * @param interval Sampling interval in seconds
     * @param duration Total duration in seconds
     * @param resultVar Variable to store results
     * @throws RuntimeException if Python bridge is not configured or sampling fails
     */
    public void executeSample(String metricType, String nodeSpec,
                              double interval, double duration, String resultVar) {
        if (pythonBridge == null) {
            logger.warning("Python bridge not configured - cannot sample metrics");
            // Create dummy data for simulation
            List<Double> data = new ArrayList<>();
            int numSamples = (int) (duration / interval);
            for (int i = 0; i < numSamples; i++) {
                data.add(Math.random() * 100);
            }
            variables.setVariable(resultVar, data);
            System.out.println("Simulated sampling: " + metricType + " (Python bridge not configured)");
            return;
        }

        logger.info("SAMPLE " + metricType + " FROM " + nodeSpec);
        try {
            List<Double> data = pythonBridge.sampleMetrics(metricType, nodeSpec, interval, duration);
            variables.setVariable(resultVar, data);
            System.out.println("Sampled " + data.size() + " data points");
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Failed to sample metrics", e);
            throw new RuntimeException("Metric sampling failed: " + e.getMessage(), e);
        }
    }

    /**
     * Execute AGGREGATE statement (stub)
     */
    public void executeAggregate(String dataVar, String function, String resultVar) {
        // logger.info("AGGREGATE " + dataVar + " USING " + function);

        Object data = variables.getValue(dataVar);

        if (!(data instanceof List)) {
            throw new RuntimeException("Cannot aggregate non-array variable");
        }

        @SuppressWarnings("unchecked")
        List<Object> list = (List<Object>) data;

        // CRITICAL FIX: Validate list is not empty before aggregation
        if (list.isEmpty()) {
            throw new IllegalArgumentException(
                "Aggregate function " + function + " requires non-empty list");
        }

        double result = 0.0;

        switch (function.toUpperCase()) {
            case "MEAN":
            case "AVG":
            case "AVERAGE":
                double sum = 0;
                for (Object obj : list) {
                    if (!(obj instanceof Number)) {
                        throw new IllegalArgumentException(
                            "Aggregate function " + function +
                            " requires numeric values, got: " + obj.getClass().getSimpleName());
                    }
                    sum += ((Number) obj).doubleValue();
                }
                result = sum / list.size();  // Now safe - list is not empty
                break;

            case "SUM":
            case "TOTAL":
                sum = 0;
                for (Object obj : list) {
                    if (!(obj instanceof Number)) {
                        throw new IllegalArgumentException(
                            "Aggregate function " + function +
                            " requires numeric values, got: " + obj.getClass().getSimpleName());
                    }
                    sum += ((Number) obj).doubleValue();
                }
                result = sum;
                break;

            case "MIN":
            case "MINIMUM":
                result = Double.MAX_VALUE;
                for (Object obj : list) {
                    if (!(obj instanceof Number)) {
                        throw new IllegalArgumentException(
                            "Aggregate function " + function +
                            " requires numeric values, got: " + obj.getClass().getSimpleName());
                    }
                    double val = ((Number) obj).doubleValue();
                    if (val < result) result = val;
                }
                break;

            case "MAX":
            case "MAXIMUM":
                result = Double.MIN_VALUE;
                for (Object obj : list) {
                    if (!(obj instanceof Number)) {
                        throw new IllegalArgumentException(
                            "Aggregate function " + function +
                            " requires numeric values, got: " + obj.getClass().getSimpleName());
                    }
                    double val = ((Number) obj).doubleValue();
                    if (val > result) result = val;
                }
                break;

            default:
                throw new RuntimeException("Unknown aggregate function: " + function);
        }

        variables.setVariable(resultVar, result);
    }

    /**
     * Get variable store
     */
    public VariableStore getVariables() {
        return variables;
    }

    /**
     * Get expression evaluator
     */
    public ExpressionEvaluator getEvaluator() {
        return evaluator;
    }

    /**
     * Get objects
     */
    public Map<String, Object> getObjects() {
        return objects;
    }

    /**
     * Dump interpreter state
     */
    public void dumpState() {
        System.out.println("\n===== Interpreter State =====");
        System.out.println(variables);
        System.out.println("\nObjects (" + objects.size() + "):");
        for (Map.Entry<String, Object> entry : objects.entrySet()) {
            System.out.println("  " + entry.getKey() + ": " + entry.getValue());
        }
        System.out.println("=============================\n");
    }
}
