#!/bin/bash
#
# Build script for PomPP DSL v2.0 - Fat JAR Edition
# Creates a single executable JAR with all dependencies bundled
#
# Copyright (c) 2024, The PomPP research team.

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

echo -e "${GREEN}Building PomPP DSL v2.0 (Fat JAR)...${NC}"

# Directories
DSL_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SRC_DIR="$DSL_DIR/src"
BUILD_DIR="$DSL_DIR/build"
LIB_DIR="$DSL_DIR/lib"
GRAMMAR_DIR="$DSL_DIR"
FATJAR_DIR="$BUILD_DIR/fatjar"

# Create build directory
mkdir -p "$BUILD_DIR/classes"
mkdir -p "$BUILD_DIR/generated"
mkdir -p "$FATJAR_DIR"

# Download ANTLR if not present
ANTLR_JAR="$LIB_DIR/antlr-4.13.1-complete.jar"
if [ ! -f "$ANTLR_JAR" ]; then
    echo -e "${YELLOW}Downloading ANTLR 4.13.1...${NC}"
    mkdir -p "$LIB_DIR"
    curl -o "$ANTLR_JAR" https://www.antlr.org/download/antlr-4.13.1-complete.jar
fi

# Step 1: Generate parser from grammar
echo -e "${GREEN}Step 1: Generating parser from grammar...${NC}"
java -jar "$ANTLR_JAR" \
    -o "$BUILD_DIR/generated" \
    -package parser \
    -visitor \
    -no-listener \
    "$GRAMMAR_DIR/pompp_dsl_v2.g4"

if [ $? -eq 0 ]; then
    echo -e "${GREEN}✓ Parser generated successfully${NC}"
    # Move generated files to parser package directory
    mkdir -p "$BUILD_DIR/generated/parser"
    mv "$BUILD_DIR/generated"/*.java "$BUILD_DIR/generated/parser/" 2>/dev/null || true
    mv "$BUILD_DIR/generated"/*.tokens "$BUILD_DIR/generated/parser/" 2>/dev/null || true
    mv "$BUILD_DIR/generated"/*.interp "$BUILD_DIR/generated/parser/" 2>/dev/null || true
else
    echo -e "${RED}✗ Failed to generate parser${NC}"
    exit 1
fi

# Step 2: Compile generated parser
echo -e "${GREEN}Step 2: Compiling generated parser...${NC}"
javac -cp "$ANTLR_JAR" \
    -d "$BUILD_DIR/classes" \
    "$BUILD_DIR/generated/parser"/*.java

if [ $? -eq 0 ]; then
    echo -e "${GREEN}✓ Parser compiled successfully${NC}"
else
    echo -e "${RED}✗ Failed to compile parser${NC}"
    exit 1
fi

# Step 3: Compile interpreter and visitor
echo -e "${GREEN}Step 3: Compiling interpreter...${NC}"
javac -cp "$ANTLR_JAR:$BUILD_DIR/classes" \
    -d "$BUILD_DIR/classes" \
    "$SRC_DIR/interpreter"/*.java \
    "$SRC_DIR/visitor"/*.java \
    "$SRC_DIR/bridge"/*.java \
    "$SRC_DIR"/*.java

if [ $? -eq 0 ]; then
    echo -e "${GREEN}✓ Interpreter compiled successfully${NC}"
else
    echo -e "${RED}✗ Failed to compile interpreter${NC}"
    exit 1
fi

# Step 4: Extract ANTLR JAR contents
echo -e "${GREEN}Step 4: Extracting ANTLR dependencies...${NC}"
cd "$FATJAR_DIR"
jar xf "$ANTLR_JAR"
# Remove signature files to avoid security exceptions
rm -rf META-INF/*.SF META-INF/*.DSA META-INF/*.RSA 2>/dev/null || true
cd "$DSL_DIR"

# Step 5: Copy compiled classes
echo -e "${GREEN}Step 5: Merging compiled classes...${NC}"
cp -r "$BUILD_DIR/classes"/* "$FATJAR_DIR/"

# Step 6: Create manifest for fat JAR
echo -e "${GREEN}Step 6: Creating manifest...${NC}"
cat > "$FATJAR_DIR/META-INF/MANIFEST.MF" << EOF
Manifest-Version: 1.0
Main-Class: DSLRunner
Created-By: PomPP DSL Build System
Implementation-Title: PomPP DSL
Implementation-Version: 2.0
EOF

# Step 7: Create fat JAR
echo -e "${GREEN}Step 7: Creating fat JAR...${NC}"
cd "$FATJAR_DIR"
jar cfm "$BUILD_DIR/pompp-dsl-fat.jar" META-INF/MANIFEST.MF .
cd "$DSL_DIR"

if [ -f "$BUILD_DIR/pompp-dsl-fat.jar" ]; then
    SIZE=$(du -h "$BUILD_DIR/pompp-dsl-fat.jar" | cut -f1)
    echo -e "${GREEN}✓ Fat JAR created successfully (${SIZE})${NC}"
else
    echo -e "${RED}✗ Failed to create fat JAR${NC}"
    exit 1
fi

# Step 8: Create executable wrapper script
echo -e "${GREEN}Step 8: Creating wrapper script...${NC}"
cat > "$BUILD_DIR/pompp-dsl" << 'EOF'
#!/bin/bash
# PomPP DSL v2.0 - Executable wrapper
# This script can be installed to /usr/local/bin for system-wide access

# Get the directory where this script is located
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

# Determine JAR and scripts paths based on installation location
if [ "$SCRIPT_DIR" = "/usr/local/bin" ]; then
    # System-wide installation
    JAR_PATH="/usr/local/lib/pompp-dsl-fat.jar"
    SCRIPTS_PATH="/usr/local/share/pompp-dsl/scripts"
else
    # Running from build directory (development)
    JAR_PATH="$SCRIPT_DIR/pompp-dsl-fat.jar"
    # Go up three levels: build/ -> dsl/ -> src/ -> pompp_tools/, then to scripts
    SCRIPTS_PATH="$(cd "$SCRIPT_DIR/../../.." && pwd)/scripts"
fi

# Check if JAR exists
if [ ! -f "$JAR_PATH" ]; then
    echo "Error: Cannot find pompp-dsl-fat.jar at $JAR_PATH"
    exit 1
fi

# Execute the DSL with scripts path
exec java -jar "$JAR_PATH" --scripts-path "$SCRIPTS_PATH" "$@"
EOF

chmod +x "$BUILD_DIR/pompp-dsl"

# Clean up temporary directory
echo -e "${GREEN}Step 9: Cleaning up...${NC}"
rm -rf "$FATJAR_DIR"

echo -e "${GREEN}========================================${NC}"
echo -e "${GREEN}Build complete!${NC}"
echo -e "${GREEN}========================================${NC}"
echo ""
echo -e "Fat JAR: ${YELLOW}$BUILD_DIR/pompp-dsl-fat.jar${NC}"
echo -e "Wrapper: ${YELLOW}$BUILD_DIR/pompp-dsl${NC}"
echo ""
echo -e "Usage (local):"
echo -e "  ${YELLOW}$BUILD_DIR/pompp-dsl <script.pompp>${NC}"
echo ""
echo -e "To install system-wide:"
echo -e "  ${YELLOW}sudo ./install.sh${NC}"
echo ""
