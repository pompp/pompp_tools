#!/bin/bash
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
java -cp "$DIR/build/pompp-dsl.jar:$DIR/lib/antlr-4.13.1-complete.jar" \
    DSLRunner "$@"
