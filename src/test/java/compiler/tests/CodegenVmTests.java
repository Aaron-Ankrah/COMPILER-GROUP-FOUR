package compiler.tests;

import compiler.Driver;
import compiler.codegen.BcProgram;
import compiler.codegen.VirtualMachine;
import compiler.codegen.VmException;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import static compiler.tests.Driver0.inMain;
import static compiler.tests.Driver0.out;
import static compiler.tests.T.*;

/** Phase 4 tests: bytecode generation and the virtual machine. */
public final class CodegenVmTests {
    private static void runtimeError(String fragment, String src) {
        try {
            out(src);
        } catch (VmException e) {
            isTrue(e.getMessage().contains(fragment), "wrong message: " + e.getMessage());
            return;
        }
        throw new AssertionError("expected a runtime error containing \"" + fragment + "\"");
    }

    public static void run() {
        suite("Phase 4: Code generation + VM");

        test("hello world", () -> eq("Hello\n", out(inMain("print(\"Hello\");"))));
        test("integer arithmetic", () -> eq("14\n", out(inMain("print(2 + 3 * 4);"))));
        test("parentheses", () -> eq("20\n", out(inMain("print((2 + 3) * 4);"))));
        test("division truncates toward zero", () -> eq("-3 -1\n", out(inMain("print(-7 / 2, \" \", -7 % 3);"))));
        test("unary minus", () -> eq("-5\n", out(inMain("int a = 5; print(-a);"))));
        test("comparison operators", () -> eq("true false true false true true\n",
                out(inMain("print(1 < 2, \" \", 2 < 1, \" \", 2 <= 2, \" \", 1 > 2, \" \", 2 >= 2, \" \", 1 != 2);"))));
        test("bool printing", () -> eq("true\nfalse\n", out(inMain("print(true); print(false);"))));
        test("print with no args prints a newline", () -> eq("\n", out(inMain("print();"))));
        test("string escapes", () -> eq("a\tb\n\n", out(inMain("print(\"a\\tb\\n\");"))));

        test("if / else", () -> eq("yes\n", out(inMain("int x = 5; if (x > 3) { print(\"yes\"); } else { print(\"no\"); }"))));
        test("while loop", () -> eq("6\n", out(inMain("int i = 0; int s = 0; while (i < 4) { s = s + i; i = i + 1; } print(s);"))));
        test("for loop", () -> eq("0\n1\n2\n", out(inMain("for (int i = 0; i < 3; i = i + 1) { print(i); }"))));
        test("nested loops", () -> eq("9\n", out(inMain(
                "int c = 0; for (int i = 0; i < 3; i = i + 1) { for (int j = 0; j < 3; j = j + 1) { c = c + 1; } } print(c);"))));

        test("&& short-circuits (right side not evaluated)", () -> eq("false\n", out(
                "func boom() : bool { print(\"BOOM\"); return true; } func main() : void { print(false && boom()); }")));
        test("|| short-circuits", () -> eq("true\n", out(
                "func boom() : bool { print(\"BOOM\"); return true; } func main() : void { print(true || boom()); }")));
        test("&& evaluates right side when needed", () -> eq("BOOM\ntrue\n", out(
                "func boom() : bool { print(\"BOOM\"); return true; } func main() : void { print(true && boom()); }")));

        test("function call with arguments", () -> eq("7\n", out(
                "func add(int a, int b) : int { return a + b; } func main() : void { print(add(3, 4)); }")));
        test("argument order is preserved", () -> eq("5\n", out(
                "func sub(int a, int b) : int { return a - b; } func main() : void { print(sub(8, 3)); }")));
        test("recursion", () -> eq("120\n", out(
                "func f(int n) : int { if (n <= 1) { return 1; } return n * f(n - 1); } func main() : void { print(f(5)); }")));
        test("mutual recursion", () -> eq("true false\n", out(
                "func even(int n) : bool { if (n == 0) { return true; } return odd(n - 1); } "
                        + "func odd(int n) : bool { if (n == 0) { return false; } return even(n - 1); } "
                        + "func main() : void { print(even(10), \" \", even(7)); }")));
        test("calling a function and ignoring its result", () -> eq("side\n", out(
                "func f() : int { print(\"side\"); return 1; } func main() : void { f(); }")));
        test("void function with early return", () -> eq("a\n", out(
                "func f(int n) : void { print(\"a\"); if (n > 0) { return; } print(\"b\"); } func main() : void { f(1); }")));
        test("locals are per-call (no leakage between recursive frames)", () -> eq("3\n2\n1\n1\n2\n3\n", out(
                "func f(int n) : void { int local = n; if (n > 0) { print(local); f(n - 1); print(local); } } "
                        + "func main() : void { f(3); }")));
        test("int overflow wraps like Java", () -> eq("-2147483648\n", out(inMain("print(2147483647 + 1);"))));
        test("deep (but legal) recursion", () -> eq("5000\n", out(
                "func d(int n) : int { if (n == 0) { return 0; } return 1 + d(n - 1); } func main() : void { print(d(5000)); }")));

        test("division by zero is a runtime error", () -> runtimeError("division by zero",
                "func z() : int { return 0; } func main() : void { print(1 / z()); }"));
        test("modulo by zero is a runtime error", () -> runtimeError("modulo by zero",
                "func z() : int { return 0; } func main() : void { print(1 % z()); }"));
        test("infinite recursion is caught", () -> runtimeError("stack overflow",
                "func f(int n) : int { return f(n + 1); } func main() : void { print(f(0)); }"));
        test("infinite loop hits the step limit", () -> {
            BcProgram bc = Driver.compile(inMain("while (true) { }"), false);
            VirtualMachine vm = new VirtualMachine(bc, new PrintStream(new ByteArrayOutputStream()));
            vm.setMaxSteps(10_000);
            try {
                vm.run();
            } catch (VmException e) {
                isTrue(e.getMessage().contains("step limit"), e.getMessage());
                return;
            }
            throw new AssertionError("expected step limit error");
        });

        test("assembly listing mentions every function", () -> {
            String asm = Driver.compile("func f() : int { return 1; } func main() : void { print(f()); }", false).toString();
            isTrue(asm.contains(".func 0 f") && asm.contains(".func 1 main") && asm.contains("CALL 0, 0"), asm);
        });
    }

    public static void main(String[] args) {
        run();
        System.exit(finish());
    }
}
