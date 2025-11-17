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
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.logging.*;

public class PythonBridge {
    private static final String PYTHON_CMD = "python3";
    private static final int PROCESS_TIMEOUT_SECONDS = 300; // 5 minutes
    private static final int MAX_OUTPUT_SIZE = 10_000_000; // 10MB
    private static final Logger logger = Logger.getLogger(PythonBridge.class.getName());

    private volatile boolean debug = false;
    private final String scriptsPath;

    public PythonBridge(String scriptsPath) {
        this.scriptsPath = scriptsPath;
    }

    /**
     * Execute Python script and return result.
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
            env.put("POMPP_PARAMS", SimpleJson.toJson(params));
            env.put("PYTHONPATH", scriptsPath + ":" + env.getOrDefault("PYTHONPATH", ""));
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Failed to serialize parameters to JSON", e);
            throw new RuntimeException("Failed to serialize parameters: " + e.getMessage(), e);
        }

        if (debug) {
            logger.info("Executing Python: " + script.substring(0, Math.min(50, script.length())));
        }

        Process process = null;
        try {
            process = pb.start();

            // Read stdout and stderr separately
            final Process finalProcess = process;
            StringBuilder output = new StringBuilder();
            StringBuilder errorOutput = new StringBuilder();

            // Read stdout
            Thread stdoutReader = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(finalProcess.getInputStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (output.length() + line.length() > MAX_OUTPUT_SIZE) {
                            logger.warning("Process output exceeded maximum size limit");
                            break;
                        }
                        output.append(line).append("\n");
                    }
                } catch (IOException e) {
                    logger.log(Level.WARNING, "Error reading process stdout", e);
                }
            });

            // Read stderr
            Thread stderrReader = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(finalProcess.getErrorStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (errorOutput.length() + line.length() > MAX_OUTPUT_SIZE) {
                            logger.warning("Process error output exceeded maximum size limit");
                            break;
                        }
                        errorOutput.append(line).append("\n");
                    }
                } catch (IOException e) {
                    logger.log(Level.WARNING, "Error reading process stderr", e);
                }
            });

            stdoutReader.start();
            stderrReader.start();

            // Wait for process with timeout
            boolean finished = process.waitFor(PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            if (!finished) {
                logger.severe("Python process timed out after " + PROCESS_TIMEOUT_SECONDS + " seconds");
                process.destroyForcibly();
                throw new RuntimeException("Python execution timed out after " + PROCESS_TIMEOUT_SECONDS + " seconds");
            }

            // Wait for reader threads to finish
            stdoutReader.join(5000);
            stderrReader.join(5000);

            int exitCode = process.exitValue();
            if (exitCode != 0) {
                String errorMsg = "Python script failed with exit code " + exitCode;
                if (errorOutput.length() > 0) {
                    errorMsg += "\nError output: " + errorOutput.toString();
                }
                if (output.length() > 0) {
                    errorMsg += "\nStandard output: " + output.toString();
                }
                logger.severe(errorMsg);
                throw new RuntimeException(errorMsg);
            }

            return output.toString().trim();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.log(Level.SEVERE, "Python execution interrupted", e);
            throw new RuntimeException("Python execution interrupted", e);
        } finally {
            // Ensure process is always destroyed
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
     * Train a model
     */
    public String trainModel(String modelName, String modelType,
                            Object features, Object target, Map<String, Object> options) {
        if (debug) {
            System.err.println("Training " + modelType + " model: " + modelName);
        }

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
        params.put("model_path", "/tmp/" + modelName + ".pkl");

        try {
            String result = executePython(script, params);
            // logger.info("Model training complete: {}", result);
            return result;
        } catch (IOException e) {
            System.err.println("Failed to train model");
            throw new RuntimeException("Model training failed: " + e.getMessage(), e);
        }
    }

    /**
     * Make prediction with model
     */
    public double predict(String modelName, Object features) {
        // logger.info("Predicting with model: {}", modelName);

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
        params.put("model_path", "/tmp/" + modelName + ".pkl");

        try {
            String result = executePython(script, params);
            return Double.parseDouble(result);
        } catch (IOException e) {
            System.err.println("Failed to make prediction");
            throw new RuntimeException("Prediction failed: " + e.getMessage(), e);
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
