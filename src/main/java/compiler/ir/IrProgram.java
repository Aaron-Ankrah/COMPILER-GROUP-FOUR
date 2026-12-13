package compiler.ir;

import java.util.ArrayList;
import java.util.List;

/** A whole program in IR form. */
public final class IrProgram {
    public final List<IrFunction> functions = new ArrayList<>();

    public IrFunction find(String name) {
        for (IrFunction f : functions) if (f.name.equals(name)) return f;
        return null;
    }

    /** Total number of non-label instructions (a rough size measure for comparing optimization results). */
    public int instructionCount() {
        int n = 0;
        for (IrFunction f : functions) for (Instr i : f.code) if (i.op != Op.LABEL) n++;
        return n;
    }

    public IrProgram copy() {
        IrProgram p = new IrProgram();
        for (IrFunction f : functions) p.functions.add(f.copy());
        return p;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (IrFunction f : functions) sb.append(f).append('\n');
        return sb.toString();
    }
}
