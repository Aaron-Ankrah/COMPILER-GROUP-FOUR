# Phase 5 – Final Submission

> **Requirement (Section 5).** In addition to a working optimizer, the Phase 5 submission/presentation must
> include a simple sample program written in the class mini language, together with evidence (a terminal
> transcript, screenshot, and short recording) that the group's own finished compiler successfully compiles
> and runs that program.

This document covers that requirement for **Group 4 (COMPILER_GROUP_FOUR)**.

## 1. Sample program

| | |
|---|---|
| **Main submission program** | [`examples/countdown.mini`](../examples/countdown.mini) |
| **Expected output** | [`examples/expected/countdown.out`](../examples/expected/countdown.out) |
| **Smallest possible program** | [`examples/hello.mini`](../examples/hello.mini) (a one-line "Hello, MiniLang!") |

`countdown.mini` is deliberately simple but touches the core of the language: functions with parameters and
return values, `int` and `bool` types, `for` / `while` loops, `if` / `else`, arithmetic (`*`, `%`, `+`, `-`),
comparisons, and multi-argument `print`.

```
// Final-demo style program: compiled and run by our own compiler.
func power(int base, int exp) : int {
    int result = 1;
    for (int i = 0; i < exp; i = i + 1) {
        result = result * base;
    }
    return result;
}

func isEven(int n) : bool {
    return n % 2 == 0;
}

func sumTo(int n) : int {
    int total = 0;
    int i = 1;
    while (i <= n) {
        total = total + i;
        i = i + 1;
    }
    return total;
}

func main() : void {
    print("=== MiniLang demo ===");
    print("2^10      = ", power(2, 10));
    print("sum 1..100 = ", sumTo(100));
    for (int n = 5; n > 0; n = n - 1) {
        if (isEven(n)) {
            print(n, " is even");
        } else {
            print(n, " is odd");
        }
    }
    print("Liftoff!");
}
```

Output produced by our compiler (identical with and without the optimizer):

```
=== MiniLang demo ===
2^10      = 1024
sum 1..100 = 5050
5 is odd
4 is even
3 is odd
2 is even
1 is odd
Liftoff!
```

## 2. Reproduce it yourself

Requirements: JDK 17 or newer (no Maven or internet needed).

```bash
./scripts/build.sh                                # compile OUR compiler from source
./scripts/minic.sh examples/countdown.mini        # compile + run the sample program
./scripts/minic.sh -O examples/countdown.mini     # same, with the Phase 5 optimizer enabled
./scripts/demo.sh                                 # show every phase on the program (tokens, AST, IR, bytecode, run)
./scripts/test.sh                                 # full test-suite (166 checks)
./scripts/evidence.sh                             # regenerate the transcript files in docs/evidence/
```

How the compiler handles the program: the scanner turns the source into tokens, the parser builds an AST, the
semantic analyzer type-checks it and the IR generator emits three-address code, the optimizer (`-O`) simplifies
that IR, the code generator emits stack-machine bytecode, and the virtual machine executes the bytecode and
prints the output. Nothing external (no `gcc`, no JVM-language compiler) is involved in compiling MiniLang.

## 3. Evidence

| Evidence | File | Status |
|---|---|---|
| Terminal transcript (build → source → run → run with `-O` → output check → tests) | [`evidence/terminal_transcript.txt`](evidence/terminal_transcript.txt) | ✅ included |
| Full pipeline transcript (tokens, AST, IR before/after the optimizer, bytecode, run) | [`evidence/full_pipeline_demo.txt`](evidence/full_pipeline_demo.txt) | ✅ included |
| Screenshot of the compiler compiling and running the program | `evidence/screenshot.png` | ⬜ **add** (see 3.1) |
| Short screen recording | `evidence/recording.mp4` (or a link in this table) | ⬜ **add** (see 3.2) |

The transcript shows the exact commands that were typed and the compiler's real output, including
`166 passed, 0 failed` from the test-suite and a `diff` proving the output matches
`examples/expected/countdown.out`.

### 3.1 Taking the screenshot

1. Open a terminal in the repository root and make the window large enough to show the whole output.
2. Run `./scripts/build.sh`, then `./scripts/minic.sh -O examples/countdown.mini`.
3. Capture the window so that both the **command** and the **program output** are visible
   (Windows: `Win + Shift + S` · macOS: `Cmd + Shift + 5` · Linux: your screenshot tool).
4. Save it as `docs/evidence/screenshot.png`.

### 3.2 Recording the short demo (about 1–2 minutes)

Record the terminal (Windows: Xbox Game Bar `Win + G` or OBS · macOS: `Cmd + Shift + 5` · Linux: OBS/SimpleScreenRecorder).
Suggested script:

1. `cat examples/countdown.mini` – show the MiniLang source.
2. `./scripts/build.sh` – show our own compiler being built.
3. `./scripts/minic.sh examples/countdown.mini` – compile and run; output appears.
4. `./scripts/minic.sh -O --stats examples/countdown.mini` – same output with the optimizer, plus its statistics.
5. *(Optional, shows the optimizer clearly)* `./scripts/minic.sh -O --stats examples/optimize_me.mini`
   – the optimizer cuts the IR from 38 to 17 instructions and the program still prints `answer: 11` and `sum: 20`.

Save as `docs/evidence/recording.mp4`. If the file is over GitHub's 100 MB limit (or you prefer hosting it
elsewhere), upload it to Google Drive / YouTube (unlisted) and put the link in the table above.

## 4. Optimizer results at a glance

Measured with `./scripts/minic.sh -O --stats <file>`:

| Program | IR instructions (before → after) | Main effect |
|---|---|---|
| `examples/countdown.mini` | 58 → 50 | unreachable code removed, temporary copies coalesced |
| `examples/optimize_me.mini` | 38 → 17 | constant folding and propagation, dead-code removal, branch folding, algebraic simplification |

Every example in `examples/` is checked in both modes (plain and `-O`) by `./scripts/test.sh`, so the optimizer
is verified not to change program output.

## 5. Final checklist

- [x] Sample program written in MiniLang (`examples/countdown.mini`)
- [x] Compiler builds from source and compiles + runs the program
- [x] Terminal transcript saved in `docs/evidence/`
- [ ] Screenshot added to `docs/evidence/screenshot.png`
- [ ] Recording added to `docs/evidence/` (or linked above)
- [ ] Re-run `./scripts/evidence.sh` on a group member's machine so the transcript shows their environment
- [ ] Changes committed and pushed to `main` on GitHub
