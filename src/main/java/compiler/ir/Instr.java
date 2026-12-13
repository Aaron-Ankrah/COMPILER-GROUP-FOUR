package compiler.ir;

import java.util.ArrayList;
import java.util.List;

/** One three-address instruction. Fields are mutable so the optimizer can rewrite in place. */
public final class Instr {
    public Op op;
    public Operand result; // destination (ASSIGN, arithmetic, comparisons, NEG, NOT, CALL)
    public Operand a;      // first source
    public Operand b;      // second source
    public String label;   // LABEL name, jump target, or callee name for CALL
    public int argc;       // CALL argument count
    public String str;     // PRINT_STR text

    private Instr(Op op) {
        this.op = op;
    }

    // ---- factories
    public static Instr assign(Operand r, Operand a) { Instr i = new Instr(Op.ASSIGN); i.result = r; i.a = a; return i; }
    public static Instr binary(Op op, Operand r, Operand a, Operand b) { Instr i = new Instr(op); i.result = r; i.a = a; i.b = b; return i; }
    public static Instr unary(Op op, Operand r, Operand a) { Instr i = new Instr(op); i.result = r; i.a = a; return i; }
    public static Instr label(String l) { Instr i = new Instr(Op.LABEL); i.label = l; return i; }
    public static Instr jump(String l) { Instr i = new Instr(Op.JUMP); i.label = l; return i; }
    public static Instr jumpIfFalse(Operand a, String l) { Instr i = new Instr(Op.JUMP_IF_FALSE); i.a = a; i.label = l; return i; }
    public static Instr jumpIfTrue(Operand a, String l) { Instr i = new Instr(Op.JUMP_IF_TRUE); i.a = a; i.label = l; return i; }
    public static Instr param(Operand a) { Instr i = new Instr(Op.PARAM); i.a = a; return i; }
    public static Instr call(Operand r, String fn, int argc) { Instr i = new Instr(Op.CALL); i.result = r; i.label = fn; i.argc = argc; return i; }
    public static Instr ret(Operand a) { Instr i = new Instr(Op.RETURN); i.a = a; return i; }
    public static Instr printInt(Operand a) { Instr i = new Instr(Op.PRINT_INT); i.a = a; return i; }
    public static Instr printBool(Operand a) { Instr i = new Instr(Op.PRINT_BOOL); i.a = a; return i; }
    public static Instr printStr(String s) { Instr i = new Instr(Op.PRINT_STR); i.str = s; return i; }
    public static Instr println() { return new Instr(Op.PRINTLN); }

    public Instr copy() {
        Instr i = new Instr(op);
        i.result = result; i.a = a; i.b = b; i.label = label; i.argc = argc; i.str = str;
        return i;
    }

    // ---- classification helpers (used by the optimizer and code generator)
    public boolean isBinary() {
        switch (op) {
            case ADD: case SUB: case MUL: case DIV: case MOD:
            case LT: case LE: case GT: case GE: case EQ: case NE:
                return true;
            default:
                return false;
        }
    }

    public boolean isJump() {
        return op == Op.JUMP || op == Op.JUMP_IF_FALSE || op == Op.JUMP_IF_TRUE;
    }

    /** The local variable/temp this instruction writes, or null. */
    public Operand def() {
        if (op == Op.ASSIGN || isBinary() || op == Op.NEG || op == Op.NOT || op == Op.CALL) return result;
        return null;
    }

    /** The locals (variables/temps) this instruction reads. */
    public List<Operand> uses() {
        List<Operand> u = new ArrayList<>(2);
        if (a != null && a.isLocal()) u.add(a);
        if (b != null && b.isLocal()) u.add(b);
        return u;
    }

    @Override
    public String toString() {
        switch (op) {
            case LABEL: return label + ":";
            case ASSIGN: return result + " = " + a;
            case NEG: case NOT: return result + " = " + op.symbol + a;
            case JUMP: return "goto " + label;
            case JUMP_IF_FALSE: return "ifFalse " + a + " goto " + label;
            case JUMP_IF_TRUE: return "ifTrue " + a + " goto " + label;
            case PARAM: return "param " + a;
            case CALL: return (result != null ? result + " = " : "") + "call " + label + ", " + argc;
            case RETURN: return a != null ? "return " + a : "return";
            case PRINT_INT: return "print_int " + a;
            case PRINT_BOOL: return "print_bool " + a;
            case PRINT_STR: return "print_str \"" + str.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t").replace("\"", "\\\"") + "\"";
            case PRINTLN: return "println";
            default: return result + " = " + a + " " + op.symbol + " " + b;
        }
    }
}
