#!/usr/bin/env bash
# Phase 5 evidence: builds the compiler, then compiles and runs a MiniLang program with OUR compiler,
# checks the output against the expected file, and saves a terminal transcript.
#
#   scripts/evidence.sh [file.mini]        (default: examples/countdown.mini)
#
# Output:
#   docs/evidence/terminal_transcript.txt     short transcript (build, source, run, verify, tests)
#   docs/evidence/full_pipeline_demo.txt      every compiler phase on the same program
#
# Re-run this on your own machine before submitting so the transcript shows your environment.
set -euo pipefail
cd "$(dirname "$0")/.."

FILE="${1:-examples/countdown.mini}"
NAME="$(basename "$FILE" .mini)"
EXPECTED="examples/expected/$NAME.out"
OUT_DIR="docs/evidence"
TRANSCRIPT="$OUT_DIR/terminal_transcript.txt"
FULL_DEMO="$OUT_DIR/full_pipeline_demo.txt"
mkdir -p "$OUT_DIR"

# Print a command the way a shell prompt would, then run it.
step() { printf '\n$ %s\n' "$*"; eval "$*"; }

{
  echo "MiniLang compiler (Group 4) - Phase 5 evidence transcript"
  echo "Date    : $(date '+%Y-%m-%d %H:%M:%S %Z')"
  echo "Machine : $(uname -srm)"
  echo "Java    : $(java -version 2>&1 | head -1)"
  echo "Commit  : $(git rev-parse --short HEAD 2>/dev/null || echo 'n/a')"

  step "./scripts/build.sh"
  step "cat $FILE"
  step "./scripts/minic.sh $FILE"
  step "./scripts/minic.sh -O --stats $FILE"

  printf '\n$ ./scripts/minic.sh -O %s | diff - %s\n' "$FILE" "$EXPECTED"
  if ./scripts/minic.sh -O "$FILE" | tr -d '\r' | diff - <(tr -d '\r' < "$EXPECTED"); then
    echo "(no differences - program output matches the expected output)"
  else
    echo "MISMATCH: output differs from $EXPECTED"; exit 1
  fi

  step "./scripts/test.sh | tail -8"
  echo
  echo "Exit status of every command above: 0 (success)"
} 2>&1 | tee "$TRANSCRIPT"

# Full pipeline view (tokens, AST, IR before/after optimizer, bytecode, run), ANSI colours removed.
./scripts/demo.sh "$FILE" 2>&1 | sed 's/\x1b\[[0-9;]*m//g' > "$FULL_DEMO"

echo
echo "Saved: $TRANSCRIPT"
echo "Saved: $FULL_DEMO"
