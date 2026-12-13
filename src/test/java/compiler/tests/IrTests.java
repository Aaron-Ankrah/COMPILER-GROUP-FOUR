package compiler.tests;

import compiler.Driver;
import compiler.ir.Instr;
import compiler.ir.IrFunction;
import compiler.ir.IrProgram;
import compiler.ir.Op;

import static compiler.tests.Driver0.inMain;
import static compiler.tests.T.*;

/** Phase 3b tests (IR generation). */
public final class IrTests {
    private static String main(String body) {
        IrProgram ir = Driver.toIr(inMain(body), false);
        return ir.find("main").toString();
    }

    private static long count(IrFunction f, Op op) {
        return f.code.stream().filter(i -> i.op == op).count();
    }

    public static void run() {
        suite("Phase 3b: IR generation");

        test("arithmetic becomes three-address code", () -> {
            String ir = main("int a = 2; int b = 3; int c = a + b * 4;");
            isTrue(ir.contains("t1 = b * 4") && ir.contains("t2 = a + t1") && ir.contains("c = t2"), ir);
        });

        test("if/else produces labels and jumps", () -> {
            IrFunction f = Driver.toIr(inMain("int x = 1; if (x > 0) { print(1); } else { print(2); }"), false).find("main");
            eq(1L, count(f, Op.JUMP_IF_FALSE));
            eq(1L, count(f, Op.JUMP));
            eq(2L, count(f, Op.LABEL));
        });

        test("while loop has a back edge", () -> {
            IrFunction f = Driver.toIr(inMain("int i = 0; while (i < 3) { i = i + 1; }"), false).find("main");
            eq(1L, count(f, Op.JUMP));
            eq(1L, count(f, Op.JUMP_IF_FALSE));
        });

        test("&& short-circuits with a conditional jump", () -> {
            IrFunction f = Driver.toIr(inMain("bool a = true; bool b = a && false;"), false).find("main");
            eq(1L, count(f, Op.JUMP_IF_FALSE));
        });

        test("|| short-circuits with a conditional jump", () -> {
            IrFunction f = Driver.toIr(inMain("bool a = true; bool b = a || false;"), false).find("main");
            eq(1L, count(f, Op.JUMP_IF_TRUE));
        });

        test("call emits params then call", () -> {
            IrProgram ir = Driver.toIr("func f(int a, int b) : int { return a; } func main() : void { int x = f(1, 2); }", false);
            String m = ir.find("main").toString();
            isTrue(m.contains("param 1\n    param 2\n    t1 = call f, 2"), m);
        });

        test("nested calls do not interleave their params", () -> {
            IrProgram ir = Driver.toIr("func f(int a) : int { return a; } func main() : void { print(f(f(1))); }", false);
            String m = ir.find("main").toString();
            isTrue(m.contains("param 1\n    t1 = call f, 1\n    param t1\n    t2 = call f, 1"), m);
        });

        test("every function ends with a return", () -> {
            for (IrFunction f : Driver.toIr("func f() : int { return 1; } func main() : void { }", false).functions) {
                eq(Op.RETURN, f.code.get(f.code.size() - 1).op);
            }
        });

        test("uninitialised variable defaults to 0", () -> {
            String ir = main("int x;");
            isTrue(ir.contains("x = 0"), ir);
        });

        test("print picks int/bool/str instructions", () -> {
            IrFunction f = Driver.toIr(inMain("print(1, true, \"s\");"), false).find("main");
            eq(1L, count(f, Op.PRINT_INT));
            eq(1L, count(f, Op.PRINT_BOOL));
            eq(1L, count(f, Op.PRINT_STR));
            eq(1L, count(f, Op.PRINTLN));
        });

        test("labels are unique across the program", () -> {
            IrProgram ir = Driver.toIr("func f() : void { while (false) { } } func main() : void { while (false) { } }", false);
            java.util.Set<String> seen = new java.util.HashSet<>();
            for (IrFunction f : ir.functions) for (Instr i : f.code) if (i.op == Op.LABEL) isTrue(seen.add(i.label), "duplicate label " + i.label);
        });
    }

    public static void main(String[] args) {
        run();
        System.exit(finish());
    }
}
