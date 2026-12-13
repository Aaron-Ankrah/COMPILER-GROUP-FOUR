package compiler.tests;

import compiler.Driver;
import compiler.ir.IrProgram;
import compiler.optimizer.Optimizer;

import static compiler.tests.Driver0.inMain;
import static compiler.tests.Driver0.out;
import static compiler.tests.Driver0.outOpt;
import static compiler.tests.T.*;

/** Phase 5 tests: the optimizer must preserve behaviour AND actually optimize. */
public final class OptimizerTests {
    private static String optMain(String body) {
        return Driver.toIr(inMain(body), true).find("main").toString();
    }

    private static void sameOutput(String src) {
        eq(out(src), outOpt(src));
    }

    public static void run() {
        suite("Phase 5: Optimizer");

        test("constant folding", () -> {
            String ir = optMain("print(2 + 3 * 4);");
            isTrue(ir.contains("print_int 14") && !ir.contains("*"), ir);
        });

        test("constant propagation through variables", () -> {
            String ir = optMain("int a = 4; int b = a * 2 + 3; print(b);");
            isTrue(ir.contains("print_int 11"), ir);
        });

        test("dead variable removed", () -> {
            String ir = optMain("int unused = 5 + 5; print(1);");
            isTrue(!ir.contains("unused"), ir);
        });

        test("x - x folds to 0", () -> {
            String ir = optMain("int x = 3; int y = x - x; print(y);");
            isTrue(ir.contains("print_int 0"), ir);
        });

        test("x + 0 and x * 1 simplify", () -> {
            String src = "func f(int x) : int { return (x + 0) * 1; } func main() : void { print(f(9)); }";
            IrProgram ir = Driver.toIr(src, true);
            String f = ir.find("f").toString();
            isTrue(f.contains("return x") && !f.contains("+") && !f.contains("*"), f);
        });

        test("strength reduction: x * 2 becomes x + x", () -> {
            String src = "func f(int x) : int { return x * 2; } func main() : void { print(f(4)); }";
            String f = Driver.toIr(src, true).find("f").toString();
            isTrue(f.contains("x + x") && !f.contains("*"), f);
        });

        test("always-true branch keeps only the then-part", () -> {
            String ir = optMain("if (2 > 1) { print(\"yes\"); } else { print(\"no\"); }");
            isTrue(ir.contains("yes") && !ir.contains("no") && !ir.contains("ifFalse"), ir);
        });

        test("always-false branch keeps only the else-part", () -> {
            String ir = optMain("if (1 > 2) { print(\"yes\"); } else { print(\"no\"); }");
            isTrue(!ir.contains("yes") && ir.contains("no"), ir);
        });

        test("while(false) body is removed", () -> {
            String ir = optMain("while (false) { print(\"never\"); } print(\"done\");");
            isTrue(!ir.contains("never") && ir.contains("done"), ir);
        });

        test("code after return is removed", () -> {
            String src = "func f() : int { return 1; print(\"dead\"); return 2; } func main() : void { print(f()); }";
            String f = Driver.toIr(src, true).find("f").toString();
            isTrue(!f.contains("dead"), f);
        });

        test("copy through a temp is coalesced", () -> {
            String ir = optMain("int s = 0; for (int i = 0; i < 3; i = i + 1) { s = s + i; } print(s);");
            isTrue(ir.contains("s = s + i") && ir.contains("i = i + 1"), ir);
        });

        test("loop variables are NOT treated as constants", () -> {
            String src = inMain("int s = 0; for (int i = 0; i < 4; i = i + 1) { s = s + i; } print(s);");
            eq("6\n", outOpt(src));
        });

        test("variable changed in a branch is not propagated after the join", () -> {
            String src = "func f(bool c) : int { int x = 1; if (c) { x = 2; } return x; } "
                    + "func main() : void { print(f(true), \" \", f(false)); }";
            eq("2 1\n", outOpt(src));
        });

        test("division by zero is NOT folded away", () -> {
            String src = "func main() : void { int z = 0; print(1 / z); }";
            try {
                outOpt(src);
            } catch (compiler.codegen.VmException e) {
                return; // runtime error preserved
            }
            throw new AssertionError("optimizer removed a division by zero");
        });

        test("dead division that could trap is kept", () -> {
            String ir = optMain("int z = 0; int unused = 5 / z; print(1);");
            isTrue(ir.contains("/"), ir);
        });

        test("call with unused result keeps the call", () -> {
            String src = "func f() : int { print(\"side effect\"); return 1; } func main() : void { int x = f(); }";
            eq("side effect\n", outOpt(src));
        });

        test("short-circuit semantics survive optimization", () -> {
            sameOutput("func b() : bool { print(\"B\"); return true; } func main() : void { bool x = false && b(); bool y = true || b(); print(x, \" \", y); }");
        });

        test("optimizer does not mutate its input", () -> {
            IrProgram before = Driver.toIr(inMain("int a = 1 + 2; print(a);"), false);
            String snapshot = before.toString();
            new Optimizer().optimize(before);
            eq(snapshot, before.toString());
        });

        test("optimizer reduces instruction count", () -> {
            IrProgram plain = Driver.toIr(inMain("int a = 4; int b = a * 2 + 3; int c = b - b; print(b + c);"), false);
            Optimizer o = new Optimizer();
            IrProgram opt = o.optimize(plain);
            isTrue(opt.instructionCount() < plain.instructionCount(), "no reduction");
            eq(plain.instructionCount(), o.stats().before);
            eq(opt.instructionCount(), o.stats().after);
        });

        test("optimizing twice changes nothing more (idempotent)", () -> {
            IrProgram once = new Optimizer().optimize(Driver.toIr(
                    "func main() : void { int s = 0; for (int i = 0; i < 5; i = i + 1) { s = s + i * 2; } print(s); }", false));
            IrProgram twice = new Optimizer().optimize(once);
            eq(once.toString(), twice.toString());
        });
    }

    public static void main(String[] args) {
        run();
        System.exit(finish());
    }
}
