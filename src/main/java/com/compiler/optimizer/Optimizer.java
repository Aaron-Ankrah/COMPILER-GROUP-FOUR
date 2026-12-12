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
