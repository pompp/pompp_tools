package bridge;

/**
 * Python Bridge for DSL v2.0
 *
 * Provides interface to call Python modules from Java.
 * Uses ProcessBuilder to execute Python scripts.
 *
 * Copyright (c) 2024, The PomPP research team.
 */

import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.logging.*;
import java.nio.file.*;
import java.nio.file.attribute.*;

public class PythonBridge {
    private static final String PYTHON_CMD = "python3";
    private static final int PROCESS_TIMEOUT_SECONDS = 300; // 5 minutes
    private static final int MAX_OUTPUT_SIZE = 10_000_000; // 10MB
    private static final Logger logger = Logger.getLogger(PythonBridge.class.getName());

    private volatile boolean debug = false;
    private final String scriptsPath;
    private final Path secureModelDir;  // CRITICAL FIX: Secure temp directory
    private final ExecutorService readerExecutor;  // CRITICAL FIX: Thread pool for readers

    /**
     * Constructor with scriptsPath validation.
     * CRITICAL FIX: Validates scriptsPath to prevent command injection and path traversal.
     *
     * @param scriptsPath Path to Python scripts directory
     * @throws IOException if scriptsPath validation fails
     * @throws SecurityException if scriptsPath is not in allowed directories
     */
    public PythonBridge(String scriptsPath) throws IOException {
        this.scriptsPath = validateScriptsPath(scriptsPath);
        this.secureModelDir = createSecureModelDirectory();
        this.readerExecutor = createReaderExecutor();

        // Add shutdown hook to cleanup resources
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            cleanup();
        }));

        logger.info("PythonBridge initialized with scripts path: " + this.scriptsPath);
    }

    /**
     * Validate scripts path to prevent command injection and path traversal.
     * CRITICAL FIX for CRITICAL-1, CRITICAL-2, CRITICAL-5
     *
     * @param path Path to validate
     * @return Canonical path if valid
     * @throws IOException if path validation fails
     * @throws SecurityException if path is not allowed
     */
    private String validateScriptsPath(String path) throws IOException {
        if (path == null || path.trim().isEmpty()) {
            throw new IllegalArgumentException("Scripts path cannot be null or empty");
        }

        File dir = new File(path);

        // Check existence
        if (!dir.exists()) {
            throw new SecurityException("Scripts directory does not exist: " + path);
        }

        // Check it's a directory
        if (!dir.isDirectory()) {
            throw new SecurityException("Scripts path is not a directory: " + path);
        }

        // Check readability
        if (!dir.canRead()) {
            throw new SecurityException("Scripts directory is not readable: " + path);
        }

        // Get canonical path to resolve symlinks and relative paths
        String canonical;
        try {
            canonical = dir.getCanonicalPath();
        } catch (IOException e) {
            throw new SecurityException("Failed to resolve canonical path for: " + path, e);
        }

        // Whitelist of allowed directories
        String[] allowedPrefixes = {
            "/opt/pompp/",
            "/usr/local/pompp/",
            System.getProperty("user.home") + "/.pompp/",
            System.getProperty("user.home") + "/pompp/",
            // Allow current directory for testing
            new File(".").getCanonicalPath()
        };

        boolean allowed = false;
        for (String prefix : allowedPrefixes) {
            if (canonical.startsWith(prefix)) {
                allowed = true;
                break;
            }
        }

        if (!allowed) {
            throw new SecurityException(
                "Scripts path must be in allowed directory. " +
                "Path: " + canonical + ". " +
                "Allowed prefixes: " + String.join(", ", allowedPrefixes)
            );
        }

        logger.info("Validated scripts path: " + canonical);
        return canonical;
    }

    /**
     * Create secure temporary directory for model files.
     * CRITICAL FIX for CRITICAL-3 (Path Traversal via /tmp)
     *
     * @return Path to secure directory
     * @throws IOException if directory creation fails
     */
    private Path createSecureModelDirectory() throws IOException {
        // Create temp directory with unique name
        Path tempDir = Files.createTempDirectory("pompp_models_");

        // Set restrictive permissions (owner read/write/execute only)
        try {
            Set<PosixFilePermission> perms = PosixFilePermissions.fromString("rwx------");
            Files.setPosixFilePermissions(tempDir, perms);
        } catch (UnsupportedOperationException e) {
            // Windows doesn't support POSIX permissions, log warning
            logger.warning("POSIX permissions not supported on this platform");
        }

        logger.info("Created secure model directory: " + tempDir);
        return tempDir;
    }

    /**
     * Create ExecutorService for reader threads.
     * CRITICAL FIX for CRITICAL-5 (Thread Leak)
     *
     * @return ExecutorService with daemon threads
     */
    private ExecutorService createReaderExecutor() {
        ThreadFactory factory = new ThreadFactory() {
            private final AtomicInteger counter = new AtomicInteger(0);

            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "python-reader-" + counter.incrementAndGet());
                t.setDaemon(true);  // Daemon threads won't block JVM shutdown
                return t;
            }
        };

        return Executors.newFixedThreadPool(4, factory);
    }

    /**
     * Get secure path for model file.
     * CRITICAL FIX for CRITICAL-3 (replaces predictable /tmp paths)
     *
     * @param modelName Model name
     * @return Secure path with unpredictable filename
     * @throws IOException if file creation fails
     */
    private Path getSecureModelPath(String modelName) throws IOException {
        // Sanitize model name
        String safeName = modelName.replaceAll("[^a-zA-Z0-9_-]", "_");
        if (safeName.length() > 200) {
            safeName = safeName.substring(0, 200);
        }

        // Add UUID for unpredictability
        String fileName = safeName + "_" + UUID.randomUUID() + ".pkl";
        Path modelPath = secureModelDir.resolve(fileName);

        // Create file with restrictive permissions
        Files.createFile(modelPath);
        try {
            Set<PosixFilePermission> perms = PosixFilePermissions.fromString("rw-------");
            Files.setPosixFilePermissions(modelPath, perms);
        } catch (UnsupportedOperationException e) {
            // Windows doesn't support POSIX permissions
            logger.fine("POSIX permissions not supported");
        }

        return modelPath;
    }

    /**
     * Cleanup resources on shutdown.
     * CRITICAL FIX for CRITICAL-5 (Resource Management)
     */
    private void cleanup() {
        logger.info("Cleaning up PythonBridge resources");

        // Shutdown executor
        if (readerExecutor != null && !readerExecutor.isShutdown()) {
            readerExecutor.shutdownNow();
            try {
                if (!readerExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    logger.warning("Reader executor did not terminate in time");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                logger.warning("Interrupted while waiting for executor shutdown");
            }
        }

        // Delete temporary directory
        if (secureModelDir != null) {
            try {
                deleteDirectory(secureModelDir);
                logger.info("Deleted temporary model directory");
            } catch (IOException e) {
                logger.log(Level.WARNING, "Failed to delete temporary directory", e);
            }
        }
    }

    /**
     * Recursively delete directory.
     *
     * @param dir Directory to delete
     * @throws IOException if deletion fails
     */
    private void deleteDirectory(Path dir) throws IOException {
        if (Files.exists(dir)) {
            Files.walk(dir)
                .sorted(Comparator.reverseOrder())
                .forEach(path -> {
                    try {
                        Files.delete(path);
                    } catch (IOException e) {
                        logger.log(Level.WARNING, "Failed to delete: " + path, e);
                    }
                });
        }
    }

    /**
     * Execute Python script and return result.
     * CRITICAL FIX for MAJOR-4: Uses ExecutorService to prevent thread leaks
     *
     * @param script Python code to execute
     * @param params Parameters to pass to Python via environment
     * @return Output from Python script
     * @throws IOException if process execution fails
     * @throws RuntimeException if Python script fails or times out
     */
    private synchronized String executePython(String script, Map<String, Object> params) throws IOException {
        if (script == null || script.trim().isEmpty()) {
            throw new IllegalArgumentException("Python script cannot be null or empty");
        }
        if (params == null) {
            params = new HashMap<>();
        }

        List<String> command = new ArrayList<>();
        command.add(PYTHON_CMD);
        command.add("-c");
        command.add(script);

        ProcessBuilder pb = new ProcessBuilder(command);
        // Don't merge error stream - capture separately
        pb.redirectErrorStream(false);

        // Set environment variables for parameters
        Map<String, String> env = pb.environment();
        try {
            env.put("POMPP_PARAMS", FastJson.toJson(params));
            env.put("PYTHONPATH", scriptsPath + ":" + env.getOrDefault("PYTHONPATH", ""));
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Failed to serialize parameters to JSON", e);
            throw new RuntimeException("Failed to serialize parameters: " + e.getMessage(), e);
        }

        if (debug) {
            logger.info("Executing Python: " + script.substring(0, Math.min(50, script.length())));
        }

        Process process = null;
        Future<?> stdoutFuture = null;
        Future<?> stderrFuture = null;

        try {
            process = pb.start();
            final Process finalProcess = process;

            // Use StringBuilder with synchronization for thread-safe appends
            final StringBuilder output = new StringBuilder();
            final StringBuilder errorOutput = new StringBuilder();

            // Submit stdout reader to executor
            stdoutFuture = readerExecutor.submit(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(finalProcess.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null &&
                           !Thread.currentThread().isInterrupted()) {
                        synchronized (output) {
                            if (output.length() + line.length() > MAX_OUTPUT_SIZE) {
                                logger.warning("Process output exceeded maximum size limit");
                                finalProcess.destroyForcibly();
                                break;
                            }
                            output.append(line).append("\n");
                        }
                    }
                } catch (IOException e) {
                    if (!Thread.currentThread().isInterrupted()) {
                        logger.log(Level.WARNING, "Error reading process stdout", e);
                    }
                }
            });

            // Submit stderr reader to executor
            stderrFuture = readerExecutor.submit(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(finalProcess.getErrorStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null &&
                           !Thread.currentThread().isInterrupted()) {
                        synchronized (errorOutput) {
                            if (errorOutput.length() + line.length() > MAX_OUTPUT_SIZE) {
                                logger.warning("Process error output exceeded maximum size limit");
                                finalProcess.destroyForcibly();
                                break;
                            }
                            errorOutput.append(line).append("\n");
                        }
                    }
                } catch (IOException e) {
                    if (!Thread.currentThread().isInterrupted()) {
                        logger.log(Level.WARNING, "Error reading process stderr", e);
                    }
                }
            });

            // Wait for process with timeout
            boolean finished = process.waitFor(PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            if (!finished) {
                logger.severe("Python process timed out after " + PROCESS_TIMEOUT_SECONDS + " seconds");

                // Cancel futures BEFORE destroying process
                if (stdoutFuture != null) stdoutFuture.cancel(true);
                if (stderrFuture != null) stderrFuture.cancel(true);

                process.destroyForcibly();
                throw new RuntimeException("Python execution timed out after " + PROCESS_TIMEOUT_SECONDS + " seconds");
            }

            // Wait for reader threads to finish (with timeout)
            try {
                if (stdoutFuture != null) {
                    stdoutFuture.get(5, TimeUnit.SECONDS);
                }
                if (stderrFuture != null) {
                    stderrFuture.get(5, TimeUnit.SECONDS);
                }
            } catch (TimeoutException e) {
                logger.warning("Reader threads did not complete in time");
                if (stdoutFuture != null) stdoutFuture.cancel(true);
                if (stderrFuture != null) stderrFuture.cancel(true);
            } catch (ExecutionException e) {
                logger.log(Level.WARNING, "Reader thread failed", e);
            }

            int exitCode = process.exitValue();
            if (exitCode != 0) {
                String errorMsg = "Python script failed with exit code " + exitCode;
                synchronized (errorOutput) {
                    if (errorOutput.length() > 0) {
                        errorMsg += "\nError output: " + errorOutput.toString();
                    }
                }
                synchronized (output) {
                    if (output.length() > 0) {
                        errorMsg += "\nStandard output: " + output.toString();
                    }
                }
                logger.severe(errorMsg);
                throw new RuntimeException(errorMsg);
            }

            synchronized (output) {
                return output.toString().trim();
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.log(Level.SEVERE, "Python execution interrupted", e);
            throw new RuntimeException("Python execution interrupted", e);
        } finally {
            // Cleanup: Cancel futures and destroy process
            if (stdoutFuture != null) stdoutFuture.cancel(true);
            if (stderrFuture != null) stderrFuture.cancel(true);

            if (process != null && process.isAlive()) {
                process.destroyForcibly();
                try {
                    process.waitFor(5, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    logger.warning("Interrupted while waiting for process cleanup");
                }
            }
        }
    }

    /**
     * Train a model.
     * CRITICAL FIX: Uses secure temporary paths instead of predictable /tmp
     *
     * @param modelName Model name
     * @param modelType Type of model (e.g., LINEAR, RANDOM_FOREST)
     * @param features Training features
     * @param target Training target
     * @param options Model options
     * @return Training result as JSON
     */
    public String trainModel(String modelName, String modelType,
                            Object features, Object target, Map<String, Object> options) {
        if (debug) {
            logger.info("Training " + modelType + " model: " + modelName);
        }

        try {
            // Get secure path for model file
            Path modelPath = getSecureModelPath(modelName);

            String script = String.format(
                "import sys\n" +
                "import json\n" +
                "import os\n" +
                "sys.path.insert(0, '%s')\n" +
                "from modeling import ModelTrainer, ModelType\n" +
                "import numpy as np\n" +
                "\n" +
                "params = json.loads(os.environ['POMPP_PARAMS'])\n" +
                "features = np.array(params['features'])\n" +
                "target = np.array(params['target'])\n" +
                "model_type = ModelType[params['model_type'].upper()]\n" +
                "options = params.get('options', {})\n" +
                "\n" +
                "trainer = ModelTrainer(model_type, options)\n" +
                "metrics = trainer.train(features, target)\n" +
                "trainer.save(params['model_path'])\n" +
                "\n" +
                "print(json.dumps({'status': 'success', 'r2': metrics.r2, 'rmse': metrics.rmse}))\n",
                scriptsPath
            );

            Map<String, Object> params = new HashMap<>();
            params.put("features", features);
            params.put("target", target);
            params.put("model_type", modelType);
            params.put("options", options);
            params.put("model_path", modelPath.toString());

            String result = executePython(script, params);
            logger.info("Model training complete for: " + modelName);
            return result;
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Failed to train model: " + modelName, e);
            throw new RuntimeException("Model training failed: " + e.getMessage(), e);
        }
    }

    /**
     * Make prediction with model.
     * CRITICAL FIX: Uses secure temporary paths instead of predictable /tmp
     *
     * Note: This requires the model to have been trained in the same session,
     * as models are stored in session-specific secure temp directories.
     *
     * @param modelName Model name
     * @param features Input features for prediction
     * @return Prediction result
     */
    public double predict(String modelName, Object features) {
        logger.fine("Predicting with model: " + modelName);

        try {
            // Get secure path for model file (must already exist from training)
            Path modelPath = getSecureModelPath(modelName);

            String script = String.format(
                "import sys\n" +
                "import json\n" +
                "import os\n" +
                "sys.path.insert(0, '%s')\n" +
                "from modeling import ModelTrainer\n" +
                "import numpy as np\n" +
                "\n" +
                "params = json.loads(os.environ['POMPP_PARAMS'])\n" +
                "features = np.array([params['features']])\n" +
                "\n" +
                "trainer = ModelTrainer.load(params['model_path'])\n" +
                "prediction = trainer.predict(features)[0]\n" +
                "\n" +
                "print(prediction)\n",
                scriptsPath
            );

            Map<String, Object> params = new HashMap<>();
            params.put("features", features);
            params.put("model_path", modelPath.toString());

            String result = executePython(script, params);
            return Double.parseDouble(result);
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Failed to make prediction with model: " + modelName, e);
            throw new RuntimeException("Prediction failed: " + e.getMessage(), e);
        } catch (NumberFormatException e) {
            logger.log(Level.SEVERE, "Invalid prediction result from model: " + modelName, e);
            throw new RuntimeException("Invalid prediction result: " + e.getMessage(), e);
        }
    }

    /**
     * Set CPU frequency
     */
    public void setFrequency(String nodeSpec, double freq, String unit) {
        // logger.info("Setting frequency: {} to {} {}", nodeSpec, freq, unit);

        String script = String.format(
            "import sys\n" +
            "import json\n" +
            "import os\n" +
            "sys.path.insert(0, '%s')\n" +
            "from power_control import FrequencyControl, FrequencyUnit\n" +
            "\n" +
            "params = json.loads(os.environ['POMPP_PARAMS'])\n" +
            "freq_ctrl = FrequencyControl()\n" +
            "unit = FrequencyUnit[params['unit']]\n" +
            "\n" +
            "if params['node_spec'] == 'ALL_NODES':\n" +
            "    freq_ctrl.set_frequency_all(params['freq'], unit)\n" +
            "else:\n" +
            "    cpu = int(params['node_spec'].split()[1])\n" +
            "    freq_ctrl.set_frequency(cpu, params['freq'], unit)\n" +
            "\n" +
            "print('Frequency set successfully')\n",
            scriptsPath
        );

        Map<String, Object> params = new HashMap<>();
        params.put("node_spec", nodeSpec);
        params.put("freq", freq);
        params.put("unit", unit);

        try {
            executePython(script, params);
        } catch (IOException e) {
            System.err.println("Failed to set frequency");
            throw new RuntimeException("Set frequency failed: " + e.getMessage(), e);
        }
    }

    /**
     * Set RAPL power cap
     */
    public void setPowerCap(String nodeSpec, String domain, double power, String unit) {
        // logger.info("Setting power cap: {} {} to {} {}", nodeSpec, domain, power, unit);

        String script = String.format(
            "import sys\n" +
            "import json\n" +
            "import os\n" +
            "sys.path.insert(0, '%s')\n" +
            "from power_control import RAPLControl, PowerDomain\n" +
            "\n" +
            "params = json.loads(os.environ['POMPP_PARAMS'])\n" +
            "rapl = RAPLControl()\n" +
            "domain = PowerDomain[params['domain'].upper()]\n" +
            "\n" +
            "if params['node_spec'] == 'ALL_NODES':\n" +
            "    for socket in range(rapl.get_num_sockets()):\n" +
            "        rapl.set_power_limit(domain, socket, params['power'])\n" +
            "else:\n" +
            "    socket = int(params['node_spec'].split()[1])\n" +
            "    rapl.set_power_limit(domain, socket, params['power'])\n" +
            "\n" +
            "print('Power cap set successfully')\n",
            scriptsPath
        );

        Map<String, Object> params = new HashMap<>();
        params.put("node_spec", nodeSpec);
        params.put("domain", domain);
        params.put("power", power);

        try {
            executePython(script, params);
        } catch (IOException e) {
            System.err.println("Failed to set power cap");
            throw new RuntimeException("Set power cap failed: " + e.getMessage(), e);
        }
    }

    /**
     * Create plot
     */
    public void createPlot(String plotType, Object xData, Object yData,
                          String title, String savePath) {
        // logger.info("Creating {} plot: {}", plotType, title);

        String script = String.format(
            "import sys\n" +
            "import json\n" +
            "import os\n" +
            "sys.path.insert(0, '%s')\n" +
            "from visualization import Plotter\n" +
            "import numpy as np\n" +
            "\n" +
            "params = json.loads(os.environ['POMPP_PARAMS'])\n" +
            "plotter = Plotter()\n" +
            "\n" +
            "x_data = np.array(params['x_data'])\n" +
            "y_data = np.array(params['y_data'])\n" +
            "\n" +
            "plot_type = params['plot_type'].lower()\n" +
            "if plot_type == 'line':\n" +
            "    plotter.plot_line(x_data, y_data, title=params['title'])\n" +
            "elif plot_type == 'scatter':\n" +
            "    plotter.plot_scatter(x_data, y_data, title=params['title'])\n" +
            "elif plot_type == 'pareto':\n" +
            "    plotter.plot_pareto(x_data, y_data, title=params['title'])\n" +
            "elif plot_type == 'bar':\n" +
            "    plotter.plot_bar(params['x_data'], y_data, title=params['title'])\n" +
            "elif plot_type == 'histogram':\n" +
            "    plotter.plot_histogram(y_data, title=params['title'])\n" +
            "\n" +
            "if params['save_path']:\n" +
            "    plotter.save(params['save_path'])\n" +
            "else:\n" +
            "    plotter.show()\n" +
            "\n" +
            "print('Plot created successfully')\n",
            scriptsPath
        );

        Map<String, Object> params = new HashMap<>();
        params.put("plot_type", plotType);
        params.put("x_data", xData);
        params.put("y_data", yData);
        params.put("title", title != null ? title : "");
        params.put("save_path", savePath);

        try {
            executePython(script, params);
        } catch (IOException e) {
            System.err.println("Failed to create plot");
            throw new RuntimeException("Plot creation failed: " + e.getMessage(), e);
        }
    }

    /**
     * Sample metrics from nodes.
     *
     * @param metricType Type of metric to sample (power, energy, etc.)
     * @param nodeSpec Node specification
     * @param interval Sampling interval in seconds
     * @param duration Total duration in seconds
     * @return List of sampled metric values
     * @throws RuntimeException if sampling fails
     */
    public List<Double> sampleMetrics(String metricType, String nodeSpec,
                                      double interval, double duration) {
        logger.info("Sampling " + metricType + " from " + nodeSpec);

        String script = String.format(
            "import sys\n" +
            "import json\n" +
            "import os\n" +
            "import time\n" +
            "sys.path.insert(0, '%s')\n" +
            "from monitoring import MetricSampler, MetricType\n" +
            "\n" +
            "params = json.loads(os.environ['POMPP_PARAMS'])\n" +
            "sampler = MetricSampler()\n" +
            "metric_type = MetricType[params['metric_type'].upper()]\n" +
            "\n" +
            "samples = sampler.sample(\n" +
            "    metric_type,\n" +
            "    params['node_spec'],\n" +
            "    params['interval'],\n" +
            "    params['duration']\n" +
            ")\n" +
            "\n" +
            "print(json.dumps(samples))\n",
            scriptsPath
        );

        Map<String, Object> params = new HashMap<>();
        params.put("metric_type", metricType);
        params.put("node_spec", nodeSpec);
        params.put("interval", interval);
        params.put("duration", duration);

        try {
            String result = executePython(script, params);
            // Parse JSON array result
            String[] values = result.replace("[", "").replace("]", "").split(",");
            List<Double> data = new ArrayList<>();
            for (String val : values) {
                data.add(Double.parseDouble(val.trim()));
            }
            return data;
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Failed to sample metrics", e);
            throw new RuntimeException("Metric sampling failed: " + e.getMessage(), e);
        }
    }

    /**
     * Enable or disable debug mode.
     *
     * @param debug true to enable debug logging
     */
    public void setDebug(boolean debug) {
        this.debug = debug;
    }

    /**
     * Get debug mode status.
     *
     * @return true if debug mode is enabled
     */
    public boolean isDebug() {
        return debug;
    }
}
