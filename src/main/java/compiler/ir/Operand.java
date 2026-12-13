package compiler.ir;

import java.util.Objects;

/** An IR operand: a user variable, a compiler temporary, or an integer constant (booleans are 0/1). */
public final class Operand {
    public enum Kind { VAR, TEMP, CONST }

    public final Kind kind;
    public final String name;
    public final int value;

    private Operand(Kind kind, String name, int value) {
        this.kind = kind;
        this.name = name;
        this.value = value;
    }

    public static Operand var(String name) { return new Operand(Kind.VAR, name, 0); }
    public static Operand temp(int n) { return new Operand(Kind.TEMP, "t" + n, 0); }
    public static Operand konst(int v) { return new Operand(Kind.CONST, null, v); }

    public boolean isConst() { return kind == Kind.CONST; }
    public boolean isLocal() { return kind != Kind.CONST; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Operand p)) return false;
        return kind == p.kind && value == p.value && Objects.equals(name, p.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, name, value);
    }

    @Override
    public String toString() {
        return isConst() ? Integer.toString(value) : name;
    }
}
