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
import java.util.stream.Collectors;

public class PythonBridge {
    private static final String PYTHON_CMD = "python3";
    private boolean debug = false;

    private String scriptsPath;

    public PythonBridge(String scriptsPath) {
        this.scriptsPath = scriptsPath;
    }

    /**
     * Execute Python script and return result
     */
    private String executePython(String script, Map<String, Object> params) throws IOException {
        List<String> command = new ArrayList<>();
        command.add(PYTHON_CMD);
        command.add("-c");
        command.add(script);

        ProcessBuilder pb = new ProcessBuilder(command);
        pb.redirectErrorStream(true);

        // Set environment variables for parameters
        Map<String, String> env = pb.environment();
        env.put("POMPP_PARAMS", SimpleJson.toJson(params));
        env.put("PYTHONPATH", scriptsPath + ":" + env.getOrDefault("PYTHONPATH", ""));

        if (debug) {
            System.err.println("Executing Python: " + script.substring(0, Math.min(50, script.length())));
        }

        Process process = pb.start();

        // Read output
        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.append(line).append("\n");
            }
        }

        try {
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                throw new RuntimeException("Python script failed with exit code " + exitCode +
                                         "\nOutput: " + output.toString());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Python execution interrupted", e);
        }

        return output.toString().trim();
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
     * Sample metrics
     */
    public List<Double> sampleMetrics(String metricType, String nodeSpec,
                                      double interval, double duration) {
        // logger.info("Sampling {} from {}", metricType, nodeSpec);

        // For now, return simulated data
        // TODO: Implement actual sampling via Python
        List<Double> data = new ArrayList<>();
        int numSamples = (int) (duration / interval);
        Random random = new Random();

        for (int i = 0; i < numSamples; i++) {
            data.add(100.0 + random.nextDouble() * 50.0);
        }

        return data;
    }
}
