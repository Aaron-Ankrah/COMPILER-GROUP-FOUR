package compiler.codegen;

import java.util.ArrayList;
import java.util.List;

/** A compiled program: functions, a string constant pool and the entry point. */
public final class BcProgram {
    public final List<BcFunction> functions = new ArrayList<>();
    public final List<String> strings = new ArrayList<>();
    public int mainIndex = -1;

    public int instructionCount() {
        int n = 0;
        for (BcFunction f : functions) n += f.code.size();
        return n;
    }

    /** Human-readable assembly listing (used by {@code --asm}). */
    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < strings.size(); i++) {
            sb.append(".string ").append(i).append(" \"")
                    .append(strings.get(i).replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t").replace("\"", "\\\""))
                    .append("\"\n");
        }
        if (!strings.isEmpty()) sb.append('\n');
        for (int fi = 0; fi < functions.size(); fi++) {
            BcFunction f = functions.get(fi);
            sb.append(".func ").append(fi).append(' ').append(f.name)
                    .append("  params=").append(f.numParams)
                    .append(" locals=").append(f.numLocals)
                    .append(" returns=").append(f.returnsValue ? "value" : "void").append('\n');
            for (int pc = 0; pc < f.code.size(); pc++) {
                sb.append(String.format("  %4d: %s%n", pc, f.code.get(pc)));
            }
            sb.append('\n');
        }
        return sb.toString();
    }
}
