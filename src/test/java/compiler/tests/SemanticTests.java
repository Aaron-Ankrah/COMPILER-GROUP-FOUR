package compiler.tests;

import compiler.Driver;
import compiler.parser.Ast;

import static compiler.tests.Driver0.inMain;
import static compiler.tests.T.*;

/** Phase 3a tests (semantic analysis). */
public final class SemanticTests {
    private static void check(String src) {
        Driver.analyze(src, Driver.parse(src));
    }

    public static void run() {
        suite("Phase 3a: Semantic analysis");

        test("valid program passes", () -> check(
                "func sq(int n) : int { return n * n; } func main() : void { print(sq(4)); }"));

        test("missing main", () -> failsWith("must define 'func main()", () -> check("func f() : void { }")));
        test("main with parameters", () -> failsWith("'main' must take no parameters", () -> check("func main(int a) : void { }")));
        test("main returning int", () -> failsWith("'main' must take no parameters and return void", () -> check("func main() : int { return 1; }")));
        test("duplicate function", () -> failsWith("already defined", () -> check("func f() : void {} func f() : void {} func main() : void {}")));

        test("undeclared variable use", () -> failsWith("undeclared variable 'q'", () -> check(inMain("int x = q;"))));
        test("undeclared variable assignment", () -> failsWith("undeclared variable 'q'", () -> check(inMain("q = 1;"))));
        test("redeclaration in same scope", () -> failsWith("already declared", () -> check(inMain("int a = 1; int a = 2;"))));
        test("redeclaring a parameter", () -> failsWith("already declared", () -> check("func f(int a) : void { int a = 1; } func main() : void {}")));
        test("self-reference in initializer", () -> failsWith("undeclared variable 'x'", () -> check(inMain("int x = x;"))));
        test("variable not visible after its block", () -> failsWith("undeclared variable 'y'", () -> check(inMain("{ int y = 1; } print(y);"))));
        test("shadowing in an inner scope is allowed", () -> check(inMain("int a = 1; { int a = 2; print(a); } print(a);")));

        test("int initialized with bool", () -> failsWith("cannot initialize 'x' (int)", () -> check(inMain("int x = true;"))));
        test("bool assigned an int", () -> failsWith("cannot assign to 'b' (bool)", () -> check(inMain("bool b = true; b = 3;"))));
        test("arithmetic on bool", () -> failsWith("requires int", () -> check(inMain("int x = 1 + true;"))));
        test("logical op on int", () -> failsWith("requires bool", () -> check(inMain("bool b = 1 && 2;"))));
        test("not on int", () -> failsWith("operator '!' requires bool", () -> check(inMain("bool b = !5;"))));
        test("negating a bool", () -> failsWith("operator '-' requires int", () -> check(inMain("int x = -true;"))));
        test("comparing int with bool", () -> failsWith("cannot compare int with bool", () -> check(inMain("bool b = 1 == true;"))));
        test("bool == bool is fine", () -> check(inMain("bool b = true == false;")));
        test("non-bool if condition", () -> failsWith("condition of 'if' must be bool", () -> check(inMain("if (1) { }"))));
        test("non-bool while condition", () -> failsWith("condition of 'while' must be bool", () -> check(inMain("while (1) { }"))));
        test("division by literal zero", () -> failsWith("division by zero", () -> check(inMain("int x = 5 / 0;"))));

        test("wrong argument count", () -> failsWith("expects 2 argument(s) but got 1",
                () -> check("func f(int a, int b) : int { return a; } func main() : void { f(1); }")));
        test("wrong argument type", () -> failsWith("argument 1 of 'f' should be int but is bool",
                () -> check("func f(int a) : int { return a; } func main() : void { f(true); }")));
        test("undefined function", () -> failsWith("undefined function 'nope'", () -> check(inMain("nope();"))));
        test("forward references between functions are allowed", () -> check(
                "func main() : void { print(later()); } func later() : int { return 7; }"));
        test("recursion is allowed", () -> check(
                "func f(int n) : int { if (n == 0) { return 0; } return f(n - 1); } func main() : void { print(f(3)); }"));
        test("using a void call as a value", () -> failsWith("with a value of type void",
                () -> check("func v() : void {} func main() : void { int x = v(); }")));

        test("return value from void function", () -> failsWith("cannot return a value from a void function", () -> check(inMain("return 1;"))));
        test("bare return in int function", () -> failsWith("return without a value", () -> check("func f() : int { return; } func main() : void {}")));
        test("return type mismatch", () -> failsWith("return type mismatch", () -> check("func f() : int { return true; } func main() : void {}")));
        test("missing return on some path", () -> failsWith("may reach its end without returning",
                () -> check("func f(int n) : int { if (n > 0) { return 1; } } func main() : void {}")));
        test("if/else both returning is complete", () -> check(
                "func f(int n) : int { if (n > 0) { return 1; } else { return 2; } } func main() : void {}"));

        test("string literal outside print", () -> failsWith("only allowed as arguments of print", () -> check(inMain("int x = \"hi\";"))));
        test("printing a void call", () -> failsWith("cannot print a void expression",
                () -> check("func v() : void {} func main() : void { print(v()); }")));

        test("errors do not cascade from one bad variable", () -> {
            try {
                check(inMain("int x = nope + 1; int y = x * 2;"));
            } catch (compiler.util.CompilationFailed e) {
                eq(1, e.diagnostics().size());
                return;
            }
            throw new AssertionError("expected failure");
        });

        test("shadowed variables get distinct IR names", () -> {
            String src = inMain("int a = 1; { int a = 2; print(a); } print(a);");
            Ast.Program p = Driver.parse(src);
            compiler.semantic.SemanticInfo info = Driver.analyze(src, p);
            java.util.Set<String> names = new java.util.HashSet<>(info.symbolNames.values());
            eq(true, names.contains("a") && names.contains("a_1"));
        });
    }

    public static void main(String[] args) {
        run();
        System.exit(finish());
    }
}
