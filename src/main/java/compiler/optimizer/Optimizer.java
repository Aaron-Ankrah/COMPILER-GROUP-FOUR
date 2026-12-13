Private boolean localOptimize(IrFunction f) {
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