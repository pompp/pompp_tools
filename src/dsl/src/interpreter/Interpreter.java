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
import java.io.*;

public class Interpreter {

    private VariableStore variables;
    private ExpressionEvaluator evaluator;
    private Map<String, Object> objects; // DSL objects (MACHINE, JOB, MODEL)
    private boolean debugMode;

    public Interpreter() {
        this.variables = new VariableStore();
        this.evaluator = new ExpressionEvaluator(variables);
        this.objects = new HashMap<>();
        this.debugMode = false;
    }

    public void setDebugMode(boolean debug) {
        this.debugMode = debug;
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
     * Generate submission script for Slurm or PBS
     */
    private String generateSubmissionScript(String jobName, Map<String, Object> props, String scheduler) {
        StringBuilder script = new StringBuilder();

        if (scheduler.equals("SLURM")) {
            // Slurm script
            script.append("#!/bin/bash\n");
            script.append("#SBATCH --job-name=").append(props.getOrDefault("JOB_NAME", jobName)).append("\n");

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

            script.append("#SBATCH --output=").append(jobName).append("_%j.out\n");
            script.append("#SBATCH --error=").append(jobName).append("_%j.err\n");
            script.append("\n");

        } else {
            // PBS script
            script.append("#!/bin/bash\n");
            script.append("#PBS -N ").append(props.getOrDefault("JOB_NAME", jobName)).append("\n");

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

            script.append("#PBS -o ").append(jobName).append(".out\n");
            script.append("#PBS -e ").append(jobName).append(".err\n");
            script.append("\n");
        }

        // Common script body
        script.append("# Job: ").append(jobName).append("\n");
        script.append("# Generated by PomPP DSL v2.0\n");
        script.append("\n");

        if (props.containsKey("WORK_DIR")) {
            script.append("cd ").append(props.get("WORK_DIR")).append("\n");
        }

        script.append("\n");
        script.append("echo \"Job started at: $(date)\"\n");
        script.append("echo \"Running on host: $(hostname)\"\n");
        script.append("echo \"Working directory: $(pwd)\"\n");
        script.append("\n");

        // Main executable
        if (props.containsKey("EXEC_PATH")) {
            script.append("# Run application\n");
            script.append(props.get("EXEC_PATH"));

            if (props.containsKey("EXEC_ARGS")) {
                script.append(" ").append(props.get("EXEC_ARGS"));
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
     * Write submission script to file
     */
    private String writeSubmissionScript(String jobName, String content) throws java.io.IOException {
        String filename = jobName + "_submit.sh";
        java.nio.file.Path path = java.nio.file.Paths.get(filename);
        java.nio.file.Files.write(path, content.getBytes());

        // Make executable
        java.io.File file = path.toFile();
        file.setExecutable(true);

        return path.toAbsolutePath().toString();
    }

    /**
     * Submit to scheduler
     */
    private boolean submitToScheduler(String scriptPath, String scheduler) {
        try {
            String command = scheduler.equals("SLURM") ? "sbatch" : "qsub";

            // Check if command exists
            ProcessBuilder checkCmd = new ProcessBuilder("which", command);
            Process checkProc = checkCmd.start();
            int checkResult = checkProc.waitFor();

            if (checkResult != 0) {
                return false; // Command not found
            }

            // Submit the job
            ProcessBuilder pb = new ProcessBuilder(command, scriptPath);
            pb.redirectErrorStream(true);
            Process proc = pb.start();

            // Read output
            java.io.BufferedReader reader = new java.io.BufferedReader(
                new java.io.InputStreamReader(proc.getInputStream()));
            String line;
            while ((line = reader.readLine()) != null) {
                System.out.println(line);
            }

            int exitCode = proc.waitFor();
            return exitCode == 0;

        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Execute TRAIN MODEL statement (stub)
     */
    public void executeTrainModel(String modelName, String modelType,
                                   Object dataSource, Object target, Map<String, Object> options) {
        // logger.info("TRAIN MODEL: " + modelName + " (" + modelType + ")");
        // TODO: Call Python modeling module
        System.out.println("Training " + modelType + " model: " + modelName);
    }

    /**
     * Execute PREDICT statement (stub)
     */
    public void executePred(String resultVar, String modelName, Object features) {
        // logger.info("PREDICT using " + modelName);
        // TODO: Call Python modeling module
        // For now, set a dummy value
        variables.setVariable(resultVar, 0.0);
    }

    /**
     * Execute SET_FREQ statement (stub)
     */
    public void executeSetFreq(String nodeSpec, Object freq, String unit) {
        double freqVal = ((Number) evaluator.evaluate(freq)).doubleValue();
        // logger.info("SET_FREQ " + nodeSpec + " " + freqVal + " " + unit);
        // TODO: Call Python power control module
        System.out.println("Setting frequency: " + nodeSpec + " to " + freqVal + " " + unit);
    }

    /**
     * Execute SET_POWER_CAP statement (stub)
     */
    public void executeSetPowerCap(String nodeSpec, String domain, Object power, String unit) {
        double powerVal = ((Number) evaluator.evaluate(power)).doubleValue();
        // logger.info("SET_POWER_CAP " + nodeSpec + " " + domain + " " + powerVal + " " + unit);
        // TODO: Call Python power control module
        System.out.println("Setting power cap: " + nodeSpec + " " + domain + " to " + powerVal + " " + unit);
    }

    /**
     * Execute SET_GOVERNOR statement (stub)
     */
    public void executeSetGovernor(String nodeSpec, String governor) {
        // logger.info("SET_GOVERNOR " + nodeSpec + " " + governor);
        // TODO: Call Python power control module
        System.out.println("Setting governor: " + nodeSpec + " to " + governor);
    }

    /**
     * Execute PLOT statement (stub)
     */
    public void executePlot(String plotType, Object xData, Object yData,
                            String title, String savePath) {
        // logger.info("PLOT " + plotType);
        // TODO: Call Python visualization module
        System.out.println("Creating " + plotType + " plot: " + title);
        if (savePath != null) {
            System.out.println("  Saving to: " + savePath);
        }
    }

    /**
     * Execute SAMPLE statement (stub)
     */
    public void executeSample(String metricType, String nodeSpec,
                              double interval, double duration, String resultVar) {
        // logger.info("SAMPLE " + metricType + " FROM " + nodeSpec);
        // TODO: Implement actual sampling
        // For now, create dummy data
        List<Double> data = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            data.add(Math.random() * 100);
        }
        variables.setVariable(resultVar, data);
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

        double result = 0.0;

        switch (function.toUpperCase()) {
            case "MEAN":
            case "AVG":
            case "AVERAGE":
                double sum = 0;
                for (Object obj : list) {
                    sum += ((Number) obj).doubleValue();
                }
                result = sum / list.size();
                break;

            case "SUM":
            case "TOTAL":
                sum = 0;
                for (Object obj : list) {
                    sum += ((Number) obj).doubleValue();
                }
                result = sum;
                break;

            case "MIN":
            case "MINIMUM":
                result = Double.MAX_VALUE;
                for (Object obj : list) {
                    double val = ((Number) obj).doubleValue();
                    if (val < result) result = val;
                }
                break;

            case "MAX":
            case "MAXIMUM":
                result = Double.MIN_VALUE;
                for (Object obj : list) {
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
