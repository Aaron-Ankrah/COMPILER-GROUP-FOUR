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

    private BcFunction function(IrFunction f) {
        BcFunction out = new BcFunction(f.name, f.params.size(), f.returnsValue);
        Map<Operand, Integer> slots = new HashMap<>();
        for (Operand p : f.params) slots.put(p, slots.size());

        Map<String, Integer> labelAddr = new HashMap<>();
        List<int[]> fixups = new ArrayList<>(); // {instructionIndex}
        List<String> fixupLabels = new ArrayList<>();

        for (Instr in : f.code) {
            switch (in.op) {
                case LABEL:
                    labelAddr.put(in.label, out.code.size());
                    break;
                case ASSIGN:
                    push(out, in.a, slots);
                    out.code.add(BcInstr.of(OpCode.STORE, slot(slots, in.result)));
                    break;
                case ADD: case SUB: case MUL: case DIV: case MOD:
                case LT: case LE: case GT: case GE: case EQ: case NE:
                    push(out, in.a, slots);
                    push(out, in.b, slots);
                    out.code.add(BcInstr.of(OpCode.valueOf(in.op.name())));
                    out.code.add(BcInstr.of(OpCode.STORE, slot(slots, in.result)));
                    break;
                case NEG: case NOT:
                    push(out, in.a, slots);
                    out.code.add(BcInstr.of(OpCode.valueOf(in.op.name())));
                    out.code.add(BcInstr.of(OpCode.STORE, slot(slots, in.result)));
                    break;
                case JUMP:
                    fixups.add(new int[]{out.code.size()});
                    fixupLabels.add(in.label);
                    out.code.add(BcInstr.of(OpCode.JMP, -1));
                    break;
                case JUMP_IF_FALSE: case JUMP_IF_TRUE:
                    push(out, in.a, slots);
                    fixups.add(new int[]{out.code.size()});
                    fixupLabels.add(in.label);
                    out.code.add(BcInstr.of(in.op == compiler.ir.Op.JUMP_IF_FALSE ? OpCode.JZ : OpCode.JNZ, -1));
                    break;
                case PARAM:
                    push(out, in.a, slots);
                    break;
                case CALL: {
                    Integer idx = functionIndex.get(in.label);
                    if (idx == null) throw new IllegalStateException("call to unknown function " + in.label);
                    out.code.add(new BcInstr(OpCode.CALL, idx, in.argc));
                    if (functionReturns.get(in.label)) {
                        out.code.add(in.result != null
                                ? BcInstr.of(OpCode.STORE, slot(slots, in.result))
                                : BcInstr.of(OpCode.POP));
                    }
                    break;
                }
                case RETURN:
                    if (in.a != null) {
                        push(out, in.a, slots);
                        out.code.add(BcInstr.of(OpCode.RET));
                    } else {
                        out.code.add(BcInstr.of(OpCode.RETV));
                    }
                    break;
                case PRINT_INT:
                    push(out, in.a, slots);
                    out.code.add(BcInstr.of(OpCode.PRINT_INT));
                    break;
                case PRINT_BOOL:
                    push(out, in.a, slots);
                    out.code.add(BcInstr.of(OpCode.PRINT_BOOL));
                    break;
                case PRINT_STR: {
                    int idx = program.strings.indexOf(in.str);
                    if (idx < 0) {
                        program.strings.add(in.str);
                        idx = program.strings.size() - 1;
                    }
                    out.code.add(BcInstr.of(OpCode.PRINT_STR, idx));
                    break;
                }
                case PRINTLN:
                    out.code.add(BcInstr.of(OpCode.PRINTLN));
                    break;
                default:
                    throw new IllegalStateException("unhandled IR op " + in.op);
            }
        }

        // Implicit return so execution can never run off the end of a function.
        if (f.returnsValue) {
            out.code.add(BcInstr.of(OpCode.PUSH, 0));
            out.code.add(BcInstr.of(OpCode.RET));
        } else {
            out.code.add(BcInstr.of(OpCode.RETV));
        }

        // Resolve jump targets.
        for (int k = 0; k < fixups.size(); k++) {
            int at = fixups.get(k)[0];
            Integer target = labelAddr.get(fixupLabels.get(k));
            if (target == null) throw new IllegalStateException("undefined label " + fixupLabels.get(k));
            out.code.set(at, BcInstr.of(out.code.get(at).op(), target));
        }
        out.numLocals = slots.size();
        return out;
    }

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
