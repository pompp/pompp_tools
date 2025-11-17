#!/bin/bash
#
# Uninstall script for PomPP DSL v2.0
# Removes the DSL from the system
#
# Usage: sudo ./uninstall.sh

set -e

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Check if running as root
if [ "$EUID" -ne 0 ]; then
    echo -e "${RED}Error: This script must be run as root${NC}"
    echo "Please run: sudo ./uninstall.sh"
    exit 1
fi

echo -e "${YELLOW}Uninstalling PomPP DSL v2.0...${NC}"
echo ""

# Remove files
FILES_TO_REMOVE=(
    "/usr/local/lib/pompp-dsl-fat.jar"
    "/usr/local/bin/pompp-dsl"
    "/usr/local/bin/pompp"
)

REMOVED=0
for file in "${FILES_TO_REMOVE[@]}"; do
    if [ -f "$file" ] || [ -L "$file" ]; then
        echo -e "Removing: ${YELLOW}$file${NC}"
        rm -f "$file"
        REMOVED=$((REMOVED + 1))
    fi
done

# Remove scripts directory
if [ -d "/usr/local/share/pompp-dsl" ]; then
    echo -e "Removing: ${YELLOW}/usr/local/share/pompp-dsl/${NC}"
    rm -rf "/usr/local/share/pompp-dsl"
    REMOVED=$((REMOVED + 1))
fi

if [ $REMOVED -eq 0 ]; then
    echo -e "${YELLOW}PomPP DSL was not installed (no files found)${NC}"
else
    echo ""
    echo -e "${GREEN}========================================${NC}"
    echo -e "${GREEN}Uninstall complete!${NC}"
    echo -e "${GREEN}========================================${NC}"
    echo ""
    echo -e "Removed $REMOVED file(s)"
    echo ""
fi
