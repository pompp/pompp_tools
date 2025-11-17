# /*
#  * The PomPP software including libraries and tools is developed by the
#  * PomPP (Power Managemant Framework for Post-Petascale Supoercomputers)
#  * research project supported by the JST, CREST research program.
#  * The copyrights for code used under license from other parties are
#  * included in the corresponding files.
#  *
#  * Copyright (c) 2017-2024, The PomPP research team.
#  */

# DEPRECATED: This Makefile is for the legacy DSL v1.0 build system.
#
# For DSL v2.0, please use the modern build system instead:
#   ./build.sh         - Build the project
#   ./build-fatjar.sh  - Build fat JAR with all dependencies
#
# The legacy Makefile will not work with DSL v2.0 due to:
#   - Missing ANTLR JAR in classpath
#   - Incompatible grammar file (pompp_dsl.g4 vs pompp_dsl_v2.g4)
#   - Different directory structure
#
# If you need to use Make, consider creating a new Makefile that wraps build.sh

.PHONY: all clean help

help:
	@echo "===================================================================="
	@echo "DEPRECATED: This Makefile is for legacy DSL v1.0"
	@echo "===================================================================="
	@echo ""
	@echo "For DSL v2.0, please use:"
	@echo "  ./build.sh         - Build the project"
	@echo "  ./build-fatjar.sh  - Build fat JAR with all dependencies"
	@echo ""
	@echo "Documentation: See README.md for build instructions"
	@echo "===================================================================="
	@exit 1

all: help

clean:
	@echo "For DSL v2.0, please use: ./build.sh clean"
	@exit 1
