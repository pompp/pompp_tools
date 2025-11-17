# PomPP DSL v2.0 - Fat JAR Distribution

This directory contains scripts to build and install the PomPP DSL as a single, self-contained executable.

## What is a Fat JAR?

A "fat JAR" (also called "uber-JAR") is a single JAR file that contains all dependencies bundled together. This makes distribution and installation much easier compared to managing multiple JAR files.

**Benefits:**
- ✅ Single file distribution (2.2MB)
- ✅ No classpath configuration needed
- ✅ Can be installed system-wide
- ✅ Works from any directory
- ✅ Professional user experience

## Quick Start

### 1. Build the Fat JAR

```bash
cd /path/to/pompp_tools/src/dsl
./build-fatjar.sh
```

This creates:
- `build/pompp-dsl-fat.jar` - The complete DSL with all dependencies
- `build/pompp-dsl` - Executable wrapper script

**Build time:** ~10-15 seconds
**JAR size:** ~2.2 MB (includes ANTLR runtime)

### 2. Test Locally (No Installation)

```bash
# Run from the build directory
./build/pompp-dsl examples/workflow.pompp

# Or from anywhere
/path/to/pompp_tools/src/dsl/build/pompp-dsl myworkflow.pompp

# Interactive mode
./build/pompp-dsl -i
```

### 3. Install System-Wide (Optional)

```bash
sudo ./install.sh
```

This installs:
- `/usr/local/lib/pompp-dsl-fat.jar` - The JAR file
- `/usr/local/share/pompp-dsl/scripts/` - Python modules
- `/usr/local/bin/pompp-dsl` - Executable command
- `/usr/local/bin/pompp` - Short alias

After installation, use from anywhere:

```bash
# Full command
pompp-dsl workflow.pompp

# Short alias
pompp workflow.pompp

# Interactive REPL
pompp -i
```

### 4. Uninstall

```bash
sudo ./uninstall.sh
```

## Usage Examples

### Basic Usage

```bash
# Run a workflow script
pompp-dsl examples/comprehensive_workflow.pompp

# Interactive mode
pompp-dsl -i
>>> CREATE JOB test
>>> SET test NUM_NODES 16
>>> SUBMIT test
>>> exit
```

### Advanced Usage

```bash
# With debug output
pompp-dsl --debug workflow.pompp

# Specify custom scripts path
pompp-dsl --scripts-path /opt/pompp/scripts workflow.pompp

# Dump interpreter state
pompp-dsl --dump-state workflow.pompp
```

## File Structure

```
src/dsl/
├── build-fatjar.sh          # Build script (creates fat JAR)
├── install.sh               # System-wide installation
├── uninstall.sh             # Remove installed files
├── build/
│   ├── pompp-dsl-fat.jar   # Self-contained executable JAR
│   └── pompp-dsl           # Wrapper script
├── lib/
│   └── antlr-4.13.1-complete.jar  # Downloaded during build
└── README-FATJAR.md         # This file
```

## Comparison: .sh wrapper vs Fat JAR

| Feature | Original run-dsl.sh | Fat JAR (pompp-dsl) |
|---------|---------------------|---------------------|
| Files needed | 2 JARs | 1 JAR |
| Installation | Manual | `sudo ./install.sh` |
| Run from anywhere | ❌ No | ✅ Yes |
| User experience | Development tool | Production CLI |
| Distribution | Zip 2 files | Single download |
| File size | 168KB (2 files) | 2.2MB (1 file) |

## How It Works

### Build Process

1. **Generate parser** from ANTLR grammar
2. **Compile** all Java sources
3. **Extract** ANTLR JAR contents
4. **Merge** compiled classes with ANTLR runtime
5. **Package** into single JAR with manifest
6. **Create** executable wrapper script

### Wrapper Script

The `pompp-dsl` wrapper:
- Detects if running from build/ (development) or /usr/local/bin (production)
- Automatically finds Python scripts directory
- Passes `--scripts-path` to Java application
- Executes with: `java -jar pompp-dsl-fat.jar`

### Python Integration

The DSL needs access to Python modules in `scripts/`:
- **Development**: Resolves to `pompp_tools/scripts`
- **Production**: Installed to `/usr/local/share/pompp-dsl/scripts`

The wrapper automatically detects and configures the correct path.

## Troubleshooting

### Error: Cannot find pompp-dsl-fat.jar

**Solution:** Run `./build-fatjar.sh` first

### Error: ModuleNotFoundError: No module named 'modeling'

**Cause:** Python scripts directory not found

**Solutions:**
- Development: Ensure you're running from pompp_tools repo
- Production: Run `sudo ./install.sh` to install scripts
- Manual: Use `--scripts-path /path/to/scripts`

### Error: Permission denied

**Solution:** Make wrapper executable:
```bash
chmod +x build/pompp-dsl
```

### Java not found

**Solution:** Install Java 11 or higher:
```bash
sudo apt install openjdk-11-jdk  # Ubuntu/Debian
sudo yum install java-11-openjdk  # RHEL/CentOS
```

## Requirements

- **Java**: JDK 11 or higher
- **Python**: Python 3.7+ with packages:
  - numpy
  - scikit-learn
  - matplotlib (optional, for visualization)
- **Disk space**: ~3MB for JAR + Python modules
- **Internet**: Only for initial ANTLR download (12MB)

## Development Workflow

```bash
# 1. Make changes to Java sources
vim src/interpreter/Interpreter.java

# 2. Rebuild fat JAR
./build-fatjar.sh

# 3. Test locally
./build/pompp-dsl examples/test.pompp

# 4. When ready, install system-wide
sudo ./install.sh

# 5. Test installed version
pompp examples/test.pompp
```

## Why Fat JAR?

Fat JAR is the standard approach for Java CLI tools because:

1. **Single file**: Easy to download, copy, and distribute
2. **No dependencies**: Users don't manage classpaths
3. **Professional**: Expected behavior for production tools
4. **Standard practice**: Maven, Gradle, SBT all support it
5. **Installation**: Can be installed to PATH like any binary

Examples of popular fat JAR tools:
- Apache Spark
- Elasticsearch
- Apache Kafka tools
- Many CI/CD tools

## License

Copyright (c) 2024, The PomPP research team.
