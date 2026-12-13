package compiler.optimizer;

import compiler.ir.Instr;
import compiler.ir.IrFunction;
import compiler.ir.IrProgram;
import compiler.ir.Op;
import compiler.ir.Operand;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * PHASE 5 - Optimizer (works on the three-address IR, one function at a time).
 *
 * Passes, repeated until nothing changes:
 *   1. Local optimization per basic block: constant propagation, copy propagation,
 *      constant folding, algebraic simplification, strength reduction, branch folding.
 *   2. Control-flow cleanup: jump threading, unused-label removal, unreachable-code
 *      removal, redundant-jump removal.
 *   3. Dead-code elimination using liveness analysis over the whole function, plus
 *      copy coalescing ("t = a + b; x = t"  ->  "x = a + b" when t is not used again).
 */
public final class Optimizer {

    /** Counters describing what the optimizer did (printed by {@code --stats}). */
    public static final class Stats {
        public int before, after;
        public int propagated, folded, algebraic, branchesFolded;
        public int jumpsThreaded, unreachableRemoved, redundantJumps, labelsRemoved, deadRemoved, coalesced;

        @Override
        public String toString() {
            return String.format(
                    "IR instructions: %d -> %d%n"
                            + "  constants/copies propagated : %d%n"
                            + "  expressions folded          : %d%n"
                            + "  algebraic simplifications   : %d%n"
                            + "  branches folded             : %d%n"
                            + "  jumps threaded              : %d%n"
                            + "  unreachable instrs removed  : %d%n"
                            + "  redundant jumps removed     : %d%n"
                            + "  unused labels removed       : %d%n"
                            + "  dead instrs removed         : %d%n"
                            + "  temp copies coalesced       : %d",
                    before, after, propagated, folded, algebraic, branchesFolded,
                    jumpsThreaded, unreachableRemoved, redundantJumps, labelsRemoved, deadRemoved, coalesced);
        }
    }

    private final Stats stats = new Stats();

    public Stats stats() {
        return stats;
    }

    /** Returns an optimized deep copy; the input program is left untouched. */
    public IrProgram optimize(IrProgram input) {
        IrProgram p = input.copy();
        stats.before = p.instructionCount();
        for (IrFunction f : p.functions) {
            for (int round = 0; round < 50; round++) {
                boolean changed = localOptimize(f);
                changed |= simplifyControlFlow(f);
                changed |= eliminateDeadCode(f);
                if (!changed) break;
            }
        }
        stats.after = p.instructionCount();
        return p;
    }

    // =====================================================================================
    // Pass 1: block-local propagation, folding and simplification
    // =====================================================================================

    private boolean localOptimize(IrFunction f) {
        boolean changed = false;
        Map<Operand, Operand> env = new HashMap<>(); // local -> known constant or equal local
        List<Instr> out = new ArrayList<>();

        for (Instr in : f.code) {
            if (in.op == Op.LABEL) { // a join point: nothing is known any more
                env.clear();
                out.add(in);
                continue;
            }

            // 1. substitute known values into the operands
            Operand na = subst(in.a, env), nb = subst(in.b, env);
            if (!same(na, in.a) || !same(nb, in.b)) {
                stats.propagated++;
                changed = true;
            }
            in.a = na;
            in.b = nb;

            // 2. fold / simplify
            changed |= simplify(in);

            // 3. conditional jumps on constants
            if (in.op == Op.JUMP_IF_FALSE || in.op == Op.JUMP_IF_TRUE) {
                if (in.a.isConst()) {
                    boolean taken = (in.op == Op.JUMP_IF_FALSE) == (in.a.value == 0);
                    stats.branchesFolded++;
                    changed = true;
                    if (taken) {
                        out.add(Instr.jump(in.label));
                    }
                    continue; // not-taken branch simply disappears
                }
            }

            // 4. self-copies are no-ops
            if (in.op == Op.ASSIGN && in.result.equals(in.a)) {
                changed = true;
                continue;
            }

            // 5. update what we know after this instruction
            Operand d = in.def();
            if (d != null) {
                env.remove(d);
                final Operand killed = d;
                env.values().removeIf(v -> v.equals(killed));
                if (in.op == Op.ASSIGN) env.put(d, in.a);
            }
            out.add(in);
        }
        f.code = out;
        return changed;
    }

    private Operand subst(Operand o, Map<Operand, Operand> env) {
        if (o == null || !o.isLocal()) return o;
        Operand known = env.get(o);
        return known != null ? known : o;
    }

    private boolean same(Operand x, Operand y) {
        return x == y || (x != null && x.equals(y));
    }

    /** Folds constants and applies algebraic identities. Returns true if the instruction changed. */
    private boolean simplify(Instr in) {
        if (in.isBinary()) {
            if (in.a.isConst() && in.b.isConst()) {
                Integer v = evaluate(in.op, in.a.value, in.b.value);
                if (v != null) {
                    toAssign(in, Operand.konst(v));
                    stats.folded++;
                    return true;
                }
                return false;
            }
            return algebraic(in);
        }
        if ((in.op == Op.NEG || in.op == Op.NOT) && in.a.isConst()) {
            int v = in.op == Op.NEG ? -in.a.value : (in.a.value == 0 ? 1 : 0);
            toAssign(in, Operand.konst(v));
            stats.folded++;
            return true;
        }
        return false;
    }

    /** Evaluates a binary operation with the exact semantics of the VM. Returns null if it must not be folded. */
    static Integer evaluate(Op op, int l, int r) {
        switch (op) {
            case ADD: return l + r;
            case SUB: return l - r;
            case MUL: return l * r;
            case DIV: return r == 0 ? null : l / r; // keep the runtime error
            case MOD: return r == 0 ? null : l % r;
            case LT: return l < r ? 1 : 0;
            case LE: return l <= r ? 1 : 0;
            case GT: return l > r ? 1 : 0;
            case GE: return l >= r ? 1 : 0;
            case EQ: return l == r ? 1 : 0;
            case NE: return l != r ? 1 : 0;
            default: return null;
        }
    }

    private boolean algebraic(Instr in) {
        Operand a = in.a, b = in.b;
        switch (in.op) {
            case ADD:
                if (isConst(b, 0)) return become(in, a);
                if (isConst(a, 0)) return become(in, b);
                return false;
            case SUB:
                if (isConst(b, 0)) return become(in, a);
                if (a.equals(b)) return become(in, Operand.konst(0));
                return false;
            case MUL:
                if (isConst(b, 1)) return become(in, a);
                if (isConst(a, 1)) return become(in, b);
                if (isConst(a, 0) || isConst(b, 0)) return become(in, Operand.konst(0));
                if (isConst(b, 2)) { // strength reduction: x * 2  ->  x + x
                    in.op = Op.ADD;
                    in.b = a;
                    stats.algebraic++;
                    return true;
                }
                if (isConst(a, 2)) {
                    in.op = Op.ADD;
                    in.a = b;
                    stats.algebraic++;
                    return true;
                }
                return false;
            case DIV:
                if (isConst(b, 1)) return become(in, a);
                return false;
            case MOD:
                if (isConst(b, 1)) return become(in, Operand.konst(0));
                return false;
            case EQ: case LE: case GE:
                if (a.equals(b)) return become(in, Operand.konst(1));
                return false;
            case NE: case LT: case GT:
                if (a.equals(b)) return become(in, Operand.konst(0));
                return false;
            default:
                return false;
        }
    }

    private boolean become(Instr in, Operand value) {
        toAssign(in, value);
        stats.algebraic++;
        return true;
    }

    private void toAssign(Instr in, Operand value) {
        in.op = Op.ASSIGN;
        in.a = value;
        in.b = null;
    }

    private boolean isConst(Operand o, int v) {
        return o != null && o.isConst() && o.value == v;
    }

    // =====================================================================================
    // Pass 2: control-flow cleanup
    // =====================================================================================

    private boolean simplifyControlFlow(IrFunction f) {
        boolean changed = false;
        List<Instr> code = f.code;

        // (a) jump threading: a jump to a label that immediately jumps elsewhere goes there directly
        Map<String, String> forward = new HashMap<>();
        for (int i = 0; i < code.size(); i++) {
            if (code.get(i).op != Op.LABEL) continue;
            int j = i + 1;
            while (j < code.size() && code.get(j).op == Op.LABEL) j++;
            if (j < code.size() && code.get(j).op == Op.JUMP) forward.put(code.get(i).label, code.get(j).label);
        }
        for (Instr in : code) {
            if (!in.isJump()) continue;
            String t = in.label;
            Set<String> seen = new HashSet<>();
            while (forward.containsKey(t) && seen.add(t)) t = forward.get(t);
            if (!t.equals(in.label)) {
                in.label = t;
                stats.jumpsThreaded++;
                changed = true;
            }
        }

        // (b) remove labels nobody jumps to
        Set<String> used = new HashSet<>();
        for (Instr in : code) if (in.isJump()) used.add(in.label);
        List<Instr> step = new ArrayList<>();
        for (Instr in : code) {
            if (in.op == Op.LABEL && !used.contains(in.label)) {
                stats.labelsRemoved++;
                changed = true;
            } else {
                step.add(in);
            }
        }

        // (c) remove unreachable code (between an unconditional jump/return and the next label)
        List<Instr> reach = new ArrayList<>();
        boolean dead = false;
        for (Instr in : step) {
            if (in.op == Op.LABEL) {
                dead = false;
                reach.add(in);
            } else if (dead) {
                stats.unreachableRemoved++;
                changed = true;
            } else {
                reach.add(in);
                if (in.op == Op.JUMP || in.op == Op.RETURN) dead = true;
            }
        }

        // (d) remove jumps whose target is the very next instruction
        List<Instr> fin = new ArrayList<>();
        for (int i = 0; i < reach.size(); i++) {
            Instr in = reach.get(i);
            if (in.isJump() && targetsNext(reach, i)) {
                stats.redundantJumps++;
                changed = true;
            } else {
                fin.add(in);
            }
        }
        f.code = fin;
        return changed;
    }

    private boolean targetsNext(List<Instr> code, int i) {
        for (int j = i + 1; j < code.size() && code.get(j).op == Op.LABEL; j++) {
            if (code.get(j).label.equals(code.get(i).label)) return true;
        }
        return false;
    }

    // =====================================================================================
    // Pass 3: dead-code elimination (liveness analysis)
    // =====================================================================================

    private boolean eliminateDeadCode(IrFunction f) {
        List<Instr> code = f.code;
        int n = code.size();
        Map<String, Integer> labelIndex = new HashMap<>();
        for (int i = 0; i < n; i++) if (code.get(i).op == Op.LABEL) labelIndex.put(code.get(i).label, i);

        // successors of each instruction
        int[][] succ = new int[n][];
        for (int i = 0; i < n; i++) {
            Instr in = code.get(i);
            if (in.op == Op.JUMP) {
                succ[i] = new int[]{labelIndex.get(in.label)};
            } else if (in.op == Op.JUMP_IF_FALSE || in.op == Op.JUMP_IF_TRUE) {
                succ[i] = i + 1 < n ? new int[]{i + 1, labelIndex.get(in.label)} : new int[]{labelIndex.get(in.label)};
            } else if (in.op == Op.RETURN || i + 1 >= n) {
                succ[i] = new int[0];
            } else {
                succ[i] = new int[]{i + 1};
            }
        }

        // iterate liveness to a fixed point (backwards for fast convergence)
        List<Set<Operand>> liveIn = new ArrayList<>(), liveOut = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            liveIn.add(new HashSet<>());
            liveOut.add(new HashSet<>());
        }
        boolean moved = true;
        while (moved) {
            moved = false;
            for (int i = n - 1; i >= 0; i--) {
                Set<Operand> out = new HashSet<>();
                for (int s : succ[i]) out.addAll(liveIn.get(s));
                Set<Operand> in = new HashSet<>(out);
                Operand d = code.get(i).def();
                if (d != null) in.remove(d);
                in.addAll(code.get(i).uses());
                if (!out.equals(liveOut.get(i)) || !in.equals(liveIn.get(i))) {
                    liveOut.set(i, out);
                    liveIn.set(i, in);
                    moved = true;
                }
            }
        }

        // remove pure instructions whose result is never read
        boolean changed = false;
        List<Instr> kept = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Instr in = code.get(i);
            Operand d = in.def();
            boolean dead = d != null && !liveOut.get(i).contains(d);
            if (!dead && d != null && d.kind == Operand.Kind.TEMP && i + 1 < n) {
                Instr next = code.get(i + 1);
                if (next.op == Op.ASSIGN && d.equals(next.a) && !liveOut.get(i + 1).contains(d)) {
                    in.result = next.result; // write straight into the final destination
                    stats.coalesced++;
                    changed = true;
                    kept.add(in);
                    i++; // skip the now-redundant copy
                    continue;
                }
            }
            if (dead && in.op == Op.CALL) { // a call must stay (side effects), but its result is unused
                in.result = null;
                changed = true;
                kept.add(in);
            } else if (dead && isPure(in)) {
                stats.deadRemoved++;
                changed = true;
            } else {
                kept.add(in);
            }
        }
        f.code = kept;
        return changed;
    }

    /** Pure = no side effects and cannot fail. A division/modulo by a possibly-zero value may trap, so it is kept. */
    private boolean isPure(Instr in) {
        if (in.op == Op.DIV || in.op == Op.MOD) return in.b.isConst() && in.b.value != 0;
        return in.op == Op.ASSIGN || in.isBinary() || in.op == Op.NEG || in.op == Op.NOT;
    }
}
