# PomPP DSL v2.0 - Modeling and Visualization Guide

**Version:** 2.0
**Date:** November 17, 2024

## Overview

PomPP DSL v2.0 provides comprehensive support for power/performance modeling, power knob manipulation, and visualization. This enables data-driven optimization workflows for HPC systems.

## Table of Contents

1. [Modeling Features](#modeling-features)
2. [Power Knob Control](#power-knob-control)
3. [Visualization](#visualization)
4. [Data Collection](#data-collection)
5. [Complete Examples](#complete-examples)

---

## Modeling Features

### Supported Model Types

#### Linear Regression
```pompp
TRAIN MODEL myModel LINEAR FROM $trainingData TARGET $targetValues
```

#### Polynomial Regression
```pompp
# Degree 2 polynomial
TRAIN MODEL myModel POLYNOMIAL DEGREE 2 FROM $data TARGET $target

# Degree 3 polynomial
TRAIN MODEL myModel POLYNOMIAL DEGREE 3 FROM $data TARGET $target
```

#### Ridge Regression (L2 regularization)
```pompp
TRAIN MODEL myModel RIDGE ALPHA 1.0 FROM $data TARGET $target
```

#### Lasso Regression (L1 regularization)
```pompp
TRAIN MODEL myModel LASSO ALPHA 0.5 FROM $data TARGET $target
```

#### Random Forest
```pompp
TRAIN MODEL myModel RF FROM $data TARGET $target OPTIONS {
    n_estimators = 100,
    max_depth = 10
}
```

#### Gradient Boosting
```pompp
TRAIN MODEL myModel GBM FROM $data TARGET $target OPTIONS {
    n_estimators = 100,
    learning_rate = 0.1,
    max_depth = 3
}
```

#### Support Vector Regression
```pompp
TRAIN MODEL myModel SVR FROM $data TARGET $target OPTIONS {
    kernel = 'rbf',
    C = 1.0
}
```

#### Neural Network
```pompp
# Neural network with 2 hidden layers (100, 50 neurons)
TRAIN MODEL myModel NN LAYERS [100, 50] FROM $data TARGET $target OPTIONS {
    activation = 'relu',
    learning_rate = 0.001
}
```

### Model Training

**Full Syntax:**
```pompp
TRAIN MODEL modelName modelType FROM dataSource
    FEATURES featureList
    TARGET targetVariable
    OPTIONS modelOptions
```

**Example:**
```pompp
# Prepare data
$features = {
    'frequency': [1200, 1600, 2000, 2400, 2800],
    'num_cores': [24, 24, 24, 24, 24],
    'power_cap': [100, 120, 140, 160, 180]
}

$power = [95, 115, 138, 162, 185]

# Train model
CREATE MODEL powerModel
TRAIN MODEL powerModel POLYNOMIAL DEGREE 2
    FROM $features
    TARGET $power
    OPTIONS {
        cross_validate = TRUE,
        test_size = 0.2
    }
```

### Making Predictions

```pompp
# Predict single value
$newFeatures = {
    'frequency': 2200,
    'num_cores': 24,
    'power_cap': 150
}
PREDICT $predictedPower USING powerModel WITH $newFeatures

# Batch predictions
LOOP $freq IN 1200 -> 3000 DO
    $features = {'frequency': $freq}
    PREDICT $power USING powerModel WITH $features
    PRINT $freq
    PRINT ': '
    PRINT $power
    PRINT 'W'
END LOOP
```

### Model Evaluation

```pompp
# Evaluate with multiple metrics
EVALUATE powerModel ON $testData METRICS R2, RMSE, MAE, MSE

# Evaluate and display results
EVALUATE powerModel ON $testData METRICS ALL
```

**Available Metrics:**
- `MSE` - Mean Squared Error
- `RMSE` - Root Mean Squared Error
- `MAE` - Mean Absolute Error
- `R2` - R-squared (coefficient of determination)
- `ALL` - All metrics

### Model Comparison

```pompp
# Compare multiple models
COMPARE MODELS model1, model2, model3
    ON $testData
    SHOW R2

# Show all metrics
COMPARE MODELS linearModel, polyModel, rfModel
    ON $testData
    SHOW ALL
```

### Save and Load Models

```pompp
# Save model
SAVE MODEL powerModel TO '/home/user/models/power_v1.pkl'

# Load model
LOAD MODEL savedModel FROM '/home/user/models/power_v1.pkl'

# Use loaded model
PREDICT $result USING savedModel WITH $newData
```

---

## Power Knob Control

### Frequency Control (DVFS)

**Set frequency for specific nodes:**
```pompp
# Set frequency in MHz
SET_FREQ NODE 0 2400 MHZ

# Set frequency in GHz
SET_FREQ NODE 0 2.4 GHZ

# Set frequency for multiple nodes
SET_FREQ NODES [0, 1, 2, 3] 2200 MHZ

# Set frequency for all nodes
SET_FREQ ALL_NODES 2400 MHZ
```

### RAPL Power Capping

**Power domains:**
- `PKG` / `PACKAGE` - Package (socket) power
- `DRAM` / `MEMORY` - Memory power
- `PP0` / `CORE` - Core power
- `PP1` / `GPU` - Graphics/Uncore power
- `PSYS` / `PLATFORM` - Platform power (Skylake+)

**Set power caps:**
```pompp
# Set package power limit
SET_POWER_CAP NODE 0 PKG 150 WATTS

# Set DRAM power limit
SET_POWER_CAP NODE 0 DRAM 50 W

# Set for all nodes
SET_POWER_CAP ALL_NODES PKG 120 WATTS

# Set multiple domains
SET_POWER_CAP NODE 0 PKG 150 WATTS
SET_POWER_CAP NODE 0 DRAM 40 WATTS
```

### CPU Governor Control

**Available governors:**
- `PERFORMANCE` - Maximum frequency
- `POWERSAVE` - Minimum frequency
- `ONDEMAND` - Dynamic frequency based on load
- `CONSERVATIVE` - Gradual frequency changes
- `USERSPACE` - User-controlled frequency
- `SCHEDUTIL` - Scheduler-driven frequency

**Set governor:**
```pompp
# Set for specific node
SET_GOVERNOR NODE 0 PERFORMANCE

# Set for all nodes
SET_GOVERNOR ALL_NODES ONDEMAND

# Use USERSPACE for manual frequency control
SET_GOVERNOR ALL_NODES USERSPACE
SET_FREQ ALL_NODES 2400 MHZ
```

### Core Control

**Enable/disable CPU cores:**
```pompp
# Online cores
SET_CORES NODE 0 ONLINE 24

# Offline cores
SET_CORES NODE 0 OFFLINE 12

# Set active cores across all nodes
SET_CORES ALL_NODES ACTIVE 20
```

### Process Affinity

**Pin processes to specific cores:**
```pompp
# Pin process to specific core
SET_AFFINITY PROCESS 12345 CORE 0

# Pin process to specific cores
SET_AFFINITY PROCESS 12345 CORES [0, 1, 2, 3]

# Pin thread to socket
SET_AFFINITY THREAD 67890 SOCKET 0
```

---

## Visualization

### Plot Types

#### Line Plot
```pompp
PLOT LINE $timeData VS $powerData
    TITLE 'Power Over Time'
    SAVE '/home/user/plots/power_timeline.png'
```

#### Scatter Plot
```pompp
PLOT SCATTER $powerData VS $perfData
    TITLE 'Performance vs Power'
    SAVE '/home/user/plots/scatter.png'
```

#### Bar Chart
```pompp
$configs = ['Config A', 'Config B', 'Config C']
$values = [120, 135, 145]

PLOT BAR $configs VS $values
    TITLE 'Power Consumption by Configuration'
    SAVE '/home/user/plots/bar.png'
```

#### Histogram
```pompp
PLOT HISTOGRAM $powerMeasurements
    TITLE 'Power Distribution'
    SAVE '/home/user/plots/histogram.png'
```

#### Heatmap
```pompp
# 2D data: frequency vs num_cores, showing power
PLOT HEATMAP $powerMatrix
    TITLE 'Power Consumption Heatmap'
    SAVE '/home/user/plots/heatmap.png'
```

#### Pareto Frontier
```pompp
# Minimize power, maximize performance
PLOT PARETO $powerConfigs VS $perfConfigs
    TITLE 'Pareto Optimal Configurations'
    SAVE '/home/user/plots/pareto.png'
```

### Charts

#### Pie Chart
```pompp
$labels = ['PKG', 'DRAM', 'Other']
$values = [120, 40, 15]

CHART PIE $values
    TITLE 'Power Breakdown'
    LABELS $labels
    SAVE '/home/user/plots/pie.png'
```

#### Timeline Chart
```pompp
CHART TIMELINE $eventData
    TITLE 'Job Execution Timeline'
    SAVE '/home/user/plots/timeline.png'
```

### Interactive Dashboards

```pompp
# Create real-time dashboard
DASHBOARD myDashboard WITH
    LINE $timeData VS $powerData,
    SCATTER $powerData VS $perfData,
    METRIC $currentPower,
    GAUGE $powerLimit
LAYOUT GRID 2x2
REFRESH 5  # Refresh every 5 seconds
```

**Widget types:**
- `LINE` - Line plot
- `SCATTER` - Scatter plot
- `BAR` - Bar chart
- `METRIC` - Single value display
- `GAUGE` - Progress/limit indicator
- `TABLE` - Data table

**Layout options:**
- `GRID NxM` - Grid layout (e.g., GRID 2x2)
- `ROWS N` - N rows
- `COLS M` - M columns

### Data Export

```pompp
# Export to CSV
EXPORT $measurementData TO '/home/user/data/results.csv' FORMAT CSV

# Export to JSON
EXPORT $measurementData TO '/home/user/data/results.json' FORMAT JSON

# Export to XML
EXPORT $measurementData TO '/home/user/data/results.xml' FORMAT XML

# Export plot to image
EXPORT CURRENT_PLOT TO '/home/user/plots/result.png' FORMAT PNG
EXPORT CURRENT_PLOT TO '/home/user/plots/result.svg' FORMAT SVG
```

---

## Data Collection

### Sampling Metrics

**Available metrics:**
- `POWER` - Power consumption
- `ENERGY` - Energy consumption
- `FREQUENCY` - CPU frequency
- `TEMPERATURE` - Temperature
- `UTILIZATION` - CPU utilization
- `PERFORMANCE` - Application performance
- `INSTRUCTIONS` - Instruction count
- `CYCLES` - CPU cycles
- `IPC` - Instructions per cycle
- `CACHE_MISSES` - Cache miss rate
- `MEMORY_BW` - Memory bandwidth
- `ALL_METRICS` - All available metrics

**Sample metrics:**
```pompp
# Sample power for 60 seconds at 1-second intervals
SAMPLE POWER
    FROM ALL_NODES
    INTERVAL 1.0
    DURATION 60
    INTO $powerData

# Sample all metrics
SAMPLE ALL_METRICS
    FROM NODE 0
    INTERVAL 0.5
    DURATION 30
    INTO $allData
```

### Collecting Metrics

```pompp
# Collect specific metrics
COLLECT POWER, ENERGY, FREQUENCY
    FROM ALL_NODES
    INTO $metrics

# Collect from specific nodes
COLLECT POWER
    FROM NODES [0, 1, 2]
    INTO $powerData
```

### Aggregating Data

```pompp
# Calculate mean
AGGREGATE $powerData USING MEAN INTO $avgPower

# Calculate sum
AGGREGATE $energyData USING SUM INTO $totalEnergy

# Calculate statistics
AGGREGATE $data USING MIN INTO $minValue
AGGREGATE $data USING MAX INTO $maxValue
AGGREGATE $data USING MEDIAN INTO $medianValue
AGGREGATE $data USING STDDEV INTO $stdDev

# Percentiles
AGGREGATE $data USING PERCENTILE 95 INTO $p95
```

### Monitoring Block

```pompp
# Monitor power and react to changes
MONITOR POWER FROM ALL_NODES DO
    COLLECT POWER INTO $currentPower
    AGGREGATE $currentPower USING MAX INTO $maxPower

    # React if power too high
    IF ($maxPower > 200.0) THEN
        PRINT 'Power limit exceeded!'
        SET_POWER_CAP ALL_NODES PKG 180 WATTS
    END IF
END MONITOR
```

---

## Complete Examples

### Example 1: Power Model Training and Prediction

```pompp
# Collect training data
$frequencies = []
$powers = []

LOOP $freq IN 1200 -> 3000 DO
    SET_FREQ ALL_NODES $freq MHZ
    SAMPLE POWER DURATION 10 INTO $p
    AGGREGATE $p USING MEAN INTO $avgPower

    $frequencies = $frequencies + [$freq]
    $powers = $powers + [$avgPower]
END LOOP

# Train model
CREATE MODEL powerModel
TRAIN MODEL powerModel POLYNOMIAL DEGREE 2
    FROM {'frequency': $frequencies}
    TARGET $powers

# Make prediction
PREDICT $predicted USING powerModel WITH {'frequency': 2500}
PRINT 'Predicted power at 2.5 GHz: '
PRINT $predicted
PRINT 'W'

# Save model
SAVE MODEL powerModel TO '/home/user/models/power.pkl'
```

### Example 2: Pareto Optimization

```pompp
# Generate configurations
$powerResults = []
$perfResults = []
$configNames = []

LOOP $freq IN 1200 -> 3000 DO
    LOOP $powercap IN 100 -> 200 DO
        # Test configuration
        SET_FREQ ALL_NODES $freq MHZ
        SET_POWER_CAP ALL_NODES PKG $powercap WATTS

        # Run benchmark
        SAMPLE POWER DURATION 30 INTO $p
        SAMPLE PERFORMANCE DURATION 30 INTO $perf

        AGGREGATE $p USING MEAN INTO $avgPower
        AGGREGATE $perf USING MEAN INTO $avgPerf

        $powerResults = $powerResults + [$avgPower]
        $perfResults = $perfResults + [$avgPerf]
        $configNames = $configNames + ['F' + $freq + 'P' + $powercap]
    END LOOP
END LOOP

# Plot Pareto frontier
PLOT PARETO $powerResults VS $perfResults
    TITLE 'Pareto Frontier Analysis'
    SAVE '/home/user/results/pareto.png'

# Export results
EXPORT {'power': $powerResults, 'perf': $perfResults, 'config': $configNames}
    TO '/home/user/results/pareto.csv'
    FORMAT CSV
```

### Example 3: Adaptive Power Management

```pompp
# Load trained model
LOAD MODEL perfModel FROM '/home/user/models/performance.pkl'

# Performance target
$targetPerf = 100.0  # GFLOPS

# Find minimum power configuration
$optimalFreq = 0
$minPower = 999999.0

LOOP $testFreq IN 1200 -> 3000 DO
    PREDICT $predPerf USING perfModel WITH {'frequency': $testFreq}

    IF ($predPerf >= $targetPerf) THEN
        SAMPLE POWER DURATION 5 INTO $p
        AGGREGATE $p USING MEAN INTO $power

        IF ($power < $minPower) THEN
            $minPower = $power
            $optimalFreq = $testFreq
        END IF
    END IF
END LOOP

# Apply optimal configuration
PRINT 'Optimal frequency: '
PRINT $optimalFreq
PRINT ' MHz'

SET_FREQ ALL_NODES $optimalFreq MHZ
SET_POWER_CAP ALL_NODES PKG $minPower * 1.05 WATTS
```

### Example 4: Multi-Node Heterogeneous Configuration

```pompp
# Train separate models for each node type
$nodeTypes = ['compute', 'memory', 'io']

LOOP $type OVER $nodeTypes DO
    # Collect data for this node type
    COLLECT POWER, PERFORMANCE
        FROM NODES $type
        INTO $data

    # Train model
    CREATE MODEL model_$type
    TRAIN MODEL model_$type RF
        FROM $data.features
        TARGET $data.power
        OPTIONS {n_estimators = 100}

    # Save model
    SAVE MODEL model_$type TO '/home/user/models/' + $type + '.pkl'
END LOOP

# Apply heterogeneous configuration
LOOP $type OVER $nodeTypes DO
    LOAD MODEL model_$type FROM '/home/user/models/' + $type + '.pkl'

    # Find optimal frequency for this node type
    PREDICT $optFreq USING model_$type WITH $constraints

    # Apply to nodes of this type
    SET_FREQ NODES $type $optFreq MHZ
END LOOP
```

---

## Best Practices

### 1. Model Training
- Collect sufficient training data (50+ samples minimum)
- Use cross-validation to avoid overfitting
- Start with simple models (linear) before trying complex ones
- Compare multiple model types
- Save trained models for reuse

### 2. Power Control
- Always validate power limits are within hardware specifications
- Use RAPL power capping for precise control
- Combine frequency scaling with power capping for best results
- Monitor actual power consumption to verify limits

### 3. Visualization
- Export data in addition to creating plots
- Use Pareto frontiers for multi-objective optimization
- Create dashboards for real-time monitoring
- Save high-resolution plots (300+ DPI) for publications

### 4. Data Collection
- Sample at appropriate intervals (not too frequent)
- Aggregate data to reduce noise
- Monitor continuously during long-running jobs
- Export raw data for offline analysis

---

## See Also

- [DSL_V2_ENHANCEMENTS.md](DSL_V2_ENHANCEMENTS.md) - Core DSL v2.0 features
- [DSL_LANGUAGE_REFERENCE.md](DSL_LANGUAGE_REFERENCE.md) - Complete language reference
- [MODERNIZATION_PLAN.md](MODERNIZATION_PLAN.md) - Overall modernization roadmap

## Implementation Status

### ✅ Completed (Grammar)
- [x] Model training statements
- [x] Power knob control statements
- [x] Visualization statements
- [x] Data collection statements
- [x] All model types
- [x] All plot types

### 🚧 In Progress (Implementation)
- [x] Python modeling module (scikit-learn)
- [x] Python visualization module (matplotlib)
- [x] Python power control modules
- [ ] DSL interpreter integration
- [ ] End-to-end testing

### 📋 Planned
- [ ] GPU power control
- [ ] Network power management
- [ ] Storage power optimization
- [ ] ML model auto-tuning
- [ ] Real-time adaptive control

---

Copyright (c) 2024, The PomPP research team.
