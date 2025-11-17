#!/bin/bash
#
# Install script for PomPP DSL v2.0
# Installs the DSL system-wide for all users
#
# Usage: sudo ./install.sh

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Check if running as root
if [ "$EUID" -ne 0 ]; then
    echo -e "${RED}Error: This script must be run as root${NC}"
    echo "Please run: sudo ./install.sh"
    exit 1
fi

DSL_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
BUILD_DIR="$DSL_DIR/build"

echo -e "${GREEN}Installing PomPP DSL v2.0...${NC}"
echo ""

# Check if fat JAR exists
if [ ! -f "$BUILD_DIR/pompp-dsl-fat.jar" ]; then
    echo -e "${RED}Error: Fat JAR not found!${NC}"
    echo "Please run ./build-fatjar.sh first"
    exit 1
fi

# Check if wrapper exists
if [ ! -f "$BUILD_DIR/pompp-dsl" ]; then
    echo -e "${RED}Error: Wrapper script not found!${NC}"
    echo "Please run ./build-fatjar.sh first"
    exit 1
fi

# Install JAR to /usr/local/lib
echo -e "${GREEN}Installing JAR to /usr/local/lib...${NC}"
mkdir -p /usr/local/lib
cp "$BUILD_DIR/pompp-dsl-fat.jar" /usr/local/lib/
chmod 644 /usr/local/lib/pompp-dsl-fat.jar

# Install Python scripts to /usr/local/share
echo -e "${GREEN}Installing Python scripts to /usr/local/share...${NC}"
SCRIPTS_SRC="$DSL_DIR/../../scripts"
if [ ! -d "$SCRIPTS_SRC" ]; then
    echo -e "${RED}Error: Scripts directory not found at $SCRIPTS_SRC${NC}"
    exit 1
fi
mkdir -p /usr/local/share/pompp-dsl
cp -r "$SCRIPTS_SRC" /usr/local/share/pompp-dsl/
chmod -R 755 /usr/local/share/pompp-dsl/scripts

# Install wrapper to /usr/local/bin
echo -e "${GREEN}Installing executable to /usr/local/bin...${NC}"
cp "$BUILD_DIR/pompp-dsl" /usr/local/bin/
chmod 755 /usr/local/bin/pompp-dsl

# Create symbolic link for shorter command
echo -e "${GREEN}Creating symbolic link 'pompp'...${NC}"
ln -sf /usr/local/bin/pompp-dsl /usr/local/bin/pompp

# Verify installation
if [ -f "/usr/local/bin/pompp-dsl" ] && [ -f "/usr/local/lib/pompp-dsl-fat.jar" ]; then
    echo ""
    echo -e "${GREEN}========================================${NC}"
    echo -e "${GREEN}Installation successful!${NC}"
    echo -e "${GREEN}========================================${NC}"
    echo ""
    echo -e "Installed files:"
    echo -e "  ${YELLOW}/usr/local/lib/pompp-dsl-fat.jar${NC}"
    echo -e "  ${YELLOW}/usr/local/bin/pompp-dsl${NC}"
    echo -e "  ${YELLOW}/usr/local/bin/pompp${NC} (symlink)"
    echo ""
    echo -e "Usage:"
    echo -e "  ${YELLOW}pompp-dsl <script.pompp>${NC}"
    echo -e "  ${YELLOW}pompp <script.pompp>${NC}  (shorter version)"
    echo -e "  ${YELLOW}pompp-dsl -i${NC}  (interactive mode)"
    echo ""
    echo -e "Try it out:"
    echo -e "  ${YELLOW}pompp --help${NC}"
    echo ""
else
    echo -e "${RED}Installation failed!${NC}"
    exit 1
fi
