#!/bin/bash
#
# Build script for PomPP DSL v2.0
#
# Compiles ANTLR grammar and Java sources
#
# Copyright (c) 2024, The PomPP research team.

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

echo -e "${GREEN}Building PomPP DSL v2.0...${NC}"

# Directories
DSL_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SRC_DIR="$DSL_DIR/src"
BUILD_DIR="$DSL_DIR/build"
LIB_DIR="$DSL_DIR/lib"
GRAMMAR_DIR="$DSL_DIR"

# Create build directory
mkdir -p "$BUILD_DIR/classes"
mkdir -p "$BUILD_DIR/generated"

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

# Step 4: Create executable JAR
echo -e "${GREEN}Step 4: Creating executable JAR...${NC}"
cd "$BUILD_DIR/classes"
jar cfm "../pompp-dsl.jar" ../../MANIFEST.MF .
cd "$DSL_DIR"

if [ -f "$BUILD_DIR/pompp-dsl.jar" ]; then
    echo -e "${GREEN}✓ JAR created successfully${NC}"
else
    echo -e "${RED}✗ Failed to create JAR${NC}"
    exit 1
fi

# Create run script
cat > "$DSL_DIR/run-dsl.sh" << 'EOF'
#!/bin/bash
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
java -cp "$DIR/build/pompp-dsl.jar:$DIR/lib/antlr-4.13.1-complete.jar" \
    DSLRunner "$@"
EOF
chmod +x "$DSL_DIR/run-dsl.sh"

echo -e "${GREEN}========================================${NC}"
echo -e "${GREEN}Build complete!${NC}"
echo -e "${GREEN}========================================${NC}"
echo ""
echo -e "Usage: ${YELLOW}./run-dsl.sh <script.pompp>${NC}"
echo ""
