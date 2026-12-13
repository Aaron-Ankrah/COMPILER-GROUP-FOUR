package compiler.codegen;

import java.util.ArrayList;
import java.util.List;

/** Compiled function: bytecode plus the frame layout the VM needs. */
public final class BcFunction {
    public final String name;
    public final int numParams;
    public final boolean returnsValue;
    public int numLocals;
    public final List<BcInstr> code = new ArrayList<>();

    public BcFunction(String name, int numParams, boolean returnsValue) {
        this.name = name;
        this.numParams = numParams;
        this.returnsValue = returnsValue;
    }
}
