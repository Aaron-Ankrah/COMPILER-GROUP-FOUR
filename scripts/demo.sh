#!/usr/bin/env bash
# Phase 5 demo: shows every stage of the pipeline on one program and records a transcript.
#   scripts/demo.sh [file.mini]        (default: examples/countdown.mini)
set -euo pipefail
cd "$(dirname "$0")/.."
FILE="${1:-examples/countdown.mini}"
[ -d build/classes ] || ./scripts/build.sh >/dev/null
M="java -cp build/classes compiler.Main"
banner() { printf '\n\033[1m=== %s ===\033[0m\n' "$1"; }

banner "Source: $FILE";            cat "$FILE"
banner "Phase 1 - tokens (first 25)"; $M --tokens "$FILE" | head -25
banner "Phase 2 - AST";            $M --ast "$FILE"
banner "Phase 3 - IR (unoptimized)"; $M --ir "$FILE"
banner "Phase 5 - IR (optimized)"; $M --ir -O --stats "$FILE"
banner "Phase 4 - bytecode";       $M --asm -O "$FILE"
banner "Running the compiled program (unoptimized)"; $M --stats "$FILE"
banner "Running the compiled program (optimized)";   $M --stats -O "$FILE"
