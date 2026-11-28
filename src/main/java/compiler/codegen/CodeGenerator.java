package compiler.codegen;

import compiler.ir.Instr;
import compiler.ir.IrFunction;
import compiler.ir.IrProgram;
import compiler.ir.Operand;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * PHASE 4 - Code generation.
 * Translates three-address IR into stack-machine bytecode. Every variable and temporary
 * gets a numbered local slot (parameters first). Labels are resolved to instruction indices.
 */
public final class CodeGenerator {
    private BcProgram program;
    private final Map<String, Integer> functionIndex = new HashMap<>();
    private final Map<String, Boolean> functionReturns = new HashMap<>();

    public BcProgram generate(IrProgram ir) {
        program = new BcProgram();
        for (int i = 0; i < ir.functions.size(); i++) {
            IrFunction f = ir.functions.get(i);
            functionIndex.put(f.name, i);
            functionReturns.put(f.name, f.returnsValue);
        }
        for (IrFunction f : ir.functions) program.functions.add(function(f));
        program.mainIndex = functionIndex.getOrDefault("main", -1);
        return program;
    }

    // >>> MEMBER 3 PASTES function(IrFunction) HERE <<<

    private void push(BcFunction out, Operand o, Map<Operand, Integer> slots) {
        if (o.isConst()) out.code.add(BcInstr.of(OpCode.PUSH, o.value));
        else out.code.add(BcInstr.of(OpCode.LOAD, slot(slots, o)));
    }

    private int slot(Map<Operand, Integer> slots, Operand o) {
        Integer s = slots.get(o);
        if (s == null) {
            s = slots.size();
            slots.put(o, s);
        }
        return s;
    }
}